package com.lu.core;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.List;

public final class ShatteredTimelineStory implements Listener {
    private static final String WORLD_NAME = "lu_shattered_timeline";
    private final LUPlugin plugin;

    public ShatteredTimelineStory(LUPlugin plugin) {
        this.plugin = plugin;
    }

    public void recordVanillaDragonDeath(org.bukkit.entity.EnderDragon dragon) {
        if (dragon.getWorld().getEnvironment() != World.Environment.THE_END) return;
        int recorded = plugin.getConfig().getInt("story.vanilla-dragon-deaths", 0);
        // Migrate worlds where the first dragon was defeated before this story update existed.
        int previous = Math.max(recorded, plugin.getConfig().getBoolean("progress.first-dragon-defeated") ? 1 : 0);
        int deaths = previous + 1;
        plugin.getConfig().set("story.vanilla-dragon-deaths", deaths);
        if (deaths >= 2 && !plugin.getConfig().getBoolean("story.shattered-timeline-unlocked")) {
            plugin.getConfig().set("story.shattered-timeline-unlocked", true);
            plugin.saveConfig();
            World world = createOrLoadWorld();
            Bukkit.broadcastMessage(ChatColor.DARK_PURPLE + "✦ THE SECOND SEAL HAS BROKEN ✦");
            Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "The End remembers. A lost timeline has surfaced.");
            Bukkit.broadcastMessage(ChatColor.GRAY + "Use /lu story to read the journal and /lu story enter to investigate.");
            if (world != null) {
                world.spawnParticle(Particle.REVERSE_PORTAL, new Location(world, 0.5, 82, 0.5), 180, 5, 3, 5, 0.12);
                world.playSound(new Location(world, 0.5, 82, 0.5), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.55f);
            }
        } else {
            plugin.saveConfig();
        }
    }

    public void showJournal(CommandSender sender) {
        int deaths = plugin.getConfig().getInt("story.vanilla-dragon-deaths", 0);
        boolean unlocked = plugin.getConfig().getBoolean("story.shattered-timeline-unlocked");
        int memories = plugin.getConfig().getInt("story.memories-found", 0);
        sender.sendMessage(ChatColor.DARK_PURPLE + "===== THE SHATTERED TIMELINE =====");
        sender.sendMessage(ChatColor.GRAY + "Vanilla dragon defeats: " + deaths + "/2");
        sender.sendMessage(ChatColor.GRAY + "Timeline: " + (unlocked ? ChatColor.GREEN + "discovered" : ChatColor.RED + "sealed"));
        sender.sendMessage(ChatColor.GRAY + "Recovered memories: " + ChatColor.LIGHT_PURPLE + memories + "/3");
        sender.sendMessage(ChatColor.WHITE + "A signal speaks of a timeline that was erased.");
        sender.sendMessage(ChatColor.WHITE + "The Observer left three memories behind.");
        if (!unlocked) sender.sendMessage(ChatColor.RED + "The second Ender Dragon defeat has not happened yet.");
        else if (memories < 3) sender.sendMessage(ChatColor.LIGHT_PURPLE + "Find the three amethyst memory anchors in the Shattered Timeline.");
        else if (!plugin.getConfig().getBoolean("story.observer-cutscene-complete")) {
            sender.sendMessage(ChatColor.GOLD + "All memories recovered. Use /lu story archive to reach the Observer's Archive.");
        } else {
            sender.sendMessage(ChatColor.GOLD + "The Observer's message has been recovered. A new signal remains beyond the fracture.");
        }
    }

    public void enter(Player player) {
        if (!plugin.getConfig().getBoolean("story.shattered-timeline-unlocked")) {
            player.sendMessage(ChatColor.RED + "The Shattered Timeline is still sealed. Defeat the vanilla Ender Dragon twice.");
            return;
        }
        World world = createOrLoadWorld();
        if (world == null) {
            player.sendMessage(ChatColor.RED + "The Shattered Timeline could not be loaded. Check the server console.");
            return;
        }
        player.teleport(new Location(world, 0.5, 82, 12.5, 180f, 0f));
        player.sendTitle(ChatColor.DARK_PURPLE + "THE SHATTERED TIMELINE",
                ChatColor.LIGHT_PURPLE + "A world that should no longer exist", 10, 70, 20);
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 1f, 0.65f);
        player.sendMessage(ChatColor.GRAY + "Three memories remain. Find the glowing amethyst anchors.");
    }

    @EventHandler
    public void onArchiveInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (!clicked.getWorld().getName().equals(WORLD_NAME)) return;
        if (clicked.getX() != 55 || clicked.getY() != 80 || clicked.getZ() != -5) return;
        event.setCancelled(true);
        if (plugin.getConfig().getInt("story.memories-found", 0) < 3) {
            player.sendMessage(ChatColor.RED + "The archive is sealed. Recover all three memories first.");
            player.sendMessage(ChatColor.GRAY + "Memories recovered: " + plugin.getConfig().getInt("story.memories-found", 0) + "/3");
            return;
        }
        if (plugin.getConfig().getBoolean("story.observer-cutscene-complete")) {
            player.sendMessage(ChatColor.LIGHT_PURPLE + "The archive is silent now. The Observer's message has been recovered.");
            return;
        }
        if (plugin.getConfig().getBoolean("story.observer-cutscene-started")) {
            player.sendMessage(ChatColor.GRAY + "The archive is already revealing its memory. Stay nearby.");
            return;
        }
        startObserverCutscene(player);
    }

    public void enterArchive(Player player) {
        if (plugin.getConfig().getInt("story.memories-found", 0) < 3) {
            player.sendMessage(ChatColor.RED + "Recover all three memories before entering the Observer's Archive.");
            return;
        }
        World world = createOrLoadWorld();
        if (world == null) {
            player.sendMessage(ChatColor.RED + "The Shattered Timeline could not be loaded. Check the server console.");
            return;
        }
        player.teleport(new Location(world, 55.5, 79, 1.5, 180f, 0f));
        player.sendTitle(ChatColor.DARK_PURPLE + "THE OBSERVER'S ARCHIVE", ChatColor.GRAY + "The final memory is waiting", 10, 55, 15);
        player.sendMessage(ChatColor.LIGHT_PURPLE + "Follow the bridge into the archive and right-click the glowing amethyst core.");
    }

    private void startObserverCutscene(Player player) {
        plugin.getConfig().set("story.observer-cutscene-started", true);
        plugin.saveConfig();
        World world = player.getWorld();
        Location core = new Location(world, 55.5, 81, -4.5);
        player.closeInventory();
        player.sendMessage(ChatColor.DARK_PURPLE + "The archive awakens...");
        new BukkitRunnable() {
            private int step = 0;
            @Override public void run() {
                if (!player.isOnline() || !player.getWorld().getName().equals(WORLD_NAME)) {
                    cancel();
                    return;
                }
                switch (step) {
                    case 0 -> {
                        player.playSound(core, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 0.6f);
                        world.spawnParticle(Particle.REVERSE_PORTAL, core, 160, 2.5, 2.5, 2.5, 0.08);
                        player.sendTitle(ChatColor.DARK_PURPLE + "THE OBSERVER", ChatColor.LIGHT_PURPLE + "So... you found my archive.", 5, 55, 15);
                    }
                    case 1 -> {
                        player.playSound(core, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.65f);
                        player.sendTitle(ChatColor.LIGHT_PURPLE + "OBSERVER", ChatColor.WHITE + "You recovered the three memories.", 5, 55, 15);
                        player.sendMessage(ChatColor.GRAY + "Origin. Time. The End. Three pieces of a world I tried to leave behind.");
                    }
                    case 2 -> {
                        world.spawnParticle(Particle.END_ROD, core, 100, 3, 2, 3, 0.06);
                        player.playSound(core, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 0.7f);
                        player.sendTitle(ChatColor.LIGHT_PURPLE + "OBSERVER", ChatColor.WHITE + "I did not destroy your timeline...", 5, 60, 15);
                    }
                    case 3 -> {
                        world.spawnParticle(Particle.PORTAL, core, 220, 4, 3, 4, 0.12);
                        player.playSound(core, Sound.ENTITY_ENDERMAN_STARE, 1f, 0.55f);
                        player.sendTitle(ChatColor.DARK_PURPLE + "THE TRUTH", ChatColor.LIGHT_PURPLE + "I replaced it.", 5, 80, 20);
                    }
                    case 4 -> {
                        player.playSound(core, Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 0.65f);
                        player.sendTitle(ChatColor.WHITE + "THE ORIGINAL TIMELINE", ChatColor.GRAY + "Still exists beyond the fracture.", 5, 70, 20);
                    }
                    case 5 -> {
                        player.sendTitle(ChatColor.GOLD + "ARCHIVE COMPLETE", ChatColor.LIGHT_PURPLE + "A signal remains... far beyond this place.", 5, 80, 20);
                        player.sendMessage(ChatColor.GOLD + "✦ THE OBSERVER'S RECORD IS COMPLETE ✦");
                        player.sendMessage(ChatColor.GRAY + "A new signal has appeared beyond the fracture.");
                        plugin.getConfig().set("story.observer-cutscene-complete", true);
                        plugin.getConfig().set("story.observer-revealed", true);
                        plugin.saveConfig();
                    }
                    case 6 -> {
                        cancel();
                        return;
                    }
                }
                step++;
            }
        }.runTaskTimer(plugin, 0L, 60L);
    }

    @EventHandler
    public void onMemoryAnchor(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        Player player = event.getPlayer();
        World world = event.getClickedBlock().getWorld();
        if (!world.getName().equals(WORLD_NAME)) return;
        if (!plugin.getConfig().getBoolean("story.shattered-timeline-unlocked")) return;

        int[][] anchors = {{-24, 79, -12}, {24, 79, -12}, {0, 79, 28}};
        for (int i = 0; i < anchors.length; i++) {
            int[] a = anchors[i];
            if (event.getClickedBlock().getX() != a[0] ||
                event.getClickedBlock().getY() != a[1] ||
                event.getClickedBlock().getZ() != a[2]) continue;

            String key = "story.memory-" + (i + 1);
            if (plugin.getConfig().getBoolean(key)) {
                player.sendMessage(ChatColor.GRAY + "This memory has already been recovered.");
                return;
            }
            plugin.getConfig().set(key, true);
            int count = plugin.getConfig().getInt("story.memories-found", 0) + 1;
            plugin.getConfig().set("story.memories-found", count);
            plugin.saveConfig();
            world.spawnParticle(Particle.END_ROD, event.getClickedBlock().getLocation().add(0.5, 1, 0.5), 100, 1.2, 1.5, 1.2, 0.08);
            world.playSound(event.getClickedBlock().getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
            String[] names = {"Memory of Origin", "Memory of Time", "Memory of the End"};
            player.sendTitle(ChatColor.LIGHT_PURPLE + names[i], ChatColor.GRAY + "Memory recovered: " + count + "/3", 5, 45, 15);
            Bukkit.broadcastMessage(ChatColor.DARK_PURPLE + "[LU] " + ChatColor.LIGHT_PURPLE + player.getName() + " recovered " + names[i] + ".");
            if (count == 3) {
                Bukkit.broadcastMessage(ChatColor.GOLD + "THE OBSERVER'S RECORD IS COMPLETE.");
                Bukkit.broadcastMessage(ChatColor.GRAY + "\"The timeline was not destroyed. It was replaced.\"");
            }
            event.setCancelled(true);
            return;
        }
    }

    private World createOrLoadWorld() {
        World world = Bukkit.getWorld(WORLD_NAME);
        if (world == null) {
            WorldCreator creator = new WorldCreator(WORLD_NAME);
            creator.environment(World.Environment.NORMAL);
            creator.type(WorldType.NORMAL);
            creator.generateStructures(false);
            world = Bukkit.createWorld(creator);
        }
        if (world == null) {
            plugin.getLogger().severe("Could not create " + WORLD_NAME);
            return null;
        }
        if (!plugin.getConfig().getBoolean("story.shattered-world-built")) {
            buildWorld(world);
            plugin.getConfig().set("story.shattered-world-built", true);
            plugin.saveConfig();
        }
        // Apply the archive upgrade separately so existing Shattered Timeline worlds receive it too.
        if (!plugin.getConfig().getBoolean("story.observer-archive-built")) {
            buildArchive(world);
            plugin.getConfig().set("story.observer-archive-built", true);
            plugin.saveConfig();
        }
        return world;
    }

    private void buildWorld(World world) {
        world.setTime(18000);
        world.setStorm(false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setSpawnLocation(0, 82, 12);

        for (int x = -42; x <= 42; x++) {
            for (int z = -42; z <= 42; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 39) continue;
                Material floor = d > 34 ? Material.CRYING_OBSIDIAN :
                        d > 24 ? Material.DEEPSLATE_BRICKS :
                        ((x + z) % 7 == 0 ? Material.AMETHYST_BLOCK : Material.POLISHED_DEEPSLATE);
                world.getBlockAt(x, 78, z).setType(floor, false);
                world.getBlockAt(x, 79, z).setType(Material.AIR, false);
                world.getBlockAt(x, 80, z).setType(Material.AIR, false);
                world.getBlockAt(x, 81, z).setType(Material.AIR, false);
            }
        }

        // Central broken clock monument.
        for (int y = 79; y <= 96; y++) {
            world.getBlockAt(-2, y, 0).setType(Material.POLISHED_DEEPSLATE, false);
            world.getBlockAt(2, y, 0).setType(Material.POLISHED_DEEPSLATE, false);
        }
        for (int x = -2; x <= 2; x++) {
            world.getBlockAt(x, 96, 0).setType(Material.AMETHYST_BLOCK, false);
            world.getBlockAt(x, 90, 0).setType(Material.CRYING_OBSIDIAN, false);
        }
        world.getBlockAt(0, 91, 0).setType(Material.LODESTONE, false);
        world.getBlockAt(0, 92, 0).setType(Material.BEACON, false);

        // Three memory sites, each framed by a distinct ruin.
        buildMemorySite(world, -24, 79, -12, Material.MOSSY_STONE_BRICKS);
        buildMemorySite(world, 24, 79, -12, Material.POLISHED_BLACKSTONE_BRICKS);
        buildMemorySite(world, 0, 79, 28, Material.END_STONE_BRICKS);

        // Bridge and platform leading to the Observer's Archive.
        for (int x = 39; x <= 47; x++) {
            for (int z = -8; z <= -2; z++) {
                world.getBlockAt(x, 78, z).setType(Material.DEEPSLATE_BRICKS, false);
            }
        }
        for (int x = 47; x <= 63; x++) {
            for (int z = -13; z <= 3; z++) {
                world.getBlockAt(x, 78, z).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
            }
        }
        // Observer's silent archive at the far edge, with an open southern entrance.
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                if (Math.abs(x) == 7 || Math.abs(z) == 7) {
                    boolean doorway = z == 7 && Math.abs(x) <= 2;
                    if (doorway) continue;
                    for (int y = 79; y <= 86; y++) {
                        world.getBlockAt(x + 55, y, z - 5).setType(Material.DEEPSLATE_BRICKS, false);
                    }
                }
            }
        }
        // Entrance pillars and the archive's suspended memory core.
        for (int y = 79; y <= 85; y++) {
            world.getBlockAt(52, y, 2).setType(Material.CRYING_OBSIDIAN, false);
            world.getBlockAt(58, y, 2).setType(Material.CRYING_OBSIDIAN, false);
        }
        world.getBlockAt(55, 80, -5).setType(Material.AMETHYST_BLOCK, false);
        world.getBlockAt(55, 81, -5).setType(Material.END_ROD, false);
        world.spawnParticle(Particle.REVERSE_PORTAL, new Location(world, 0.5, 82, 0.5), 120, 4, 2, 4, 0.08);
    }

    private void buildArchive(World world) {
        for (int x = 39; x <= 47; x++) {
            for (int z = -8; z <= -2; z++) {
                world.getBlockAt(x, 78, z).setType(Material.DEEPSLATE_BRICKS, false);
            }
        }
        for (int x = 47; x <= 63; x++) {
            for (int z = -13; z <= 3; z++) {
                world.getBlockAt(x, 78, z).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
            }
        }
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                if (Math.abs(x) == 7 || Math.abs(z) == 7) {
                    boolean doorway = z == 7 && Math.abs(x) <= 2;
                    if (doorway) continue;
                    for (int y = 79; y <= 86; y++) {
                        world.getBlockAt(x + 55, y, z - 5).setType(Material.DEEPSLATE_BRICKS, false);
                    }
                }
            }
        }
        for (int y = 79; y <= 85; y++) {
            world.getBlockAt(52, y, 2).setType(Material.CRYING_OBSIDIAN, false);
            world.getBlockAt(58, y, 2).setType(Material.CRYING_OBSIDIAN, false);
        }
        world.getBlockAt(55, 80, -5).setType(Material.AMETHYST_BLOCK, false);
        world.getBlockAt(55, 81, -5).setType(Material.END_ROD, false);
        world.spawnParticle(Particle.REVERSE_PORTAL, new Location(world, 55.5, 82, -4.5), 90, 2, 2, 2, 0.06);
    }

    private void buildMemorySite(World world, int x, int y, int z, Material brick) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.abs(dx) == 4 || Math.abs(dz) == 4) {
                    world.getBlockAt(x + dx, y - 1, z + dz).setType(brick, false);
                }
            }
        }
        for (int h = 0; h < 5; h++) {
            world.getBlockAt(x - 3, y + h, z - 3).setType(Material.CRYING_OBSIDIAN, false);
            world.getBlockAt(x + 3, y + h, z - 3).setType(Material.CRYING_OBSIDIAN, false);
            world.getBlockAt(x - 3, y + h, z + 3).setType(Material.CRYING_OBSIDIAN, false);
            world.getBlockAt(x + 3, y + h, z + 3).setType(Material.CRYING_OBSIDIAN, false);
        }
        world.getBlockAt(x, y, z).setType(Material.AMETHYST_BLOCK, false);
        world.getBlockAt(x, y + 1, z).setType(Material.AIR, false);
        world.getBlockAt(x, y + 2, z).setType(Material.END_ROD, false);
        world.spawnParticle(Particle.END_ROD, new Location(world, x + 0.5, y + 2, z + 0.5), 25, 0.7, 1, 0.7, 0.02);
    }
}
