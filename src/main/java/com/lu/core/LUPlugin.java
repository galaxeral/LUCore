package com.lu.core;

import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Comparator;
import java.util.Objects;
import java.util.Random;

public final class LUPlugin extends JavaPlugin implements Listener {
    private boolean bossAlive = false;
    private EnderDragon liminalDragon;
    private World bossWorld;
    private ShatteredTimelineStory shatteredTimeline;

    private static final String BOSS_WORLD = "lu_liminal_realm";

    @Override public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        shatteredTimeline = new ShatteredTimelineStory(this);
        getServer().getPluginManager().registerEvents(shatteredTimeline, this);
        Objects.requireNonNull(getCommand("lu")).setExecutor(this);
        getLogger().info("LU Core safe build enabled. Dragon progression and story systems loaded.");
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
                if (args[1].equalsIgnoreCase("archive")) {
                    if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                    shatteredTimeline.enterArchive(player);
                    return true;
                }
                sender.sendMessage(ChatColor.GRAY + "Usage: /lu story [journal|enter|archive]");
                return true;
            }
            if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] " + ChatColor.WHITE + "First dragon: " + (getConfig().getBoolean("progress.first-dragon-defeated") ? ChatColor.GREEN + "defeated" : ChatColor.RED + "not defeated"));
                sender.sendMessage(ChatColor.LIGHT_PURPLE + "[LU] " + ChatColor.WHITE + "Liminal Dragon: " + (getConfig().getBoolean("progress.liminal-dragon-defeated") ? ChatColor.GREEN + "defeated" : bossAlive ? ChatColor.GOLD + "alive" : ChatColor.RED + "locked / not started"));
                return true;
            }
            if (args[0].equalsIgnoreCase("dragon") && args.length > 1 && args[1].equalsIgnoreCase("start")) {
                if (!(sender instanceof Player player)) { sender.sendMessage("Players only."); return true; }
                if (!player.hasPermission("lu.admin")) { player.sendMessage(ChatColor.RED + "No permission."); return true; }
                if (!getConfig().getBoolean("progress.first-dragon-defeated")) { player.sendMessage(ChatColor.RED + "Defeat the normal Ender Dragon first."); return true; }
                startLiminalDragon(player);
                return true;
            }
            sender.sendMessage(ChatColor.GRAY + "Usage: /lu status | /lu dragon start | /lu story [journal|enter|archive]");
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
            getConfig().set("progress.liminal-dragon-defeated", true);
            saveConfig();
            bossAlive = false;
            Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "✦ THE LIMINAL DRAGON HAS FALLEN ✦");
            Bukkit.broadcastMessage(ChatColor.GRAY + "The Liminal Realm has gone quiet.");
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
            liminalDragon.setAI(false);
            bossWorld.spawnParticle(Particle.EXPLOSION, spawn, 18, 2.5, 2.0, 2.5, 0.08);
            bossWorld.spawnParticle(Particle.PORTAL, spawn, 220, 4.0, 2.0, 4.0, 0.18);
            bossWorld.playSound(spawn, Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 0.7f);
            Bukkit.broadcastMessage(ChatColor.DARK_PURPLE + "THE LIMINAL DRAGON " + ChatColor.LIGHT_PURPLE + "has awakened.");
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

}
