package me.thunder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class PowerPlugin extends JavaPlugin implements Listener {

    // ===== ตั้งค่า: พลัง / สูตรคราฟ / ชื่อสกิล =====
    private enum Power {
        THUNDER("⚡ พลังสายฟ้า", Material.BLAZE_ROD, NamedTextColor.YELLOW, Particle.ELECTRIC_SPARK,
                new String[]{"Thunder Strike", "Lightning Dash", "THUNDER STORM"},
                Material.LIGHTNING_ROD, 1, Material.DIAMOND, 2, Material.COPPER_BLOCK, 4),
        ICE("❄ พลังน้ำแข็ง", Material.BREEZE_ROD, NamedTextColor.AQUA, Particle.SNOWFLAKE,
                new String[]{"Frost Wave", "Deep Freeze", "ETERNAL WINTER"},
                Material.BLUE_ICE, 4, Material.DIAMOND, 2, Material.POWDER_SNOW_BUCKET, 1),
        FIRE("🔥 พลังไฟ", Material.BLAZE_POWDER, NamedTextColor.GOLD, Particle.FLAME,
                new String[]{"Flame Burst", "Flame Dash", "INFERNO"},
                Material.BLAZE_ROD, 4, Material.DIAMOND, 2, Material.MAGMA_BLOCK, 4),
        WIND("🌪 พลังลม", Material.FEATHER, NamedTextColor.WHITE, Particle.CLOUD,
                new String[]{"Wind Blast", "Gale Dash", "CYCLONE"},
                Material.FEATHER, 8, Material.DIAMOND, 2, Material.PHANTOM_MEMBRANE, 2),
        EARTH("⛰ พลังดิน", Material.BRICK, NamedTextColor.DARK_GREEN, Particle.CRIT,
                new String[]{"Ground Slam", "Rock Throw", "EARTHQUAKE"},
                Material.MOSSY_COBBLESTONE, 8, Material.DIAMOND, 2, Material.IRON_BLOCK, 2),
        WATER("🌊 พลังน้ำ", Material.PRISMARINE_CRYSTALS, NamedTextColor.BLUE, Particle.SPLASH,
                new String[]{"Tidal Wave", "Aqua Jet", "TSUNAMI"},
                Material.PRISMARINE_SHARD, 8, Material.DIAMOND, 2, Material.HEART_OF_THE_SEA, 1),
        POISON("☠ พลังพิษ", Material.SLIME_BALL, NamedTextColor.GREEN, Particle.ITEM_SLIME,
                new String[]{"Venom Shot", "Toxic Dash", "PLAGUE"},
                Material.SPIDER_EYE, 8, Material.DIAMOND, 2, Material.SLIME_BALL, 4),
        SHADOW("🌑 พลังเงา", Material.ECHO_SHARD, NamedTextColor.DARK_PURPLE, Particle.SQUID_INK,
                new String[]{"Dark Bolt", "Shadow Step", "ECLIPSE"},
                Material.ECHO_SHARD, 2, Material.DIAMOND, 2, Material.OBSIDIAN, 4),
        LIGHT("✨ พลังแสง", Material.GLOWSTONE_DUST, NamedTextColor.YELLOW, Particle.END_ROD,
                new String[]{"Holy Nova", "Light Speed", "JUDGEMENT"},
                Material.GLOWSTONE, 4, Material.DIAMOND, 2, Material.GOLD_BLOCK, 2),
        BLOOD("🩸 พลังเลือด", Material.REDSTONE, NamedTextColor.DARK_RED, Particle.DAMAGE_INDICATOR,
                new String[]{"Blood Spear", "Blood Rush", "CRIMSON MOON"},
                Material.REDSTONE_BLOCK, 4, Material.DIAMOND, 2, Material.GHAST_TEAR, 1),
        GRAVITY("🌀 พลังแรงโน้มถ่วง", Material.AMETHYST_SHARD, NamedTextColor.LIGHT_PURPLE, Particle.REVERSE_PORTAL,
                new String[]{"Lift", "Warp Dash", "BLACK HOLE"},
                Material.ENDER_PEARL, 4, Material.DIAMOND, 2, Material.CHORUS_FRUIT, 8);

        final String title;
        final Material item;
        final NamedTextColor color;
        final Particle particle;
        final String[] skills;
        final Map<Material, Integer> recipe = new LinkedHashMap<>();

        Power(String title, Material item, NamedTextColor color, Particle particle, String[] skills,
              Material m1, int a1, Material m2, int a2, Material m3, int a3) {
            this.title = title;
            this.item = item;
            this.color = color;
            this.particle = particle;
            this.skills = skills;
            // ทุกพลังต้องใช้บล็อกเพชร + เนเธอไรต์ และของธาตุคูณ 2
            recipe.put(m1, a1 * 2);
            recipe.put(Material.DIAMOND_BLOCK, 4);
            recipe.put(Material.NETHERITE_INGOT, 2);
            recipe.put(m3, a3 * 2);
        }
    }

    private static final long[] COOLDOWN = {5_000, 12_000, 90_000}; // สกิล 1, 2, อัลติ

    private NamespacedKey skillKey;
    private NamespacedKey ownerKey;
    private NamespacedKey serialKey;
    private NamespacedKey fragileKey;
    private final Set<UUID> thrown = new HashSet<>();
    private final Set<UUID> floating = new HashSet<>();
    private final Set<Ritual> rituals = new HashSet<>();
    private final Map<UUID, Integer> selected = new HashMap<>();
    private final Map<String, Long> ready = new HashMap<>();

    @Override
    public void onEnable() {
        skillKey = new NamespacedKey(this, "thunder");
        ownerKey = new NamespacedKey(this, "owner");
        serialKey = new NamespacedKey(this, "serial");
        fragileKey = new NamespacedKey(this, "fragile");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::checkRecipes, 20, 10);
        getServer().getScheduler().runTaskTimer(this, this::updateActionBar, 20, 2);
    }

    @Override
    public void onDisable() {
        // ถ้าปิดเซิร์ฟตอนกำลังคราฟ ให้ดรอปสกิลเลย ของจะได้ไม่หาย
        new ArrayList<>(rituals).forEach(Ritual::finish);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // /power = เมนูสูตรคราฟ (ทุกคนใช้ได้)
        if (args.length == 0) {
            if (sender instanceof Player p) openList(p);
            return true;
        }
        // /power reset, /power <ชื่อพลัง> = เฉพาะ OP
        if (!sender.hasPermission("power.admin")) {
            sender.sendMessage("คุณไม่มีสิทธิ์ใช้คำสั่งนี้");
        } else if (args[0].equalsIgnoreCase("reset")) {
            getConfig().set("crafted", null);
            getConfig().set("serial", null);
            saveConfig();
            sender.sendMessage("รีเซ็ตแล้ว คราฟทุกพลังได้อีกครั้ง");
        } else if (sender instanceof Player p) {
            for (Power power : Power.values()) {
                if (power.name().equalsIgnoreCase(args[0])) p.getInventory().addItem(skillItem(power));
            }
        }
        return true;
    }

    private ItemStack skillItem(Power power) {
        ItemStack item = icon(power.item, power.title, power.color, "ย่อ: เปลี่ยนสกิล | คลิกขวา: ใช้สกิล");
        ItemMeta meta = item.getItemMeta();
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(skillKey, PersistentDataType.STRING, power.name());
        item.setItemMeta(meta);
        return item;
    }

    // คืนพลังของไอเทม หรือ null ถ้าไม่ใช่ไอเทมสกิล
    private Power powerOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(skillKey, PersistentDataType.STRING);
        return id == null ? null : Power.valueOf(id);
    }

    // ===== แท่งที่หลุดมือเจ้าของ: ใช้ได้ครั้งเดียว และคราฟพลังนั้นใหม่ได้ =====
    private void bind(ItemStack item, Power power, Player owner) {
        String serial = UUID.randomUUID().toString();
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
        meta.getPersistentDataContainer().set(serialKey, PersistentDataType.STRING, serial);
        item.setItemMeta(meta);
        getConfig().set("serial." + power.name(), serial);
        saveConfig();
    }

    private boolean isFragile(ItemStack item) {
        return item.getItemMeta().getPersistentDataContainer().has(fragileKey);
    }

    private void makeFragile(ItemStack item) {
        Power power = powerOf(item);
        if (power == null || isFragile(item)) return;
        ItemMeta meta = item.getItemMeta();
        String serial = meta.getPersistentDataContainer().get(serialKey, PersistentDataType.STRING);
        meta.getPersistentDataContainer().set(fragileKey, PersistentDataType.BYTE, (byte) 1);
        meta.lore(List.of(Component.text("แตกร้าว: ใช้สกิลได้อีก 1 ครั้ง", NamedTextColor.RED)));
        item.setItemMeta(meta);
        // ปลดล็อกเฉพาะเมื่อเป็นแท่งล่าสุดของพลังนี้
        if (serial != null && serial.equals(getConfig().getString("serial." + power.name()))) {
            getConfig().set("serial." + power.name(), null);
            getConfig().set("crafted." + power.name(), null);
            saveConfig();
            Bukkit.broadcast(Component.text(power.title + " คราฟได้อีกครั้งแล้ว!", power.color));
        }
    }

    private boolean isStolen(ItemStack item, Player holder) {
        String owner = item.getItemMeta().getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        return owner != null && !owner.equals(holder.getUniqueId().toString());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        ItemStack item = e.getItem().getItemStack();
        if (!(e.getEntity() instanceof Player p) || powerOf(item) == null || !isStolen(item, p)) return;
        makeFragile(item);
        e.getItem().setItemStack(item);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (!e.getKeepInventory()) {
            e.getDrops().forEach(this::makeFragile);
            return;
        }
        // เปิด keepInventory อยู่ ก็ยังให้แท่งพลังหลุด
        Player p = e.getEntity();
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (powerOf(contents[i]) == null) continue;
            ItemStack item = contents[i].clone();
            makeFragile(item);
            p.getWorld().dropItemNaturally(p.getLocation(), item);
            p.getInventory().setItem(i, null);
        }
    }

    // ===== เมนู /power =====
    private static class Menu implements InventoryHolder {
        final boolean detail;
        Inventory inventory;
        Menu(boolean detail) { this.detail = detail; }
        @Override public Inventory getInventory() { return inventory; }
    }

    private boolean isCrafted(Power power) {
        return getConfig().contains("crafted." + power.name());
    }

    private void openList(Player p) {
        Menu menu = new Menu(false);
        menu.inventory = Bukkit.createInventory(menu, 27, Component.text("เลือกพลังที่จะคราฟ"));
        for (Power power : Power.values()) {
            menu.inventory.setItem(power.ordinal(), isCrafted(power)
                    ? icon(Material.BARRIER, power.title + " (ถูกคราฟแล้ว)", NamedTextColor.RED,
                            "คราฟโดย " + getConfig().getString("crafted." + power.name()))
                    : icon(power.item, power.title, power.color, "กดเพื่อดูวิธีคราฟ"));
        }
        p.openInventory(menu.inventory);
    }

    private void openDetail(Player p, Power power) {
        Menu menu = new Menu(true);
        menu.inventory = Bukkit.createInventory(menu, 27, Component.text("วิธีคราฟ: " + power.title));
        menu.inventory.setItem(4, icon(Material.BOOK, "โยนของลงพื้นใกล้ๆ กัน", NamedTextColor.AQUA,
                "ของจะลอยวนรอบตัว แล้วรวมเป็นพลัง"));
        int slot = 10;
        for (Map.Entry<Material, Integer> r : power.recipe.entrySet()) {
            menu.inventory.setItem(slot, new ItemStack(r.getKey(), r.getValue()));
            slot += 2;
        }
        menu.inventory.setItem(22, icon(Material.ARROW, "กลับ", NamedTextColor.WHITE, "กลับไปหน้ารายการ"));
        p.openInventory(menu.inventory);
    }

    private ItemStack icon(Material material, String name, NamedTextColor color, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text(lore, NamedTextColor.GRAY)));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        if (!menu.detail) {
            for (Power power : Power.values()) {
                if (e.getSlot() == power.ordinal() && !isCrafted(power)) {
                    getServer().getScheduler().runTask(this, () -> openDetail(p, power));
                }
            }
        } else if (menu.detail && e.getSlot() == 22) {
            getServer().getScheduler().runTask(this, () -> openList(p));
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ===== คราฟแบบโยนของ =====
    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        ItemStack s = e.getItemDrop().getItemStack();
        if (!s.hasItemMeta()
                && Arrays.stream(Power.values()).anyMatch(pw -> pw.recipe.containsKey(s.getType()))) {
            thrown.add(e.getItemDrop().getUniqueId());
        }
    }

    private void checkRecipes() {
        thrown.removeIf(id -> !(Bukkit.getEntity(id) instanceof Item i && i.isValid()));
        for (UUID id : new ArrayList<>(thrown)) {
            if (!thrown.contains(id) || !(Bukkit.getEntity(id) instanceof Item base) || !base.isOnGround()) continue;

            List<Item> near = new ArrayList<>();
            near.add(base);
            for (Entity en : base.getNearbyEntities(2, 1.5, 2)) {
                if (en instanceof Item i && thrown.contains(i.getUniqueId())) near.add(i);
            }
            Map<Material, Integer> have = new HashMap<>();
            near.forEach(i -> have.merge(i.getItemStack().getType(), i.getItemStack().getAmount(), Integer::sum));
            // แต่ละพลังคราฟได้ครั้งเดียวทั้งเซิร์ฟ
            Power power = Arrays.stream(Power.values())
                    .filter(pw -> !isCrafted(pw) && pw.recipe.entrySet().stream()
                            .allMatch(r -> have.getOrDefault(r.getKey(), 0) >= r.getValue()))
                    .findFirst().orElse(null);
            if (power == null) continue;

            Player owner = base.getThrower() == null ? null : Bukkit.getPlayer(base.getThrower());
            if (owner == null || owner.isDead() || owner.getWorld() != base.getWorld()) continue;
            getConfig().set("crafted." + power.name(), owner.getName());
            saveConfig();
            startRitual(owner, near, power);
            return;
        }
    }

    private void startRitual(Player owner, List<Item> sources, Power power) {
        Map<Material, Integer> need = new HashMap<>(power.recipe);
        Ritual ritual = new Ritual(owner, power);

        for (Item source : sources) {
            ItemStack stack = source.getItemStack();
            int take = Math.min(stack.getAmount(), need.getOrDefault(stack.getType(), 0));
            if (take == 0) continue;
            need.merge(stack.getType(), -take, Integer::sum);

            Item visual = source.getWorld().dropItem(source.getLocation(), stack.asQuantity(take), i -> {
                i.setGravity(false);
                i.setVelocity(new Vector());
                i.setCanPlayerPickup(false);
                i.setCanMobPickup(false);
                i.setPersistent(false);
            });
            floating.add(visual.getUniqueId());
            ritual.items.add(visual);

            if (stack.getAmount() == take) {
                thrown.remove(source.getUniqueId());
                source.remove();
            } else {
                stack.setAmount(stack.getAmount() - take);
                source.setItemStack(stack);
            }
        }
        rituals.add(ritual);
        ritual.runTaskTimer(this, 0, 1);
    }

    private class Ritual extends BukkitRunnable {
        final Player owner;
        final Power power;
        final List<Item> items = new ArrayList<>();
        int tick = 0;

        Ritual(Player owner, Power power) {
            this.owner = owner;
            this.power = power;
        }

        @Override
        public void run() {
            if (!owner.isOnline() || owner.isDead()
                    || items.stream().anyMatch(i -> i.getWorld() != owner.getWorld())) {
                finish();
                return;
            }
            Location body = owner.getLocation().add(0, 1, 0);
            // วนรอบตัว 3 วินาที แล้ววินาทีสุดท้ายหุบเข้าหาตัว (รวม 80 tick)
            double radius = tick < 60 ? 2.2 : 2.2 * (80 - tick) / 20.0;
            for (int n = 0; n < items.size(); n++) {
                double angle = tick * 0.2 + n * 2 * Math.PI / items.size();
                Location to = body.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                Item item = items.get(n);
                Location from = item.getLocation();
                // ช่วงแรกค่อยๆ ลอยขึ้นจากพื้น
                item.teleport(tick < 20 ? from.add(to.subtract(from).toVector().multiply(0.2)) : to);
                item.setVelocity(new Vector());
            }
            owner.getWorld().spawnParticle(power.particle, body, 8, 0.4, 0.6, 0.4, 0.02);
            if (tick % 4 == 0) ring(owner.getLocation().add(0, 0.1 + tick * 0.025, 0), power.particle, 1.3);
            if (tick % 20 == 0) owner.getWorld().playSound(body, Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.8f + tick / 80f);
            if (++tick >= 80) finish();
        }

        void finish() {
            cancel();
            rituals.remove(this);
            Location at = items.isEmpty() ? owner.getLocation() : items.get(0).getLocation();
            items.forEach(i -> { floating.remove(i.getUniqueId()); i.remove(); });
            if (owner.isOnline() && !owner.isDead()) {
                // พลังเข้าตัว: ใส่กระเป๋าเลย ถ้าเต็มค่อยดรอป
                ItemStack made = skillItem(power);
                bind(made, power, owner);
                owner.getInventory().addItem(made).values()
                        .forEach(left -> owner.getWorld().dropItem(owner.getLocation(), left));
                owner.getWorld().spawnParticle(power.particle, owner.getLocation().add(0, 1, 0), 100, 0.5, 1, 0.5, 0.1);
                owner.playSound(owner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                owner.sendMessage(Component.text("คุณได้รับ " + power.title, power.color));
            } else {
                ItemStack made = skillItem(power);
                bind(made, power, owner);
                if (owner.isDead()) makeFragile(made);
                at.getWorld().dropItem(at, made);
            }
        }
    }

    @EventHandler
    public void onMerge(ItemMergeEvent e) {
        if (floating.contains(e.getEntity().getUniqueId()) || floating.contains(e.getTarget().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onHopper(InventoryPickupItemEvent e) {
        if (floating.contains(e.getItem().getUniqueId())) e.setCancelled(true);
    }

    // ===== กดใช้สกิล =====
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || powerOf(e.getItem()) == null) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        e.setCancelled(true);
        cast(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || powerOf(e.getPlayer().getInventory().getItemInMainHand()) == null) return;
        e.setCancelled(true);
        cast(e.getPlayer());
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        Player p = e.getPlayer();
        if (!e.isSneaking() || powerOf(p.getInventory().getItemInMainHand()) == null) return;
        selected.merge(p.getUniqueId(), 1, (old, one) -> (old + one) % 3);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
    }

    private void cast(Player p) {
        Power power = powerOf(p.getInventory().getItemInMainHand());
        if (power == null) return;
        int slot = selected.getOrDefault(p.getUniqueId(), 0);
        String key = key(p, power, slot);
        long now = System.currentTimeMillis();
        if (ready.getOrDefault(key, 0L) > now) return;
        ready.put(key, now + COOLDOWN[slot]);

        ItemStack held = p.getInventory().getItemInMainHand();
        if (isStolen(held, p)) makeFragile(held); // เอามาจากกล่องก็นับ
        boolean breaks = isFragile(held);

        ring(p.getLocation().add(0, 0.2, 0), power.particle, 1.5);
        if (slot == 2) storm(p, power);
        else if (power == Power.ICE && slot == 1) freeze(p);
        else if (slot == 0) {
            switch (power) { // สกิล 1: คลื่นรอบตัว หรือยิงใส่จุดที่เล็ง
                case ICE, WIND, EARTH, WATER, LIGHT, GRAVITY -> nova(p, power);
                default -> strike(p, power);
            }
        } else if (power == Power.EARTH) strike(p, power);
        else dash(p, power);

        if (breaks) {
            held.setAmount(0);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 0.8f);
            p.sendMessage(Component.text("แท่งพลังแตกสลายแล้ว", NamedTextColor.RED));
        }
    }

    private String key(Player p, Power power, int slot) {
        return p.getUniqueId() + ":" + power + ":" + slot;
    }

    // แช่แข็งศัตรูรอบจุดที่เล็ง 4 วินาที
    private void freeze(Player p) {
        RayTraceResult hit = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), 20,
                FluidCollisionMode.NEVER, true, 0.5, en -> en instanceof LivingEntity && !en.equals(p));
        Location center = hit != null
                ? hit.getHitPosition().toLocation(p.getWorld())
                : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(20));
        Map<LivingEntity, Location> frozen = new HashMap<>();
        for (LivingEntity en : center.getNearbyLivingEntities(4)) {
            if (en.equals(p) || en instanceof ArmorStand) continue;
            if (en instanceof Player o && (o.getGameMode() == GameMode.CREATIVE
                    || o.getGameMode() == GameMode.SPECTATOR)) continue;
            en.damage(3, p);
            frozen.put(en, en.getLocation());
        }
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 2f, 0.6f);
        ring(center, Particle.SNOWFLAKE, 4);
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 80) { cancel(); return; }
                frozen.forEach((en, spot) -> {
                    if (!en.isValid() || en.isDead() || en.getWorld() != spot.getWorld()) return;
                    Location now = en.getLocation();
                    if (now.distanceSquared(spot) > 0.04) {
                        Location back = spot.clone();
                        back.setYaw(now.getYaw());
                        back.setPitch(now.getPitch());
                        en.teleport(back);
                    }
                    en.setVelocity(new Vector());
                    en.setFreezeTicks(en.getMaxFreezeTicks());
                    if (tick % 5 == 1) {
                        en.getWorld().spawnParticle(Particle.BLOCK, spot.clone().add(0, 1, 0), 25,
                                0.4, 0.8, 0.4, Material.ICE.createBlockData());
                        ring(spot.clone().add(0, 0.1, 0), Particle.SNOWFLAKE, 0.8);
                    }
                });
            }
        }.runTaskTimer(this, 0, 1);
    }

    private void ring(Location center, Particle particle, double radius) {
        int points = (int) (radius * 16);
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            center.getWorld().spawnParticle(particle,
                    center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 1, 0, 0, 0, 0);
        }
    }

    // ยิงใส่จุดที่เล็ง ระยะ 30 บล็อก
    private void strike(Player p, Power power) {
        Location eye = p.getEyeLocation();
        RayTraceResult hit = p.getWorld().rayTrace(eye, eye.getDirection(), 30, FluidCollisionMode.NEVER,
                true, 0.5, en -> en instanceof LivingEntity && !en.equals(p));
        Location target = hit != null
                ? hit.getHitPosition().toLocation(p.getWorld())
                : eye.clone().add(eye.getDirection().multiply(30));
        burst(p, power, target, 2.5, 8);
    }

    // คลื่นรอบตัว
    private void nova(Player p, Power power) {
        burst(p, power, p.getLocation(), 6, 5);
    }

    // พุ่งไปข้างหน้า ใครขวางโดน (คนละ 1 ครั้ง)
    private void dash(Player p, Power power) {
        p.setVelocity(p.getLocation().getDirection().multiply(1.8).setY(0.35));
        Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 12 || !p.isOnline() || p.isDead()) { cancel(); return; }
                p.getWorld().spawnParticle(power.particle, p.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.05);
                for (LivingEntity en : p.getLocation().getNearbyLivingEntities(2)) {
                    if (hit.add(en.getUniqueId())) affect(p, power, en, 6);
                }
            }
        }.runTaskTimer(this, 0, 1);
    }

    // อัลติ: โจมตีรอบตัว 10 ครั้งใน 5 วินาที
    private void storm(Player p, Power power) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 0.6f);
        new BukkitRunnable() {
            int count = 0;

            @Override
            public void run() {
                if (count++ >= 10 || !p.isOnline() || p.isDead()) { cancel(); return; }
                List<Entity> targets = new ArrayList<>(p.getNearbyEntities(10, 5, 10));
                targets.removeIf(en -> !(en instanceof LivingEntity) || en instanceof ArmorStand
                        || (en instanceof Player other && (other.getGameMode() == GameMode.CREATIVE
                        || other.getGameMode() == GameMode.SPECTATOR)));
                ThreadLocalRandom r = ThreadLocalRandom.current();
                Location at = targets.isEmpty()
                        ? p.getLocation().add(r.nextDouble(-8, 8), 0, r.nextDouble(-8, 8))
                        : targets.get(r.nextInt(targets.size())).getLocation();
                burst(p, power, at, 2.5, 6);
            }
        }.runTaskTimer(this, 0, 10);
    }

    private void burst(Player caster, Power power, Location at, double radius, double damage) {
        if (power == Power.THUNDER) at.getWorld().strikeLightningEffect(at);
        at.getWorld().spawnParticle(power.particle, at.clone().add(0, 1, 0), 80, radius / 2, 0.5, radius / 2, 0.05);
        Location base = at.clone().add(0, 0.2, 0);
        new BukkitRunnable() {
            int step = 1;

            @Override
            public void run() {
                ring(base, power.particle, radius * step / 5.0);
                if (step++ >= 5) cancel();
            }
        }.runTaskTimer(this, 0, 2);
        for (int i = 0; i < 30; i++) { // เกลียวพุ่งขึ้น
            double a = i * 0.5;
            at.getWorld().spawnParticle(Particle.END_ROD,
                    at.clone().add(Math.cos(a), i * 0.1, Math.sin(a)), 1, 0, 0, 0, 0);
        }
        for (LivingEntity en : at.getNearbyLivingEntities(radius)) affect(caster, power, en, damage);
    }

    private void affect(Player caster, Power power, LivingEntity en, double damage) {
        if (en.equals(caster) || en instanceof ArmorStand) return;
        if (en instanceof Player other && (other.getGameMode() == GameMode.CREATIVE
                || other.getGameMode() == GameMode.SPECTATOR)) return;
        en.damage(damage, caster);
        if (power == Power.ICE) en.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2));
        switch (power) {
            case FIRE -> en.setFireTicks(80);
            case WIND -> push(caster, en, 1.2, 0.6);
            case EARTH -> push(caster, en, 0.2, 0.9);
            case WATER -> push(caster, en, 1.6, 0.3);
            case POISON -> effect(en, PotionEffectType.POISON, 100);
            case SHADOW -> {
                effect(en, PotionEffectType.BLINDNESS, 60);
                effect(en, PotionEffectType.WITHER, 60);
            }
            case LIGHT -> {
                effect(en, PotionEffectType.GLOWING, 100);
                caster.heal(1);
            }
            case BLOOD -> caster.heal(2);
            case GRAVITY -> effect(en, PotionEffectType.LEVITATION, 40);
            default -> { }
        }
    }

    private void effect(LivingEntity en, PotionEffectType type, int ticks) {
        en.addPotionEffect(new PotionEffect(type, ticks, 1));
    }

    private void push(Player from, LivingEntity en, double force, double up) {
        Vector dir = en.getLocation().toVector().subtract(from.getLocation().toVector()).setY(0);
        if (dir.lengthSquared() > 0) dir.normalize().multiply(force);
        en.setVelocity(dir.setY(up));
    }

    // ===== ชื่อสกิล + คูลดาว =====
    private void updateActionBar() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Power power = powerOf(p.getInventory().getItemInMainHand());
            if (power == null) continue;
            int chosen = selected.getOrDefault(p.getUniqueId(), 0);
            Component bar = Component.empty();
            for (int slot = 0; slot < 3; slot++) {
                if (slot > 0) bar = bar.append(Component.text("  |  ", NamedTextColor.DARK_GRAY));
                bar = bar.append(slot == chosen
                        ? Component.text("▶ " + power.skills[slot], power.color)
                        : Component.text(power.skills[slot], NamedTextColor.GRAY));
                long left = ready.getOrDefault(key(p, power, slot), 0L) - System.currentTimeMillis();
                if (left > 0) {
                    bar = bar.append(Component.text(String.format(Locale.US, " %.1fs", left / 1000.0), NamedTextColor.RED));
                }
            }
            p.sendActionBar(bar);
        }
    }
}
