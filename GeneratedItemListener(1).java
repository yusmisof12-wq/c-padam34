package com.aidrawcreate;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class GeneratedItemListener implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey marker, abilityKey, modeKey, radiusKey, powerKey, durationKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public GeneratedItemListener(JavaPlugin plugin) {
        this.plugin = plugin;
        marker = new NamespacedKey(plugin, "generated_item");
        abilityKey = new NamespacedKey(plugin, "generated_ability");
        modeKey = new NamespacedKey(plugin, "generated_mode");
        radiusKey = new NamespacedKey(plugin, "generated_radius");
        powerKey = new NamespacedKey(plugin, "generated_power");
        durationKey = new NamespacedKey(plugin, "generated_duration");
    }

    public static ItemStack createItem(JavaPlugin plugin, GeneratedResult result) {
        Material type = result.material() == null ? Material.PAPER : result.material();
        if (result.mode().equals("ABILITY")) type = Material.BLAZE_ROD;
        if (result.mode().equals("STRUCTURE")) type = Material.PAPER;
        if (result.ability().equals("FAST_MINE") && !type.name().endsWith("PICKAXE")) type = Material.NETHERITE_PICKAXE;
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.LIGHT_PURPLE + result.name());
            meta.setLore(java.util.List.of(
                ChatColor.GRAY + result.summary(),
                ChatColor.DARK_GRAY + "Tür: " + result.mode(),
                ChatColor.YELLOW + "Sağ tıkla kullan"
            ));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "generated_item"), PersistentDataType.BYTE, (byte) 1);
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "generated_ability"), PersistentDataType.STRING, result.ability());
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "generated_mode"), PersistentDataType.STRING, result.mode());
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "generated_radius"), PersistentDataType.INTEGER, result.radius());
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "generated_power"), PersistentDataType.DOUBLE, result.power());
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "generated_duration"), PersistentDataType.INTEGER, result.durationSeconds());
            if (result.ability().equals("FAST_MINE") && type.name().endsWith("PICKAXE")) {
                meta.addEnchant(Enchantment.EFFICIENCY, 8, true);
                meta.addEnchant(Enchantment.UNBREAKING, 5, true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;
        var pdc = item.getItemMeta().getPersistentDataContainer();
        if (!pdc.has(marker, PersistentDataType.BYTE)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        long until = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now < until) { player.sendMessage(ChatColor.RED + "Bekleme: " + ((until - now + 999) / 1000) + " sn"); return; }
        int cooldown = Math.max(1, plugin.getConfig().getInt("abilities.cooldown-seconds", 5));
        cooldowns.put(player.getUniqueId(), now + cooldown * 1000L);
        String ability = pdc.getOrDefault(abilityKey, PersistentDataType.STRING, "NONE");
        String mode = pdc.getOrDefault(modeKey, PersistentDataType.STRING, "ITEM");
        int radius = pdc.getOrDefault(radiusKey, PersistentDataType.INTEGER, 4);
        double power = pdc.getOrDefault(powerKey, PersistentDataType.DOUBLE, 2.0);
        int duration = pdc.getOrDefault(durationKey, PersistentDataType.INTEGER, 8);

        if (mode.equals("STRUCTURE")) { buildSmallStructure(player); return; }
        switch (ability) {
            case "HAND_GRAB" -> handGrab(player, power);
            case "AREA_BLAST" -> areaBlast(player, Math.min(radius, plugin.getConfig().getInt("abilities.max-blast-radius", 6)), power);
            case "LIGHTNING" -> lightning(player);
            case "TELEPORT" -> teleportForward(player);
            case "HEAL" -> { player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 8)); player.sendMessage(ChatColor.GREEN + "Canın yenilendi!"); }
            case "SPEED" -> player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration * 20, 2));
            case "JUMP" -> player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, duration * 20, 3));
            case "PARACHUTE" -> player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, duration * 20, 0));
            case "FIREBALL" -> player.launchProjectile(SmallFireball.class).setIsIncendiary(false);
            case "FAST_MINE" -> player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, duration * 20, 2));
            default -> player.sendMessage(ChatColor.YELLOW + "Bu eşyanın özel bir sağ tık yeteneği yok.");
        }
    }

    private void handGrab(Player player, double power) {
        LivingEntity target = findLookTarget(player, 16);
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, eye.clone().add(direction.multiply(1.2)), 8, .25, .25, .25, .02);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, .65f);
        if (target == null) { player.sendMessage(ChatColor.GRAY + "Önünde yakalanacak bir hedef yok."); return; }
        Location from = eye.clone(); Location to = target.getEyeLocation();
        Vector line = to.toVector().subtract(from.toVector());
        for (double d = 0; d < line.length(); d += .45) {
            Location point = from.clone().add(line.clone().normalize().multiply(d));
            player.getWorld().spawnParticle(Particle.CRIT, point, 2, .08, .08, .08, 0);
        }
        Vector pull = player.getLocation().toVector().subtract(target.getLocation().toVector()).normalize().multiply(Math.max(1.0, Math.min(3.0, power)));
        pull.setY(Math.max(.25, pull.getY() + .25));
        target.setVelocity(pull);
        player.sendMessage(ChatColor.LIGHT_PURPLE + "Enerji elin hedefi yakaladı!");
    }

    private LivingEntity findLookTarget(Player player, double range) {
        Vector look = player.getEyeLocation().getDirection().normalize();
        LivingEntity best = null; double bestDistance = range + 1;
        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!(entity instanceof LivingEntity living) || living.equals(player) || living.isDead()) continue;
            Vector offset = living.getEyeLocation().toVector().subtract(player.getEyeLocation().toVector());
            double along = offset.dot(look);
            if (along < 0 || along > range) continue;
            double side = offset.clone().subtract(look.clone().multiply(along)).length();
            if (side > 1.4) continue;
            if (along < bestDistance) { bestDistance = along; best = living; }
        }
        return best;
    }

    private void areaBlast(Player player, int radius, double power) {
        World world = player.getWorld(); Location center = player.getLocation();
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, .8f);
        world.spawnParticle(Particle.EXPLOSION, center, 2, .5, .3, .5, 0);
        world.spawnParticle(Particle.CLOUD, center, 90, radius / 2.0, 1.0, radius / 2.0, .18);
        world.spawnParticle(Particle.FLAME, center, 55, radius / 2.5, .5, radius / 2.5, .08);
        double maxDamage = plugin.getConfig().getDouble("abilities.max-blast-damage", 12.0);
        for (Entity entity : world.getNearbyEntities(center, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living) || living.equals(player)) continue;
            double distance = living.getLocation().distance(center);
            if (distance > radius) continue;
            double scale = 1.0 - distance / (radius + .01);
            living.damage(Math.min(maxDamage, maxDamage * scale * Math.max(.5, Math.min(1.5, power / 2.0))), player);
            Vector push = living.getLocation().toVector().subtract(center.toVector()).normalize().multiply(1.2 + power * .35);
            push.setY(.45 + scale * .7); living.setVelocity(push);
        }
        player.sendMessage(ChatColor.RED + "Patlama dalgası oluşturuldu! Bloklar zarar görmedi.");
    }

    private void lightning(Player player) {
        LivingEntity target = findLookTarget(player, 18);
        Location at = target == null ? player.getTargetBlockExact(18) == null ? player.getLocation().add(player.getLocation().getDirection().multiply(5)) : player.getTargetBlockExact(18).getLocation() : target.getLocation();
        player.getWorld().strikeLightning(at);
    }

    private void teleportForward(Player player) {
        Location start = player.getLocation();
        for (int i = 4; i >= 1; i--) {
            Location test = start.clone().add(start.getDirection().normalize().multiply(i));
            if (test.getBlock().isPassable() && test.clone().add(0, 1, 0).getBlock().isPassable()) {
                test.setYaw(start.getYaw()); test.setPitch(start.getPitch()); player.teleport(test); return;
            }
        }
        player.sendMessage(ChatColor.RED + "Önünde ışınlanacak boş alan yok.");
    }

    private void buildSmallStructure(Player player) {
        if (!player.hasPermission("aidrawcreate.build")) { player.sendMessage(ChatColor.RED + "Yapı oluşturmak için aidrawcreate.build izni gerekir."); return; }
        Location base = player.getLocation().getBlock().getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(4));
        base.setY(player.getLocation().getBlockY());
        World world = player.getWorld(); int placed = 0;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 3; y++) {
            boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2;
            boolean roof = y == 3;
            if (!wall && !roof) continue;
            Location at = base.clone().add(x, y, z);
            if (!at.getBlock().isEmpty()) continue;
            at.getBlock().setType(roof ? Material.GLASS : Material.STONE_BRICKS, false); placed++;
        }
        player.sendMessage(ChatColor.GREEN + "Basit taş sığınak oluşturuldu. Yerleştirilen blok: " + placed);
    }
}
