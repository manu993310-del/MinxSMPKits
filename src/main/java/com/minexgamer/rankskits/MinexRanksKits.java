package com.minexgamer.rankskits;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class MinexRanksKits extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();
    private final Map<String, RankData> ranks = new LinkedHashMap<>();
    private final Map<String, KitData> kits = new LinkedHashMap<>();

    private static final String GUI_TITLE = gradient("Minex SMP Kits", "#00F5FF", "#3B82F6", true);
    private static final String PREVIEW_PREFIX = ChatColor.DARK_GRAY + "Preview: ";
    private static final long COOLDOWN_MILLIS = TimeUnit.DAYS.toMillis(7); // 7 Days Cooldown

    @Override
    public void onEnable() {
        setupDataFile();
        setupDefaultRanks();
        setupDefaultKits();

        Bukkit.getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("kit")).setExecutor(this);
        Objects.requireNonNull(getCommand("setrank")).setExecutor(this);
        Objects.requireNonNull(getCommand("setrank")).setTabCompleter(this);
        Objects.requireNonNull(getCommand("ranks")).setExecutor(this);

        for (Player player : Bukkit.getOnlinePlayers()) {
            applyPlayerRank(player);
        }
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new MinexPlaceholderExpansion(this).register();
            getLogger().info("PlaceholderAPI hooked! Use %minex_rank% in your scoreboard.");
        }

        getLogger().info("MinexRanksKits v2.0 (Gradient Ranks + Tab/Nametag + Maxed Kits) Enabled!");
    }

    @Override
    public void onDisable() {
        saveDataFile();
        for (PermissionAttachment att : attachments.values()) {
            att.remove();
        }
        attachments.clear();
    }

    private void setupDataFile() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        dataFile = new File(getDataFolder(), "playerdata.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveDataFile() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void setupDefaultRanks() {
        // BulletMC / Hypixel Style <Rank> Gradient Badges (Weight controls Tab sorting order: 01 = Top)
        ranks.put("owner", new RankData("OWNER", formatBadge("OWNER", "#38BDF8", "#FFFFFF"), "01_owner",
                Arrays.asList("*")));
        ranks.put("developer", new RankData("DEVELOPER", formatBadge("DEV", "#06B6D4", "#A5F3FC"), "02_dev",
                Arrays.asList("minex.staff.dev", "minex.admin.setrank")));
        ranks.put("sr_admin", new RankData("SR_ADMIN", formatBadge("SR.ADMIN", "#DC2626", "#FCA5A5"), "03_sradmin",
                Arrays.asList("minex.staff.sradmin", "minex.admin.setrank")));
        ranks.put("admin", new RankData("ADMIN", formatBadge("ADMIN", "#EF4444", "#FDBA74"), "04_admin",
                Arrays.asList("minex.staff.admin", "minex.admin.setrank")));
        ranks.put("mod", new RankData("MOD", formatBadge("MOD", "#2563EB", "#93C5FD"), "05_mod",
                Arrays.asList("minex.staff.mod", "minecraft.command.kick")));
        ranks.put("helper", new RankData("HELPER", formatBadge("HELPER", "#16A34A", "#86EFAC"), "06_helper",
                Arrays.asList("minex.staff.helper")));
        ranks.put("trainee", new RankData("TRAINEE", formatBadge("TRAINEE", "#0D9488", "#99F6E4"), "07_trainee",
                Arrays.asList("minex.staff.trainee")));
        ranks.put("famous", new RankData("FAMOUS", formatBadge("FAMOUS", "#EAB308", "#FEF08A"), "08_famous",
                Arrays.asList("minex.staff.famous")));
        ranks.put("media", new RankData("MEDIA", formatBadge("MEDIA", "#EC4899", "#FBCFE8"), "09_media",
                Arrays.asList("minex.kit.member", "minex.kit.media")));

        // Kit Ranks (Member to Fire)
        ranks.put("fire", new RankData("FIRE", formatBadge("FIRE", "#FF2A00", "#FFD000"), "10_fire",
                Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend", "minex.kit.immortal", "minex.kit.supreme", "minex.kit.fire")));
        ranks.put("supreme", new RankData("SUPREME", formatBadge("SUPREME", "#C026D3", "#F5D0FE"), "11_supreme",
                Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend", "minex.kit.immortal", "minex.kit.supreme")));
        ranks.put("immortal", new RankData("IMMORTAL", formatBadge("IMMORTAL", "#7C3AED", "#DDD6FE"), "12_immortal",
                Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend", "minex.kit.immortal")));
        ranks.put("legend", new RankData("LEGEND", formatBadge("LEGEND", "#F59E0B", "#FEF3C7"), "13_legend",
                Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend")));
        ranks.put("pro", new RankData("PRO", formatBadge("PRO", "#0284C7", "#BAE6FD"), "14_pro",
                Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro")));
        ranks.put("mvp", new RankData("MVP", formatBadge("MVP", "#3B82F6", "#DBEAFE"), "15_mvp",
                Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp")));
        ranks.put("vip", new RankData("VIP", formatBadge("VIP", "#22C55E", "#DCFCE7"), "16_vip",
                Arrays.asList("minex.kit.member", "minex.kit.vip")));
        ranks.put("member", new RankData("MEMBER", formatBadge("Member", "#9CA3AF", "#E5E7EB"), "17_member",
                Arrays.asList("minex.kit.member")));
    }

    private void setupDefaultKits() {
        kits.put("member", new KitData("member", gradient("Member Kit", "#9CA3AF", "#F3F4F6", true), Material.LIGHT_GRAY_SHULKER_BOX, 10, buildMemberKit()));
        kits.put("vip", new KitData("vip", gradient("VIP Kit", "#22C55E", "#BBF7D0", true), Material.LIME_SHULKER_BOX, 11, buildVipKit()));
        kits.put("mvp", new KitData("mvp", gradient("MVP Kit", "#3B82F6", "#BFDBFE", true), Material.LIGHT_BLUE_SHULKER_BOX, 12, buildMvpKit()));
        kits.put("pro", new KitData("pro", gradient("PRO Kit", "#06B6D4", "#CFFAFE", true), Material.CYAN_SHULKER_BOX, 13, buildProKit()));
        kits.put("legend", new KitData("legend", gradient("LEGEND Kit", "#F59E0B", "#FEF08A", true), Material.ORANGE_SHULKER_BOX, 14, buildLegendKit()));
        kits.put("immortal", new KitData("immortal", gradient("IMMORTAL Kit", "#8B5CF6", "#EDE9FE", true), Material.PURPLE_SHULKER_BOX, 15, buildImmortalKit()));
        kits.put("supreme", new KitData("supreme", gradient("SUPREME Kit", "#D946EF", "#FAE8FF", true), Material.MAGENTA_SHULKER_BOX, 16, buildSupremeKit()));
        kits.put("fire", new KitData("fire", gradient("FIRE Kit", "#FF2A00", "#FFD000", true), Material.RED_SHULKER_BOX, 21, buildFireKit()));
        kits.put("media", new KitData("media", gradient("MEDIA Kit", "#EC4899", "#FCE7F3", true), Material.PINK_SHULKER_BOX, 23, buildMediaKit()));
    }

    // --- KIT BUILDERS (MAXED OUT + EXCELLENT ENCHANTS: NIGHT VISION, WATER BREATHING, SPEED - NO JUMP) ---

    private List<ItemStack> buildMemberKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.IRON_HELMET, "&7Member Helmet", Map.of("protection", 2, "unbreaking", 2)));
        items.add(createItem(Material.IRON_CHESTPLATE, "&7Member Chestplate", Map.of("protection", 2, "unbreaking", 2)));
        items.add(createItem(Material.IRON_LEGGINGS, "&7Member Leggings", Map.of("protection", 2, "unbreaking", 2)));
        items.add(createItem(Material.IRON_BOOTS, "&7Member Boots", Map.of("protection", 2, "unbreaking", 2)));
        items.add(createItem(Material.IRON_SWORD, "&7Member Sword", Map.of("sharpness", 2, "unbreaking", 2)));
        items.add(createItem(Material.IRON_PICKAXE, "&7Member Pickaxe", Map.of("efficiency", 3, "unbreaking", 2)));
        items.add(new ItemStack(Material.COOKED_BEEF, 32));
        return items;
    }

    private List<ItemStack> buildVipKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.IRON_HELMET, "&a&lVIP Helmet", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.IRON_CHESTPLATE, "&a&lVIP Chestplate", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.IRON_LEGGINGS, "&a&lVIP Leggings", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.IRON_BOOTS, "&a&lVIP Boots", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.IRON_SWORD, "&a&lVIP Sword", Map.of("sharpness", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.IRON_PICKAXE, "&a&lVIP Pickaxe", Map.of("efficiency", 4, "unbreaking", 3, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 12));
        items.add(new ItemStack(Material.COOKED_BEEF, 64));
        return items;
    }

    private List<ItemStack> buildMvpKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.DIAMOND_HELMET, "&b&lMVP Helmet", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.DIAMOND_CHESTPLATE, "&b&lMVP Chestplate", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.DIAMOND_LEGGINGS, "&b&lMVP Leggings", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.DIAMOND_BOOTS, "&b&lMVP Boots", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.DIAMOND_SWORD, "&b&lMVP Sword", Map.of("sharpness", 4, "fire_aspect", 1, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.DIAMOND_PICKAXE, "&b&lMVP Pickaxe", Map.of("efficiency", 4, "fortune", 2, "unbreaking", 3, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 20));
        items.add(new ItemStack(Material.ENDER_PEARL, 16));
        return items;
    }

    private List<ItemStack> buildProKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.NETHERITE_HELMET, "&3&lPRO Helmet", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&3&lPRO Chestplate", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&3&lPRO Leggings", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_BOOTS, "&3&lPRO Boots", Map.of("protection", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_SWORD, "&3&lPRO Sword", Map.of("sharpness", 4, "fire_aspect", 2, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&3&lPRO Pickaxe", Map.of("efficiency", 5, "fortune", 2, "unbreaking", 3, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 28));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 1));
        return items;
    }

    private List<ItemStack> buildLegendKit() {
        // Pure Vanilla Maxed Out Netherite (No ExcellentEnchants)
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.NETHERITE_HELMET, "&6&lLEGEND Helmet", Map.of("protection", 4, "unbreaking", 3, "mending", 1, "respiration", 3, "aqua_affinity", 1)));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&6&lLEGEND Chestplate", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&6&lLEGEND Leggings", Map.of("protection", 4, "unbreaking", 3, "mending", 1, "swift_sneak", 3)));
        items.add(createItem(Material.NETHERITE_BOOTS, "&6&lLEGEND Boots", Map.of("protection", 4, "unbreaking", 3, "mending", 1, "feather_falling", 4, "depth_strider", 3)));
        items.add(createItem(Material.NETHERITE_SWORD, "&6&lLEGEND Sword", Map.of("sharpness", 5, "fire_aspect", 2, "looting", 3, "sweeping_edge", 3, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_AXE, "&6&lLEGEND Axe", Map.of("sharpness", 5, "efficiency", 5, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&6&lLEGEND Pickaxe", Map.of("efficiency", 5, "fortune", 3, "unbreaking", 3, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 32));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 4));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 2));
        return items;
    }

    private List<ItemStack> buildImmortalKit() {
        // Maxed Vanilla + ExcellentEnchants Level 4 (Night Vision, Water Breathing, Speed 4 - NO JUMP)
        List<ItemStack> items = new ArrayList<>();

        Map<String, Integer> helmEnch = new LinkedHashMap<>();
        helmEnch.put("protection", 5);
        helmEnch.put("elemental_protection", 4);
        helmEnch.put("night_vision", 1);
        helmEnch.put("water_breathing", 1);
        helmEnch.put("aquatic", 1);
        helmEnch.put("respiration", 3);
        helmEnch.put("aqua_affinity", 1);
        helmEnch.put("unbreaking", 4);
        helmEnch.put("mending", 1);

        Map<String, Integer> chestLegsEnch = new LinkedHashMap<>();
        chestLegsEnch.put("protection", 5);
        chestLegsEnch.put("elemental_protection", 4);
        chestLegsEnch.put("fire_shield", 3);
        chestLegsEnch.put("ice_shield", 3);
        chestLegsEnch.put("unbreaking", 4);
        chestLegsEnch.put("mending", 1);

        Map<String, Integer> bootsEnch = new LinkedHashMap<>();
        bootsEnch.put("protection", 5);
        bootsEnch.put("elemental_protection", 4);
        bootsEnch.put("speed", 4);
        bootsEnch.put("sonic", 3);
        bootsEnch.put("feather_falling", 4);
        bootsEnch.put("depth_strider", 3);
        bootsEnch.put("unbreaking", 4);
        bootsEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_HELMET, "&5&lIMMORTAL Helmet", helmEnch));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&5&lIMMORTAL Chestplate", chestLegsEnch));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&5&lIMMORTAL Leggings", chestLegsEnch));
        items.add(createItem(Material.NETHERITE_BOOTS, "&5&lIMMORTAL Boots", bootsEnch));

        Map<String, Integer> swordEnch = new LinkedHashMap<>();
        swordEnch.put("sharpness", 6);
        swordEnch.put("fire_aspect", 2);
        swordEnch.put("vampire", 3);
        swordEnch.put("rage", 3);
        swordEnch.put("ice_aspect", 3);
        swordEnch.put("unbreaking", 4);
        swordEnch.put("mending", 1);

        Map<String, Integer> pickEnch = new LinkedHashMap<>();
        pickEnch.put("efficiency", 6);
        pickEnch.put("fortune", 4);
        pickEnch.put("tunnel", 2);
        pickEnch.put("veinminer", 3);
        pickEnch.put("smelter", 1);
        pickEnch.put("unbreaking", 4);
        pickEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_SWORD, "&5&lIMMORTAL Sword", swordEnch));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&5&lIMMORTAL Pickaxe", pickEnch));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 48));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 8));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 3));
        return items;
    }

    private List<ItemStack> buildSupremeKit() {
        // Ultra Maxed: Protection VIII/IX + Elemental Protection VIII + Night Vision + Water Breathing + Speed 5 (NO JUMP)
        List<ItemStack> items = new ArrayList<>();

        Map<String, Integer> helmEnch = new LinkedHashMap<>();
        helmEnch.put("protection", 8);
        helmEnch.put("elemental_protection", 8);
        helmEnch.put("night_vision", 1);
        helmEnch.put("water_breathing", 1);
        helmEnch.put("aquatic", 1);
        helmEnch.put("respiration", 5);
        helmEnch.put("aqua_affinity", 1);
        helmEnch.put("unbreaking", 6);
        helmEnch.put("mending", 1);

        Map<String, Integer> chestLegsEnch = new LinkedHashMap<>();
        chestLegsEnch.put("protection", 9);
        chestLegsEnch.put("elemental_protection", 8);
        chestLegsEnch.put("fire_shield", 4);
        chestLegsEnch.put("ice_shield", 4);
        chestLegsEnch.put("hardened", 3);
        chestLegsEnch.put("unbreaking", 6);
        chestLegsEnch.put("mending", 1);

        Map<String, Integer> bootsEnch = new LinkedHashMap<>();
        bootsEnch.put("protection", 8);
        bootsEnch.put("elemental_protection", 8);
        bootsEnch.put("speed", 5);
        bootsEnch.put("sonic", 4);
        bootsEnch.put("feather_falling", 6);
        bootsEnch.put("depth_strider", 4);
        bootsEnch.put("unbreaking", 6);
        bootsEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_HELMET, gradient("SUPREME Helmet", "#D946EF", "#FAE8FF", true), helmEnch));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, gradient("SUPREME Chestplate", "#D946EF", "#FAE8FF", true), chestLegsEnch));
        items.add(createItem(Material.NETHERITE_LEGGINGS, gradient("SUPREME Leggings", "#D946EF", "#FAE8FF", true), chestLegsEnch));
        items.add(createItem(Material.NETHERITE_BOOTS, gradient("SUPREME Boots", "#D946EF", "#FAE8FF", true), bootsEnch));

        Map<String, Integer> swordEnch = new LinkedHashMap<>();
        swordEnch.put("sharpness", 8);
        swordEnch.put("fire_aspect", 3);
        swordEnch.put("vampire", 4);
        swordEnch.put("rage", 4);
        swordEnch.put("ice_aspect", 3);
        swordEnch.put("thunder", 3);
        swordEnch.put("unbreaking", 6);
        swordEnch.put("mending", 1);

        Map<String, Integer> pickEnch = new LinkedHashMap<>();
        pickEnch.put("efficiency", 8);
        pickEnch.put("fortune", 5);
        pickEnch.put("tunnel", 3);
        pickEnch.put("veinminer", 4);
        pickEnch.put("smelter", 1);
        pickEnch.put("haste", 3);
        pickEnch.put("unbreaking", 6);
        pickEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_SWORD, gradient("SUPREME Sword", "#D946EF", "#FAE8FF", true), swordEnch));
        items.add(createItem(Material.NETHERITE_AXE, gradient("SUPREME Axe", "#D946EF", "#FAE8FF", true), Map.of("sharpness", 8, "efficiency", 8, "unbreaking", 6, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, gradient("SUPREME Pickaxe", "#D946EF", "#FAE8FF", true), pickEnch));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 64));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 16));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 4));
        return items;
    }

    private List<ItemStack> buildFireKit() {
        // Top Tier Server Rank Kit: Protection IX + Elemental Protection VIII + Full ExcellentEnchants (Night Vision, Water Breathing, Speed 5 - NO JUMP)
        List<ItemStack> items = new ArrayList<>();

        Map<String, Integer> helmEnch = new LinkedHashMap<>();
        helmEnch.put("protection", 9);
        helmEnch.put("elemental_protection", 8);
        helmEnch.put("night_vision", 1);
        helmEnch.put("water_breathing", 1);
        helmEnch.put("aquatic", 1);
        helmEnch.put("respiration", 5);
        helmEnch.put("aqua_affinity", 1);
        helmEnch.put("unbreaking", 7);
        helmEnch.put("mending", 1);

        Map<String, Integer> chestLegsEnch = new LinkedHashMap<>();
        chestLegsEnch.put("protection", 9);
        chestLegsEnch.put("elemental_protection", 8);
        chestLegsEnch.put("fire_shield", 5);
        chestLegsEnch.put("ice_shield", 5);
        chestLegsEnch.put("hardened", 4);
        chestLegsEnch.put("unbreaking", 7);
        chestLegsEnch.put("mending", 1);

        Map<String, Integer> bootsEnch = new LinkedHashMap<>();
        bootsEnch.put("protection", 9);
        bootsEnch.put("elemental_protection", 8);
        bootsEnch.put("speed", 5);
        bootsEnch.put("sonic", 5);
        bootsEnch.put("feather_falling", 6);
        bootsEnch.put("depth_strider", 4);
        bootsEnch.put("unbreaking", 7);
        bootsEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_HELMET, gradient("FIRE God Helmet", "#FF2A00", "#FFD000", true), helmEnch));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, gradient("FIRE God Chestplate", "#FF2A00", "#FFD000", true), chestLegsEnch));
        items.add(createItem(Material.NETHERITE_LEGGINGS, gradient("FIRE God Leggings", "#FF2A00", "#FFD000", true), chestLegsEnch));
        items.add(createItem(Material.NETHERITE_BOOTS, gradient("FIRE God Boots", "#FF2A00", "#FFD000", true), bootsEnch));

        Map<String, Integer> swordEnch = new LinkedHashMap<>();
        swordEnch.put("sharpness", 9);
        swordEnch.put("fire_aspect", 3);
        swordEnch.put("vampire", 5);
        swordEnch.put("rage", 5);
        swordEnch.put("ice_aspect", 4);
        swordEnch.put("thunder", 4);
        swordEnch.put("unbreaking", 7);
        swordEnch.put("mending", 1);

        Map<String, Integer> pickEnch = new LinkedHashMap<>();
        pickEnch.put("efficiency", 9);
        pickEnch.put("fortune", 5);
        pickEnch.put("tunnel", 3);
        pickEnch.put("veinminer", 5);
        pickEnch.put("smelter", 1);
        pickEnch.put("haste", 4);
        pickEnch.put("unbreaking", 7);
        pickEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_SWORD, gradient("FIRE God Blade", "#FF2A00", "#FFD000", true), swordEnch));
        items.add(createItem(Material.NETHERITE_AXE, gradient("FIRE God Cleaver", "#FF2A00", "#FFD000", true), Map.of("sharpness", 9, "efficiency", 9, "unbreaking", 7, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, gradient("FIRE God Drill", "#FF2A00", "#FFD000", true), pickEnch));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 64));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 32));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 6));
        items.add(new ItemStack(Material.END_CRYSTAL, 32));
        items.add(new ItemStack(Material.OBSIDIAN, 64));
        return items;
    }

    private List<ItemStack> buildMediaKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.NETHERITE_HELMET, "&d&lMEDIA Helmet", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&d&lMEDIA Chestplate", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&d&lMEDIA Leggings", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_BOOTS, "&d&lMEDIA Boots", Map.of("protection", 4, "unbreaking", 3, "mending", 1, "feather_falling", 4)));
        items.add(createItem(Material.NETHERITE_SWORD, "&d&lMEDIA Sword", Map.of("sharpness", 5, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&d&lMEDIA Pickaxe", Map.of("efficiency", 5, "unbreaking", 3, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 32));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 2));
        return items;
    }

    private ItemStack createItem(Material material, String name, Map<String, Integer> enchants) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(name));
            for (Map.Entry<String, Integer> entry : enchants.entrySet()) {
                Enchantment ench = findEnchantment(entry.getKey());
                if (ench != null) {
                    meta.addEnchant(ench, entry.getValue(), true);
                }
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private Enchantment findEnchantment(String keyName) {
        Enchantment ench = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(keyName.toLowerCase()));
        if (ench != null) return ench;

        NamespacedKey eeKey = NamespacedKey.fromString("excellentenchants:" + keyName.toLowerCase());
        if (eeKey != null) {
            ench = Registry.ENCHANTMENT.get(eeKey);
            if (ench != null) return ench;
        }

        for (Enchantment registered : Registry.ENCHANTMENT) {
            if (registered.getKey().getKey().equalsIgnoreCase(keyName)) {
                return registered;
            }
        }
        return null;
    }

    // --- RANK MANAGEMENT, TAB LIST, NAMETAG & CHAT ---

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String path = "players." + player.getUniqueId() + ".rank";
        if (!dataConfig.contains(path)) {
            dataConfig.set(path, "member");
            saveDataFile();
        }
        applyPlayerRank(player);
    }

    private void applyPlayerRank(Player player) {
        String rankKey = dataConfig.getString("players." + player.getUniqueId() + ".rank", "member").toLowerCase();
        RankData rank = ranks.getOrDefault(rankKey, ranks.get("member"));

        if (attachments.containsKey(player.getUniqueId())) {
            attachments.get(player.getUniqueId()).remove();
        }

        PermissionAttachment attachment = player.addAttachment(this);
        for (String perm : rank.permissions) {
            if (perm.equals("*")) {
                player.setOp(true);
            } else {
                attachment.setPermission(perm, true);
            }
        }
        attachments.put(player.getUniqueId(), attachment);

        // Apply Prefix to Chat, Tab List, and Above-Head Nametag
        String fullDisplay = rank.prefix + " " + ChatColor.WHITE + player.getName();
        player.setDisplayName(fullDisplay);
        player.setPlayerListName(fullDisplay);

        updateScoreboardTeam(player, rank);
    }

    private void updateScoreboardTeam(Player player, RankData rank) {
        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        // Remove player from old rank teams
        for (Team t : board.getTeams()) {
            if (t.getName().startsWith("mx_") && t.hasEntry(player.getName())) {
                t.removeEntry(player.getName());
            }
        }

        String teamName = "mx_" + rank.sortOrder;
        Team team = board.getTeam(teamName);
        if (team == null) {
            team = board.registerNewTeam(teamName);
        }
        team.setPrefix(rank.prefix + " ");
        team.setColor(ChatColor.WHITE);
        team.addEntry(player.getName());
        player.setScoreboard(board);
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String rankKey = dataConfig.getString("players." + player.getUniqueId() + ".rank", "member").toLowerCase();
        RankData rank = ranks.getOrDefault(rankKey, ranks.get("member"));
        // Format: <OWNER> minx_gamer » message
        event.setFormat(rank.prefix + " " + ChatColor.WHITE + "%s " + ChatColor.DARK_GRAY + "» " + ChatColor.GRAY + "%s");
    }

    // --- ADVANCED SHULKER BOX GUI MENU (27 SLOTS) ---

    public void openKitsMenu(Player player) {
        Inventory gui = Bukkit.createInventory(null, 27, GUI_TITLE);

        ItemStack darkGlass = createGuiFiller(Material.BLACK_STAINED_GLASS_PANE, " ");
        ItemStack cyanGlass = createGuiFiller(Material.CYAN_STAINED_GLASS_PANE, " ");

        for (int i = 0; i < 27; i++) {
            gui.setItem(i, darkGlass);
        }
        // Stylish corner & top/bottom accents
        int[] accentSlots = {0, 1, 7, 8, 9, 17, 18, 19, 25, 26};
        for (int slot : accentSlots) {
            gui.setItem(slot, cyanGlass);
        }

        // Player Rank Info Star at Slot 4 (Top Center)
        String rankKey = dataConfig.getString("players." + player.getUniqueId() + ".rank", "member").toLowerCase();
        RankData currentRank = ranks.getOrDefault(rankKey, ranks.get("member"));
        ItemStack infoItem = new ItemStack(Material.NETHER_STAR);
        ItemMeta infoMeta = infoItem.getItemMeta();
        if (infoMeta != null) {
            infoMeta.setDisplayName(gradient("Minex SMP Profile", "#38BDF8", "#FFFFFF", true));
            infoMeta.setLore(Arrays.asList(
                    color("&8&m-------------------------"),
                    color("&7Player: &f" + player.getName()),
                    color("&7Active Rank: ") + currentRank.prefix,
                    color("&7Kit Cooldown: &e7 Days"),
                    color("&8&m-------------------------")
            ));
            infoItem.setItemMeta(infoMeta);
        }
        gui.setItem(4, infoItem);

        // Place 9 Shulker Boxes
        for (KitData kit : kits.values()) {
            ItemStack shulker = new ItemStack(kit.icon);
            ItemMeta meta = shulker.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(kit.displayName);
                List<String> lore = new ArrayList<>();
                lore.add(color("&8&m-------------------------"));

                boolean hasPerm = player.hasPermission("minex.kit." + kit.id) || player.isOp();
                long remaining = getRemainingCooldown(player.getUniqueId(), kit.id);

                if (!hasPerm) {
                    lore.add(color("&c✖ Status: &4Locked (Requires " + kit.id.toUpperCase() + ")"));
                } else if (remaining > 0) {
                    lore.add(color("&e⏳ Cooldown: &f" + formatDuration(remaining)));
                } else {
                    lore.add(color("&a✔ Status: &2Ready to Claim!"));
                }

                lore.add("");
                lore.add(color("&e▸ Left-Click &7to Claim Kit"));
                lore.add(color("&b▸ Right-Click &7to Preview Items"));
                lore.add(color("&8&m-------------------------"));

                meta.setLore(lore);
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                shulker.setItemMeta(meta);
            }
            gui.setItem(kit.slot, shulker);
        }

        player.openInventory(gui);
    }

    private ItemStack createGuiFiller(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void openPreviewMenu(Player player, KitData kit) {
        Inventory preview = Bukkit.createInventory(null, 27, PREVIEW_PREFIX + ChatColor.stripColor(kit.displayName));
        for (ItemStack item : kit.items) {
            preview.addItem(item.clone());
        }

        ItemStack backBtn = new ItemStack(Material.BARRIER);
        ItemMeta backMeta = backBtn.getItemMeta();
        if (backMeta != null) {
            backMeta.setDisplayName(color("&c&l« Back to Kits Menu"));
            backBtn.setItemMeta(backMeta);
        }
        preview.setItem(26, backBtn);

        player.openInventory(preview);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();

        if (title.equals(GUI_TITLE)) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= 27) return;

            for (KitData kit : kits.values()) {
                if (kit.slot == slot) {
                    if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                        openPreviewMenu(player, kit);
                        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.2f);
                    } else {
                        claimKit(player, kit);
                    }
                    return;
                }
            }
        } else if (title.startsWith(PREVIEW_PREFIX)) {
            event.setCancelled(true);
            if (event.getRawSlot() == 26) {
                openKitsMenu(player);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
            }
        }
    }

    private void claimKit(Player player, KitData kit) {
        if (!player.hasPermission("minex.kit." + kit.id) && !player.isOp()) {
            player.sendMessage(color("&c&lMinex SMP &8» &cAapke paas &e" + kit.id.toUpperCase() + " &crank nahi hai!"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        long remaining = getRemainingCooldown(player.getUniqueId(), kit.id);
        if (remaining > 0 && !player.isOp()) {
            player.sendMessage(color("&c&lMinex SMP &8» &eYeh kit 7 din mein ek baar milti hai! Bacha hua samay: &c" + formatDuration(remaining)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        for (ItemStack item : kit.items) {
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }

        dataConfig.set("cooldowns." + player.getUniqueId() + "." + kit.id, System.currentTimeMillis());
        saveDataFile();

        player.closeInventory();
        player.sendMessage(color("&a&lMinex SMP &8» &aAapne safaltapoorvak ") + kit.displayName + color(" &aclaim kar li hai! Agli kit 7 din baad milegi."));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
    }

    private long getRemainingCooldown(UUID uuid, String kitId) {
        long lastClaimed = dataConfig.getLong("cooldowns." + uuid + "." + kitId, 0L);
        if (lastClaimed == 0L) return 0L;
        long elapsed = System.currentTimeMillis() - lastClaimed;
        return Math.max(0L, COOLDOWN_MILLIS - elapsed);
    }

    private String formatDuration(long millis) {
        long days = TimeUnit.MILLISECONDS.toDays(millis);
        long hours = TimeUnit.MILLISECONDS.toHours(millis) % 24;
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60;
        return days + "d " + hours + "h " + minutes + "m";
    }

    // --- COMMANDS ---

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        if (cmd.equals("kit")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Only players can open the kits menu.");
                return true;
            }
            openKitsMenu(player);
            return true;
        }

        if (cmd.equals("ranks")) {
            List<String> badges = new ArrayList<>();
            for (RankData r : ranks.values()) {
                badges.add(r.prefix);
            }
            sender.sendMessage(color("&6&lMinex SMP Ranks &8» ") + String.join(" ", badges));
            return true;
        }

        if (cmd.equals("setrank")) {
            if (!sender.hasPermission("minex.admin.setrank") && !sender.isOp()) {
                sender.sendMessage(color("&cYou don't have permission to use this command."));
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(color("&cUsage: /setrank <player> <rank>"));
                return true;
            }

            Player target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(color("&cPlayer online nahi hai!"));
                return true;
            }

            String rankInput = args[1].toLowerCase();
            if (!ranks.containsKey(rankInput)) {
                sender.sendMessage(color("&cInvalid rank! Available: &e" + String.join(", ", ranks.keySet())));
                return true;
            }

            dataConfig.set("players." + target.getUniqueId() + ".rank", rankInput);
            saveDataFile();
            applyPlayerRank(target);

            RankData rank = ranks.get(rankInput);
            sender.sendMessage(color("&a&lMinex SMP &8» &f" + target.getName() + " &ako ") + rank.prefix + color(" &arank de di gayi hai!"));
            target.sendMessage(color("&a&lMinex SMP &8» &aAapki nayi rank ab ") + rank.prefix + color(" &ahai!"));
            return true;
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("setrank")) {
            if (args.length == 1) {
                return null;
            } else if (args.length == 2) {
                List<String> list = new ArrayList<>();
                for (String r : ranks.keySet()) {
                    if (r.startsWith(args[1].toLowerCase())) {
                        list.add(r);
                    }
                }
                return list;
            }
        }
        return Collections.emptyList();
    }

    // --- HEX GRADIENT & COLOR HELPERS ---

    private static String formatBadge(String text, String startHex, String endHex) {
        ChatColor bracketColor = ChatColor.of(startHex);
        return bracketColor + "" + ChatColor.BOLD + "<" + gradient(text, startHex, endHex, true) + bracketColor + "" + ChatColor.BOLD + ">";
    }

    private static String gradient(String text, String startHex, String endHex, boolean bold) {
        Color c1 = Color.decode(startHex);
        Color c2 = Color.decode(endHex);
        int length = text.length();
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < length; i++) {
            float ratio = (length == 1) ? 0f : (float) i / (length - 1);
            int r = (int) (c1.getRed() + ratio * (c2.getRed() - c1.getRed()));
            int g = (int) (c1.getGreen() + ratio * (c2.getGreen() - c1.getGreen()));
            int b = (int) (c1.getBlue() + ratio * (c2.getBlue() - c1.getBlue()));

            ChatColor stepColor = ChatColor.of(new Color(r, g, b));
            sb.append(stepColor);
            if (bold) {
                sb.append(ChatColor.BOLD);
            }
            sb.append(text.charAt(i));
        }
        return sb.toString();
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    // --- HELPER DATA CLASSES ---

    private static class RankData {
        final String name;
        final String prefix;
        final String sortOrder;
        final List<String> permissions;

        RankData(String name, String prefix, String sortOrder, List<String> permissions) {
            this.name = name;
            this.prefix = prefix;
            this.sortOrder = sortOrder;
            this.permissions = permissions;
        }
    }

    private static class KitData {
        final String id;
        final String displayName;
        final Material icon;
        final int slot;
        final List<ItemStack> items;

        KitData(String id, String displayName, Material icon, int slot, List<ItemStack> items) {
            this.id = id;
            this.displayName = displayName;
            this.icon = icon;
            this.slot = slot;
            this.items = items;
        }
    }
}

    public String getPlayerRankBadge(UUID uuid) {
        String rankKey = dataConfig.getString("players." + uuid + ".rank", "member").toLowerCase();
        RankData rank = ranks.getOrDefault(rankKey, ranks.get("member"));
        return rank.prefix;
    }

    public String getPlayerRankName(UUID uuid) {
        String rankKey = dataConfig.getString("players." + uuid + ".rank", "member").toLowerCase();
        RankData rank = ranks.getOrDefault(rankKey, ranks.get("member"));
        return rank.name;
    }

    private static class MinexPlaceholderExpansion extends PlaceholderExpansion {
        private final MinexRanksKits plugin;

        public MinexPlaceholderExpansion(MinexRanksKits plugin) {
            this.plugin = plugin;
        }

        @Override
        public String getIdentifier() {
            return "minex";
        }

        @Override
        public String getAuthor() {
            return "MinexGamer";
        }

        @Override
        public String getVersion() {
            return "1.0.0";
        }

        @Override
        public boolean persist() {
            return true;
        }

        @Override
        public String onPlaceholderRequest(Player player, String params) {
            if (player == null) return "";
            if (params.equalsIgnoreCase("rank") || params.equalsIgnoreCase("prefix")) {
                return plugin.getPlayerRankBadge(player.getUniqueId());
            }
            if (params.equalsIgnoreCase("rank_name")) {
                return plugin.getPlayerRankName(player.getUniqueId());
            }
            return null;
        }
    }
