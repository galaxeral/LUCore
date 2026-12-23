package com.lu.core;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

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
        else sender.sendMessage(ChatColor.GOLD + "All memories recovered. The Observer's record is complete.");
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

        // Observer's silent archive at the far edge.
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                if (Math.abs(x) == 7 || Math.abs(z) == 7) {
                    for (int y = 79; y <= 86; y++) {
                        world.getBlockAt(x + 55, y, z - 5).setType(Material.DEEPSLATE_BRICKS, false);
                    }
                }
            }
        }
        world.getBlockAt(55, 87, -5).setType(Material.AMETHYST_BLOCK, false);
        world.spawnParticle(Particle.REVERSE_PORTAL, new Location(world, 0.5, 82, 0.5), 120, 4, 2, 4, 0.08);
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
