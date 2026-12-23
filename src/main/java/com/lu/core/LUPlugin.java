package com.lu.core;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public final class LUPlugin extends JavaPlugin implements Listener {
    private NamespacedKey weaponKey;
    private NamespacedKey slashKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private boolean bossAlive = false;
    private EnderDragon liminalDragon;
    private World bossWorld;
    private ShatteredTimelineStory shatteredTimeline;

    private static final String BOSS_WORLD = "lu_liminal_realm";
    private static final int WEAPON_MODEL = 770001;

    @Override public void onEnable() {
        saveDefaultConfig();
        weaponKey = new NamespacedKey(this, "one_of_one_liminal_universe");
        slashKey = new NamespacedKey(this, "rift_slash_projectile");
        getServer().getPluginManager().registerEvents(this, this);
        shatteredTimeline = new ShatteredTimelineStory(this);
        getServer().getPluginManager().registerEvents(shatteredTimeline, this);
        Objects.requireNonNull(getCommand("lu")).setExecutor(this);
        Objects.requireNonNull(getCommand("luweapon")).setExecutor(this);
        getLogger().info("LU Core enabled. Dragon progression and one-of-one weapon system loaded.");
    }

    @Override public void onDisable() {
        getLogger().info("LU Core disabled.");
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("lu")) {
            if (args.length > 0 && args[0].equalsIgnoreCase("story")) {
                if (args.length == 1 || args[1].equalsIgnoreCase("journal")) {
                    shatteredTimeline.showJournal(sender);
                    return true;
                }
                if (args[1].equalsIgnoreCase("enter")) {
                    if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                    shatteredTimeline.enter(player);
                    return true;
                }
                sender.sendMessage(ChatColor.GRAY + "Usage: /lu story [journal|enter]");
                return true;
            }
            if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] " + ChatColor.WHITE + "First dragon: " + (getConfig().getBoolean("progress.first-dragon-defeated") ? ChatColor.GREEN + "defeated" : ChatColor.RED + "not defeated"));
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] " + ChatColor.WHITE + "Liminal Dragon: " + (getConfig().getBoolean("progress.liminal-dragon-defeated") ? ChatColor.GREEN + "defeated" : bossAlive ? ChatColor.GOLD + "alive" : ChatColor.RED + "locked / not started"));
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] " + ChatColor.WHITE + "Weapon exists: " + (getConfig().getBoolean("weapon.exists") ? ChatColor.GREEN + "yes" : ChatColor.GRAY + "no"));
                return true;
            }
            if (args[0].equalsIgnoreCase("dragon") && args.length > 1 && args[1].equalsIgnoreCase("start")) {
                if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                if (!player.hasPermission("lu.admin")) { player.sendMessage(ChatColor.RED + "No permission."); return true; }
                if (!getConfig().getBoolean("progress.first-dragon-defeated")) { player.sendMessage(ChatColor.RED + "Defeat the normal Ender Dragon first."); return true; }
                startLiminalDragon(player);
                return true;
            }
            if (args[0].equalsIgnoreCase("altar")) {
                if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                if (!player.hasPermission("lu.admin")) { player.sendMessage(ChatColor.RED + "No permission."); return true; }
                player.getInventory().addItem(new ItemStack(Material.LODESTONE));
                player.sendMessage(ChatColor.LIGHT_PURPLE + "Place this Lodestone as the LU crafting altar.");
                return true;
            }
            sender.sendMessage(ChatColor.GRAY + "Usage: /lu status | /lu dragon start | /lu altar");
            return true;
        }

        if (command.getName().equalsIgnoreCase("luweapon")) {
            if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] One-of-one weapon exists: " + getConfig().getBoolean("weapon.exists"));
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] Recipe unlocked: " + getConfig().getBoolean("progress.liminal-dragon-defeated"));
                return true;
            }
            if (args[0].equalsIgnoreCase("recipe")) {
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "Liminal Universe altar recipe:");
                sender.sendMessage(ChatColor.GRAY + "1 Nether Star, 1 Dragon Egg, 16 Echo Shards, 8 Netherite Ingots,");
                sender.sendMessage(ChatColor.GRAY + "32 Amethyst Shards, 4 End Crystals, 1 Heart of the Sea.");
                return true;
            }
            if (args[0].equalsIgnoreCase("start")) {
                if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                if (!player.hasPermission("lu.admin")) { player.sendMessage(ChatColor.RED + "No permission."); return true; }
                startLiminalDragon(player);
                return true;
            }
            if (args[0].equalsIgnoreCase("ability")) {
                if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                if (args.length < 2) { player.sendMessage(ChatColor.GRAY + "Usage: /luweapon ability <1-10>"); return true; }
                int ability;
                try { ability = Integer.parseInt(args[1]); } catch (NumberFormatException ex) { player.sendMessage(ChatColor.RED + "Choose an ability from 1 to 10."); return true; }
                useUnlockedAbility(player, ability);
                return true;
            }
            if (args[0].equalsIgnoreCase("give") && sender.hasPermission("lu.admin") && sender instanceof Player player) {
                if (!getConfig().getBoolean("progress.liminal-dragon-defeated")) { player.sendMessage(ChatColor.RED + "Defeat the Liminal Dragon before claiming the weapon."); return true; }
                if (getConfig().getBoolean("weapon.exists")) { player.sendMessage(ChatColor.RED + "The one-of-one weapon already exists."); return true; }
                giveWeapon(player);
                return true;
            }
            if (args[0].equalsIgnoreCase("locate")) {
                String owner = getConfig().getString("weapon.owner", "unknown");
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] Recorded holder: " + owner + ". Check inventories and dropped items manually if offline.");
                return true;
            }
            sender.sendMessage(ChatColor.GRAY + "Usage: /luweapon status | recipe | locate | give | start | ability <1-10>");
            return true;
        }
        return false;
    }

    // The first normal Ender Dragon death unlocks the second encounter.
    // Respawning the vanilla dragon in the main End automatically opens the Liminal encounter once.
    @EventHandler public void onDragonRespawn(EntitySpawnEvent event) {
        if (!(event.getEntity() instanceof EnderDragon)) return;
        World world = event.getEntity().getWorld();
        if (world.getEnvironment() != World.Environment.THE_END) return;
        if (world.getName().equals(BOSS_WORLD)) return;
        if (!getConfig().getBoolean("progress.first-dragon-defeated")) return;
        if (getConfig().getBoolean("progress.liminal-event-started")) return;

        Location respawnLocation = event.getEntity().getLocation().clone();
        Bukkit.getScheduler().runTask(this, () -> {
            if (bossAlive || getConfig().getBoolean("progress.liminal-event-started")) return;
            Player nearest = world.getPlayers().stream()
                    .min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(respawnLocation)))
                    .orElse(null);
            if (nearest == null) {
                getLogger().warning("Liminal event detected a dragon spawn, but no players were present in the End. The event remains available for the next respawn.");
                return;
            }
            getConfig().set("progress.liminal-event-started", true);
            saveConfig();
            startLiminalDragon(nearest);
        });
    }

    @EventHandler public void onDragonDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon)) return;
        if (dragon.getWorld().getName().equals(BOSS_WORLD)) {
            int kills = getConfig().getInt("progress.liminal-dragon-kills", 0) + 1;
            int unlocked = Math.min(10, kills);
            getConfig().set("progress.liminal-dragon-kills", kills);
            getConfig().set("progress.unlocked-abilities", unlocked);
            getConfig().set("progress.liminal-dragon-defeated", true);
            getConfig().set("weapon.recipe-unlocked", true);
            saveConfig();
            bossAlive = false;
            Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "✦ THE LIMINAL DRAGON HAS FALLEN ✦");
            Bukkit.broadcastMessage(ChatColor.WHITE + "Liminal Dragon defeats: " + kills + " | Abilities unlocked: " + unlocked + "/10");
            if (unlocked > 0) Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "New ability unlocked: " + abilityName(unlocked) + " — /luweapon ability " + unlocked);
            Bukkit.broadcastMessage(ChatColor.WHITE + "The Liminal Universe altar recipe is unlocked.");
            return;
        }
        if (dragon.getWorld().getEnvironment() == World.Environment.THE_END) {
            shatteredTimeline.recordVanillaDragonDeath(dragon);
            if (!getConfig().getBoolean("progress.first-dragon-defeated")) {
                getConfig().set("progress.first-dragon-defeated", true);
                saveConfig();
                Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "[LU] " + ChatColor.WHITE + "The first seal has broken. A second reality awaits.");
            }
        }
    }

    private void startLiminalDragon(Player starter) {
        if (bossAlive) { starter.sendMessage(ChatColor.RED + "The Liminal Dragon is already active."); return; }
        bossWorld = Bukkit.getWorld(BOSS_WORLD);
        if (bossWorld == null) {
            WorldCreator creator = new WorldCreator(BOSS_WORLD);
            creator.environment(World.Environment.THE_END);
            creator.type(WorldType.NORMAL);
            creator.generateStructures(false);
            bossWorld = Bukkit.createWorld(creator);
        }
        if (bossWorld == null) { starter.sendMessage(ChatColor.RED + "Could not create the Liminal Realm. Check the console."); return; }

        buildArena(bossWorld);
        bossAlive = true; // Lock the encounter while the intro sequence is running.
        starter.teleport(new Location(bossWorld, 0.5, 82, 18.5));
        starter.sendTitle(ChatColor.DARK_PURPLE + "REALITY FRACTURED",
                ChatColor.LIGHT_PURPLE + "Something has noticed your arrival...", 10, 55, 20);
        starter.playSound(starter.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 1.0f, 0.55f);
        starter.playSound(starter.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.65f);

        Location core = new Location(bossWorld, 0.5, 73.2, 0.5);
        bossWorld.spawnParticle(Particle.REVERSE_PORTAL, core, 180, 4.0, 1.0, 4.0, 0.12);
        bossWorld.spawnParticle(Particle.END_ROD, core.clone().add(0, 2, 0), 65, 2.0, 1.0, 2.0, 0.04);
        Bukkit.broadcastMessage(ChatColor.DARK_PURPLE + "A rift tears open. The Liminal Realm is stirring...");

        // Give the arrival sequence time to play before revealing the dragon.
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (bossWorld == null || !bossAlive) return;
            Location spawn = new Location(bossWorld, 0.5, 105, 0.5);
            liminalDragon = bossWorld.spawn(spawn, EnderDragon.class);
            liminalDragon.setCustomName(ChatColor.DARK_PURPLE + "THE LIMINAL DRAGON " + ChatColor.LIGHT_PURPLE + "✦ DEVOURER OF REALITIES");
            liminalDragon.setCustomNameVisible(true);
            liminalDragon.setHealth(Math.min(liminalDragon.getMaxHealth(), 200.0));
            liminalDragon.setPhase(EnderDragon.Phase.CIRCLING);
            bossWorld.spawnParticle(Particle.EXPLOSION, spawn, 18, 2.5, 2.0, 2.5, 0.08);
            bossWorld.spawnParticle(Particle.PORTAL, spawn, 220, 4.0, 2.0, 4.0, 0.18);
            bossWorld.playSound(spawn, Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 0.7f);
            Bukkit.broadcastMessage(ChatColor.DARK_PURPLE + "THE LIMINAL DRAGON " + ChatColor.LIGHT_PURPLE + "has awakened.");
            runBossPulse();
            runRealmAtmosphere();
        }, 60L);
    }

    private void buildArena(World w) {
        // A separate, self-contained arena. The main End is never modified.
        w.setTime(18000);
        w.setStorm(true);
        w.setThundering(true);
        w.setWeatherDuration(20 * 60 * 20);
        w.setThunderDuration(20 * 60 * 20);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_FIRE_TICK, false);
        w.setSpawnLocation(0, 82, 18);

        // Main circular platform with concentric rings and a fractured outer rim.
        for (int x = -48; x <= 48; x++) {
            for (int z = -48; z <= 48; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 43) continue;
                Material floor;
                if (d > 39) floor = ((x * 3 + z) & 3) == 0 ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN;
                else if (d > 34) floor = ((x + z) & 3) == 0 ? Material.PURPLE_GLAZED_TERRACOTTA : Material.POLISHED_BLACKSTONE;
                else if (d > 22) floor = ((x - z) & 7) == 0 ? Material.AMETHYST_BLOCK : Material.END_STONE_BRICKS;
                else floor = ((x * x + z * z) % 13 == 0) ? Material.PURPUR_BLOCK : Material.POLISHED_BLACKSTONE_BRICKS;
                w.getBlockAt(x, 70, z).setType(floor, false);
                w.getBlockAt(x, 71, z).setType(Material.AIR, false);
                w.getBlockAt(x, 72, z).setType(Material.AIR, false);
                if (d > 37 && ((x + z) & 3) == 0) {
                    w.getBlockAt(x, 69, z).setType(Material.CRYING_OBSIDIAN, false);
                }
            }
        }

        // Raised central dais, concentric markings, and a luminous rift core.
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= 8) {
                    Material m = d > 6 ? Material.PURPUR_BLOCK :
                            d > 3 ? Material.POLISHED_BLACKSTONE_BRICKS :
                            Material.PURPLE_GLAZED_TERRACOTTA;
                    w.getBlockAt(x, 71, z).setType(m, false);
                }
            }
        }
        w.getBlockAt(0, 72, 0).setType(Material.RESPAWN_ANCHOR, false);
        w.getBlockAt(0, 69, 0).setType(Material.SEA_LANTERN, false);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI * i / 2.0;
            int x = (int) Math.round(Math.cos(a) * 5);
            int z = (int) Math.round(Math.sin(a) * 5);
            w.getBlockAt(x, 72, z).setType(Material.AMETHYST_BLOCK, false);
            w.getBlockAt(x, 73, z).setType(Material.END_ROD, false);
        }

        // Twelve monumental pylons around the perimeter, each with a lit crown.
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2.0 * i / 12.0;
            int cx = (int) Math.round(Math.cos(a) * 31);
            int cz = (int) Math.round(Math.sin(a) * 31);
            int height = 9 + (i % 3) * 2;
            for (int y = 71; y <= 71 + height; y++) {
                for (int ox = -1; ox <= 1; ox++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        boolean edge = Math.abs(ox) == 1 || Math.abs(oz) == 1;
                        if (edge) w.getBlockAt(cx + ox, y, cz + oz)
                                .setType(y == 71 + height ? Material.AMETHYST_BLOCK : Material.OBSIDIAN, false);
                    }
                }
            }
            w.getBlockAt(cx, 72 + height, cz).setType(Material.SEA_LANTERN, false);
            w.getBlockAt(cx, 73 + height, cz).setType(Material.AMETHYST_BLOCK, false);
            w.spawnParticle(Particle.PORTAL, cx + 0.5, 75 + height, cz + 0.5, 35, 0.8, 1.2, 0.8, 0.02);
        }

        // Four broken archways frame the cardinal approaches.
        for (int side = 0; side < 4; side++) {
            double a = Math.PI * side / 2.0;
            int cx = (int) Math.round(Math.cos(a) * 39);
            int cz = (int) Math.round(Math.sin(a) * 39);
            for (int y = 71; y <= 79; y++) {
                w.getBlockAt(cx, y, cz).setType(Material.CRYING_OBSIDIAN, false);
                w.getBlockAt(cx + (int) Math.signum(-cz), y, cz + (int) Math.signum(cx))
                        .setType(Material.OBSIDIAN, false);
            }
            for (int step = 0; step < 7; step++) {
                int x = cx + (int) Math.round(Math.cos(a) * (step - 3));
                int z = cz + (int) Math.round(Math.sin(a) * (step - 3));
                w.getBlockAt(x, 80, z).setType(step == 3 ? Material.AMETHYST_BLOCK : Material.PURPUR_BLOCK, false);
            }
        }

        // Floating fragments above the arena make the horizon feel fractured.
        Random rng = new Random(77123L);
        for (int i = 0; i < 28; i++) {
            double a = rng.nextDouble() * Math.PI * 2.0;
            int radius = 48 + rng.nextInt(17);
            int cx = (int) Math.round(Math.cos(a) * radius);
            int cz = (int) Math.round(Math.sin(a) * radius);
            int y = 84 + rng.nextInt(22);
            int size = 1 + rng.nextInt(3);
            for (int ox = -size; ox <= size; ox++) {
                for (int oz = -size; oz <= size; oz++) {
                    if (ox * ox + oz * oz <= size * size && rng.nextBoolean()) {
                        w.getBlockAt(cx + ox, y - Math.abs(ox) / 2 - Math.abs(oz) / 2, cz + oz)
                                .setType(rng.nextBoolean() ? Material.END_STONE_BRICKS : Material.OBSIDIAN, false);
                    }
                }
            }
        }

        // Safe arrival platform and a clear path toward the arena centre.
        for (int x = -3; x <= 3; x++) {
            for (int z = 14; z <= 22; z++) {
                w.getBlockAt(x, 81, z).setType((Math.abs(x) == 3 || z == 14 || z == 22)
                        ? Material.AMETHYST_BLOCK : Material.PURPUR_BLOCK, false);
                w.getBlockAt(x, 82, z).setType(Material.AIR, false);
                w.getBlockAt(x, 83, z).setType(Material.AIR, false);
            }
        }
        for (int z = 8; z <= 13; z++) {
            for (int x = -1; x <= 1; x++) w.getBlockAt(x, 70, z).setType(Material.PURPUR_BLOCK, false);
        }
        w.setStorm(true);
        w.setThundering(true);
    }

    private void runRealmAtmosphere() {
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (bossWorld == null || !bossWorld.getName().equals(BOSS_WORLD)) return;
            Location core = new Location(bossWorld, 0.5, 73.2, 0.5);
            bossWorld.spawnParticle(Particle.REVERSE_PORTAL, core, 22, 2.8, 0.25, 2.8, 0.025);
            bossWorld.spawnParticle(Particle.END_ROD, core.clone().add(0, 1.5, 0), 5, 1.2, 0.6, 1.2, 0.01);
            if (bossAlive && liminalDragon != null && liminalDragon.isValid()) {
                Location dragon = liminalDragon.getLocation();
                bossWorld.spawnParticle(Particle.PORTAL, dragon, 18, 2.2, 1.0, 2.2, 0.03);
                if (new Random().nextInt(5) == 0) {
                    bossWorld.playSound(dragon, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.55f, 0.55f);
                }
            }
        }, 20L, 20L);
    }

    private void runBossPulse() {
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!bossAlive || liminalDragon == null || !liminalDragon.isValid() || liminalDragon.isDead()) return;
            Location center = liminalDragon.getLocation();
            bossWorld.spawnParticle(Particle.DRAGON_BREATH, center, 45, 2.5, 1.2, 2.5, 0.02);
            for (Entity entity : bossWorld.getNearbyEntities(center, 13, 9, 13)) {
                if (entity instanceof Player p) {
                    Vector pull = center.toVector().subtract(p.getLocation().toVector()).normalize().multiply(0.22);
                    p.setVelocity(p.getVelocity().add(pull));
                    if (p.getLocation().distanceSquared(center) < 20) p.damage(3.0, liminalDragon);
                }
            }
            if (new Random().nextInt(5)==0) {
                bossWorld.strikeLightningEffect(center);
                bossWorld.createExplosion(center, 2.0f, false, false, liminalDragon);
            }
        }, 60L, 80L);
    }

    @EventHandler public void onRiftSlashHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        Byte mark = projectile.getPersistentDataContainer().get(slashKey, PersistentDataType.BYTE);
        if (mark == null || mark != 1) return;
        if (event.getHitEntity() instanceof LivingEntity target) {
            if (projectile.getShooter() instanceof Player shooter) target.damage(12.0, shooter);
            target.getWorld().spawnParticle(Particle.REVERSE_PORTAL, target.getLocation(), 45, 0.5, 0.7, 0.5, 0.12);
        }
        projectile.getWorld().spawnParticle(Particle.PORTAL, projectile.getLocation(), 35, 0.4, 0.4, 0.4, 0.1);
    }

    @EventHandler public void onWeaponUse(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null || !isWeapon(item)) return;
        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            if (event.getPlayer().isSneaking()) voidstep(event.getPlayer()); else riftSlash(event.getPlayer());
        } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            if (event.getPlayer().isSneaking()) universeCollapse(event.getPlayer()); else realityBreak(event.getPlayer());
        }
    }

    private boolean ready(Player p, String ability, long ms) {
        String k=p.getUniqueId()+":"+ability; long now=System.currentTimeMillis();
        if (cooldowns.getOrDefault(UUID.nameUUIDFromBytes(k.getBytes()),0L)>now) { p.sendActionBar(ChatColor.LIGHT_PURPLE+"Rift stabilizing..."); return false; }
        cooldowns.put(UUID.nameUUIDFromBytes(k.getBytes()),now+ms); return true;
    }
    private String abilityName(int id) {
        return switch (id) {
            case 1 -> "Rift Slash";
            case 2 -> "Voidstep";
            case 3 -> "Reality Break";
            case 4 -> "Universe Collapse";
            case 5 -> "Gravity Well";
            case 6 -> "Phase Shield";
            case 7 -> "Starfall";
            case 8 -> "Time Fracture";
            case 9 -> "Singularity";
            case 10 -> "Liminal Surge";
            default -> "Unknown";
        };
    }

    private void useUnlockedAbility(Player p, int id) {
        int unlocked = getConfig().getInt("progress.unlocked-abilities", 0);
        if (id < 1 || id > 10) { p.sendMessage(ChatColor.RED + "Choose an ability from 1 to 10."); return; }
        if (id > unlocked) { p.sendMessage(ChatColor.RED + "That ability is locked. Unlocked: " + unlocked + "/10."); return; }
        switch (id) {
            case 1 -> riftSlash(p);
            case 2 -> voidstep(p);
            case 3 -> realityBreak(p);
            case 4 -> universeCollapse(p);
            case 5 -> gravityWell(p);
            case 6 -> phaseShield(p);
            case 7 -> starfall(p);
            case 8 -> timeFracture(p);
            case 9 -> singularity(p);
            case 10 -> liminalSurge(p);
        }
    }

    private Location abilityTarget(Player p, int range) {
        Block target = p.getTargetBlockExact(range);
        return target == null ? p.getLocation().add(p.getLocation().getDirection().multiply(Math.min(8, range))) : target.getLocation().add(0.5, 1, 0.5);
    }

    private void gravityWell(Player p) {
        if (!ready(p, "gravity", 18000)) return;
        Location c = abilityTarget(p, 18);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c, 220, 3, 2, 3, 0.15);
        for (Entity e : p.getWorld().getNearbyEntities(c, 8, 6, 8)) if (e instanceof LivingEntity le && e != p) {
            Vector pull = c.toVector().subtract(e.getLocation().toVector()).normalize().multiply(0.8);
            e.setVelocity(pull); le.damage(5, p);
        }
        p.playSound(c, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
    }

    private void phaseShield(Player p) {
        if (!ready(p, "shield", 30000)) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 6, 2, false, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 20 * 6, 0, false, false, true));
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 90, 1, 1, 1, 0.08);
        p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.5f);
    }

    private void starfall(Player p) {
        if (!ready(p, "starfall", 25000)) return;
        Location c = abilityTarget(p, 24);
        p.getWorld().spawnParticle(Particle.FIREWORK, c.clone().add(0, 8, 0), 120, 3, 4, 3, 0.08);
        p.getWorld().strikeLightningEffect(c);
        for (Entity e : p.getWorld().getNearbyEntities(c, 5, 4, 5)) if (e instanceof LivingEntity le && e != p) le.damage(12, p);
        p.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.7f);
    }

    private void timeFracture(Player p) {
        if (!ready(p, "timefracture", 30000)) return;
        Location c = abilityTarget(p, 20);
        p.getWorld().spawnParticle(Particle.PORTAL, c, 180, 4, 2, 4, 0.1);
        for (Entity e : p.getWorld().getNearbyEntities(c, 7, 5, 7)) if (e instanceof LivingEntity le && e != p) {
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 5, 3, false, true, true));
            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 20 * 5, 1, false, true, true));
        }
        p.playSound(c, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.5f);
    }

    private void singularity(Player p) {
        if (!ready(p, "singularity", 45000)) return;
        Location c = abilityTarget(p, 24);
        p.getWorld().spawnParticle(Particle.DRAGON_BREATH, c, 350, 2, 2, 2, 0.04);
        for (Entity e : p.getWorld().getNearbyEntities(c, 10, 7, 10)) if (e instanceof LivingEntity le && e != p) {
            e.setVelocity(c.toVector().subtract(e.getLocation().toVector()).normalize().multiply(1.1));
            le.damage(14, p);
        }
        p.playSound(c, Sound.ENTITY_ENDERMAN_STARE, 1f, 0.5f);
    }

    private void liminalSurge(Player p) {
        if (!ready(p, "surge", 60000)) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 10, 2, false, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 20 * 10, 1, false, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 10, 1, false, true, true));
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation(), 180, 1, 1, 1, 0.15);
        p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 1.6f);
    }

    private void riftSlash(Player p) {
        if (!ready(p,"slash",1800)) return;
        Location start=p.getEyeLocation(); Vector dir=start.getDirection().normalize();
        Snowball bolt=p.launchProjectile(Snowball.class); bolt.setVelocity(dir.multiply(2.2)); bolt.setCustomName("LU_RIFT_SLASH");
        bolt.getPersistentDataContainer().set(slashKey,PersistentDataType.BYTE,(byte)1);
        p.getWorld().playSound(p.getLocation(),Sound.ENTITY_ENDERMAN_TELEPORT,1f,0.6f);
        p.getWorld().spawnParticle(Particle.PORTAL,start,35,0.2,0.2,0.2,0.08);
    }
    private void voidstep(Player p) {
        if (!ready(p,"voidstep",9000)) return;
        Location target=p.getTargetBlockExact(18)==null?p.getLocation().add(p.getLocation().getDirection().multiply(8)):p.getTargetBlockExact(18).getLocation().add(0,1,0);
        target.setYaw(p.getLocation().getYaw()); target.setPitch(p.getLocation().getPitch());
        p.getWorld().spawnParticle(Particle.PORTAL,p.getLocation(),65,0.5,1,0.5,0.2); p.teleport(target);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL,target,65,0.5,1,0.5,0.2);
        p.playSound(target,Sound.ENTITY_ENDERMAN_TELEPORT,1f,1.4f);
    }
    private void realityBreak(Player p) {
        if (!ready(p,"reality",14000)) return;
        Location c=p.getTargetBlockExact(22)==null?p.getLocation().add(p.getLocation().getDirection().multiply(7)):p.getTargetBlockExact(22).getLocation().add(0,1,0);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL,c,180,4,2,4,0.25);
        for (Entity e:p.getWorld().getNearbyEntities(c,7,5,7)) if (e instanceof LivingEntity le && e!=p) {
            Vector v=c.toVector().subtract(e.getLocation().toVector()).normalize().multiply(0.75); e.setVelocity(v); le.damage(7,p);
        }
        p.getWorld().playSound(c,Sound.ENTITY_WARDEN_SONIC_BOOM,1f,0.7f);
    }
    private void universeCollapse(Player p) {
        if (!ready(p,"collapse",60000)) return;
        Location c=p.getTargetBlockExact(28)==null?p.getLocation().add(p.getLocation().getDirection().multiply(10)):p.getTargetBlockExact(28).getLocation().add(0,1,0);
        p.getWorld().spawnParticle(Particle.DRAGON_BREATH,c,500,5,3,5,0.12);
        p.getWorld().spawnParticle(Particle.EXPLOSION,c,35,2,2,2,0.1);
        p.getWorld().playSound(c,Sound.ENTITY_ENDER_DRAGON_GROWL,2f,0.6f);
        for (Entity e:p.getWorld().getNearbyEntities(c,10,7,10)) if (e instanceof LivingEntity le && e!=p) { le.damage(18,p); e.setVelocity(new Vector(0,0.9,0)); }
        p.getWorld().createExplosion(c,3.0f,false,false,p);
    }

    private boolean isWeapon(ItemStack item) {
        if (!item.hasItemMeta()) return false;
        Byte mark=item.getItemMeta().getPersistentDataContainer().get(weaponKey,PersistentDataType.BYTE);
        return mark!=null && mark==1;
    }
    private ItemStack createWeapon() {
        ItemStack sword=new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta=sword.getItemMeta();
        meta.setDisplayName(ChatColor.DARK_PURPLE+"✦ "+ChatColor.LIGHT_PURPLE+"Liminal Universe "+ChatColor.DARK_PURPLE+"✦");
        meta.setLore(List.of(ChatColor.GRAY+"One of one",ChatColor.LIGHT_PURPLE+"Right click: Rift Slash",ChatColor.LIGHT_PURPLE+"Shift + right click: Voidstep",ChatColor.LIGHT_PURPLE+"Left click: Reality Break",ChatColor.LIGHT_PURPLE+"Shift + left click: Universe Collapse"));
        meta.setUnbreakable(true);
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(new NamespacedKey(this, "lu_attack_damage"), 1.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.setCustomModelData(WEAPON_MODEL);
        meta.getPersistentDataContainer().set(weaponKey,PersistentDataType.BYTE,(byte)1);
        sword.setItemMeta(meta); return sword;
    }
    private void giveWeapon(Player p) {
        if (getConfig().getBoolean("weapon.exists")) return;
        p.getInventory().addItem(createWeapon());
        getConfig().set("weapon.exists",true); getConfig().set("weapon.owner",p.getName()); saveConfig();
        Bukkit.broadcastMessage(ChatColor.DARK_PURPLE+"[LU] "+ChatColor.LIGHT_PURPLE+p.getName()+" has claimed the one-of-one Liminal Universe.");
    }

    @EventHandler public void onAltarUse(PlayerInteractEvent event) {
        if (event.getAction()!=Action.RIGHT_CLICK_BLOCK || event.getClickedBlock()==null || event.getClickedBlock().getType()!=Material.LODESTONE) return;
        Player p=event.getPlayer();
        if (!getConfig().getBoolean("progress.liminal-dragon-defeated")) { p.sendMessage(ChatColor.RED+"The Liminal Dragon must be defeated before the altar can awaken."); return; }
        if (getConfig().getBoolean("weapon.exists")) { p.sendMessage(ChatColor.RED+"The one-of-one Liminal Universe already exists."); return; }
        if (!hasIngredients(p.getInventory())) { p.sendMessage(ChatColor.LIGHT_PURPLE+"The altar requires: 1 Nether Star, 1 Dragon Egg, 16 Echo Shards, 8 Netherite Ingots, 32 Amethyst Shards, 4 End Crystals, 1 Heart of the Sea."); return; }
        remove(p.getInventory(),Material.NETHER_STAR,1); remove(p.getInventory(),Material.DRAGON_EGG,1); remove(p.getInventory(),Material.ECHO_SHARD,16); remove(p.getInventory(),Material.NETHERITE_INGOT,8); remove(p.getInventory(),Material.AMETHYST_SHARD,32); remove(p.getInventory(),Material.END_CRYSTAL,4); remove(p.getInventory(),Material.HEART_OF_THE_SEA,1);
        giveWeapon(p); p.getWorld().spawnParticle(Particle.REVERSE_PORTAL,event.getClickedBlock().getLocation().add(0.5,1,0.5),300,2,2,2,0.2); p.playSound(p.getLocation(),Sound.UI_TOAST_CHALLENGE_COMPLETE,1f,0.7f);
        event.setCancelled(true);
    }
    private boolean hasIngredients(PlayerInventory inv) {
        return count(inv,Material.NETHER_STAR)>=1 && count(inv,Material.DRAGON_EGG)>=1 && count(inv,Material.ECHO_SHARD)>=16 && count(inv,Material.NETHERITE_INGOT)>=8 && count(inv,Material.AMETHYST_SHARD)>=32 && count(inv,Material.END_CRYSTAL)>=4 && count(inv,Material.HEART_OF_THE_SEA)>=1;
    }
    private int count(PlayerInventory inv,Material m) { int n=0; for(ItemStack i:inv.getContents()) if(i!=null&&i.getType()==m)n+=i.getAmount(); return n; }
    private void remove(PlayerInventory inv,Material m,int amount) { for(ItemStack i:inv.getContents()) { if(i==null||i.getType()!=m)continue; int take=Math.min(amount,i.getAmount()); i.setAmount(i.getAmount()-take); amount-=take; if(amount<=0)break; } }
}