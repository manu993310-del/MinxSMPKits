package com.minexgamer.rankskits;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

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

    private static final String GUI_TITLE = ChatColor.DARK_GRAY + "" + ChatColor.BOLD + "Minex SMP Kits";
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

        // Reload support for online players
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyPlayerRank(player);
        }

        getLogger().info("MinexRanksKits enabled! All Fire/Minex SMP ranks and 7-day Shulker kits loaded.");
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
        // Kit Ranks (Member to Media)
        ranks.put("member", new RankData("Member", "&7[Member]", 1, Arrays.asList("minex.kit.member")));
        ranks.put("vip", new RankData("VIP", "&a&l[VIP]", 2, Arrays.asList("minex.kit.member", "minex.kit.vip")));
        ranks.put("mvp", new RankData("MVP", "&b&l[MVP]", 3, Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp")));
        ranks.put("pro", new RankData("PRO", "&3&l[PRO]", 4, Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro")));
        ranks.put("legend", new RankData("LEGEND", "&6&l[LEGEND]", 5, Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend")));
        ranks.put("immortal", new RankData("IMMORTAL", "&5&l[IMMORTAL]", 6, Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend", "minex.kit.immortal")));
        ranks.put("supreme", new RankData("SUPREME", "&d&l[SUPREME]", 7, Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend", "minex.kit.immortal", "minex.kit.supreme")));
        ranks.put("fire", new RankData("FIRE", "&c&l[FIRE]", 8, Arrays.asList("minex.kit.member", "minex.kit.vip", "minex.kit.mvp", "minex.kit.pro", "minex.kit.legend", "minex.kit.immortal", "minex.kit.supreme", "minex.kit.fire")));
        ranks.put("media", new RankData("MEDIA", "&d&l[MEDIA]", 9, Arrays.asList("minex.kit.member", "minex.kit.media")));

        // Staff & Special Ranks (No Kits - Server Management)
        ranks.put("famous", new RankData("FAMOUS", "&e&l[FAMOUS]", 10, Arrays.asList("minex.staff.famous")));
        ranks.put("trainee", new RankData("TRAINEE", "&2&l[TRAINEE]", 11, Arrays.asList("minex.staff.trainee")));
        ranks.put("helper", new RankData("HELPER", "&a&l[HELPER]", 12, Arrays.asList("minex.staff.helper")));
        ranks.put("mod", new RankData("MOD", "&9&l[MOD]", 13, Arrays.asList("minex.staff.mod", "minecraft.command.kick")));
        ranks.put("admin", new RankData("ADMIN", "&c&l[ADMIN]", 14, Arrays.asList("minex.staff.admin", "minex.admin.setrank")));
        ranks.put("sr_admin", new RankData("SR_ADMIN", "&4&l[SR.ADMIN]", 15, Arrays.asList("minex.staff.sradmin", "minex.admin.setrank")));
        ranks.put("developer", new RankData("DEVELOPER", "&b&l[DEV]", 16, Arrays.asList("minex.staff.dev", "minex.admin.setrank")));
        ranks.put("owner", new RankData("OWNER", "&4&l[OWNER]", 17, Arrays.asList("*")));
    }

    private void setupDefaultKits() {
        // 27-Slot GUI Layout: Slots 10 to 16 (Row 2) + Slots 21, 23 (Row 3) = 9 Shulker Boxes
        // 1. MEMBER (Starter) - Slot 10
        kits.put("member", new KitData("member", "&7&lMember Kit", Material.LIGHT_GRAY_SHULKER_BOX, 10, buildMemberKit()));
        // 2. VIP (Good Iron) - Slot 11
        kits.put("vip", new KitData("vip", "&a&lVIP Kit", Material.LIME_SHULKER_BOX, 11, buildVipKit()));
        // 3. MVP (Good Diamond) - Slot 12
        kits.put("mvp", new KitData("mvp", "&b&lMVP Kit", Material.LIGHT_BLUE_SHULKER_BOX, 12, buildMvpKit()));
        // 4. PRO (Good Netherite) - Slot 13
        kits.put("pro", new KitData("pro", "&3&lPRO Kit", Material.CYAN_SHULKER_BOX, 13, buildProKit()));
        // 5. LEGEND (Vanilla Maxed Out Netherite - No ExcellentEnchants) - Slot 14
        kits.put("legend", new KitData("legend", "&6&lLEGEND Kit", Material.ORANGE_SHULKER_BOX, 14, buildLegendKit()));
        // 6. IMMORTAL (Maxed + ExcellentEnchants Level 4) - Slot 15
        kits.put("immortal", new KitData("immortal", "&5&lIMMORTAL Kit", Material.PURPLE_SHULKER_BOX, 15, buildImmortalKit()));
        // 7. SUPREME (Ultra Maxed + Protection VIII/IX + Elemental Protection VIII) - Slot 16
        kits.put("supreme", new KitData("supreme", "&d&lSUPREME Kit", Material.MAGENTA_SHULKER_BOX, 16, buildSupremeKit()));
        // 8. FIRE (Top Server Rank Ultra Kit) - Slot 21
        kits.put("fire", new KitData("fire", "&c&lFIRE Kit", Material.RED_SHULKER_BOX, 21, buildFireKit()));
        // 9. MEDIA (Clean Vanilla Maxed Netherite - Balanced for Creators) - Slot 23
        kits.put("media", new KitData("media", "&e&lMEDIA Kit", Material.YELLOW_SHULKER_BOX, 23, buildMediaKit()));
    }

    // --- KIT BUILDERS ---

    private List<ItemStack> buildMemberKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.IRON_HELMET, "&7Member Helmet", Map.of("protection", 1)));
        items.add(createItem(Material.IRON_CHESTPLATE, "&7Member Chestplate", Map.of("protection", 1)));
        items.add(createItem(Material.IRON_LEGGINGS, "&7Member Leggings", Map.of("protection", 1)));
        items.add(createItem(Material.IRON_BOOTS, "&7Member Boots", Map.of("protection", 1)));
        items.add(createItem(Material.IRON_SWORD, "&7Member Sword", Map.of("sharpness", 1)));
        items.add(createItem(Material.IRON_PICKAXE, "&7Member Pickaxe", Map.of("efficiency", 2)));
        items.add(new ItemStack(Material.COOKED_BEEF, 32));
        return items;
    }

    private List<ItemStack> buildVipKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.IRON_HELMET, "&aVIP Helmet", Map.of("protection", 3, "unbreaking", 2)));
        items.add(createItem(Material.IRON_CHESTPLATE, "&aVIP Chestplate", Map.of("protection", 3, "unbreaking", 2)));
        items.add(createItem(Material.IRON_LEGGINGS, "&aVIP Leggings", Map.of("protection", 3, "unbreaking", 2)));
        items.add(createItem(Material.IRON_BOOTS, "&aVIP Boots", Map.of("protection", 3, "unbreaking", 2)));
        items.add(createItem(Material.IRON_SWORD, "&aVIP Sword", Map.of("sharpness", 3, "unbreaking", 2)));
        items.add(createItem(Material.IRON_PICKAXE, "&aVIP Pickaxe", Map.of("efficiency", 3, "unbreaking", 2)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 8));
        items.add(new ItemStack(Material.COOKED_BEEF, 64));
        return items;
    }

    private List<ItemStack> buildMvpKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.DIAMOND_HELMET, "&bMVP Helmet", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.DIAMOND_CHESTPLATE, "&bMVP Chestplate", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.DIAMOND_LEGGINGS, "&bMVP Leggings", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.DIAMOND_BOOTS, "&bMVP Boots", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.DIAMOND_SWORD, "&bMVP Sword", Map.of("sharpness", 4, "unbreaking", 3)));
        items.add(createItem(Material.DIAMOND_PICKAXE, "&bMVP Pickaxe", Map.of("efficiency", 4, "unbreaking", 3)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 16));
        items.add(new ItemStack(Material.ENDER_PEARL, 16));
        return items;
    }

    private List<ItemStack> buildProKit() {
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.NETHERITE_HELMET, "&3PRO Helmet", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&3PRO Chestplate", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&3PRO Leggings", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.NETHERITE_BOOTS, "&3PRO Boots", Map.of("protection", 3, "unbreaking", 3)));
        items.add(createItem(Material.NETHERITE_SWORD, "&3PRO Sword", Map.of("sharpness", 4, "fire_aspect", 1, "unbreaking", 3)));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&3PRO Pickaxe", Map.of("efficiency", 4, "unbreaking", 3)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 24));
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
        // Vanilla Max + ExcellentEnchants Level 4 (e.g., elemental_protection 4)
        List<ItemStack> items = new ArrayList<>();
        Map<String, Integer> armorEnch = new LinkedHashMap<>();
        armorEnch.put("protection", 4);
        armorEnch.put("elemental_protection", 4);
        armorEnch.put("unbreaking", 3);
        armorEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_HELMET, "&5&lIMMORTAL Helmet", armorEnch));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&5&lIMMORTAL Chestplate", armorEnch));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&5&lIMMORTAL Leggings", armorEnch));
        items.add(createItem(Material.NETHERITE_BOOTS, "&5&lIMMORTAL Boots", armorEnch));

        Map<String, Integer> swordEnch = new LinkedHashMap<>();
        swordEnch.put("sharpness", 5);
        swordEnch.put("fire_aspect", 2);
        swordEnch.put("vampire", 3);
        swordEnch.put("rage", 3);
        swordEnch.put("unbreaking", 3);
        swordEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_SWORD, "&5&lIMMORTAL Sword", swordEnch));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&5&lIMMORTAL Pickaxe", Map.of("efficiency", 5, "fortune", 3, "tunnel", 2, "unbreaking", 3, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 48));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 8));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 3));
        return items;
    }

    private List<ItemStack> buildSupremeKit() {
        // Overpowered Maxed: Protection VIII/IX + Elemental Protection VIII + High Enchants
        List<ItemStack> items = new ArrayList<>();
        Map<String, Integer> helmBootsEnch = new LinkedHashMap<>();
        helmBootsEnch.put("protection", 8);
        helmBootsEnch.put("elemental_protection", 8);
        helmBootsEnch.put("unbreaking", 5);
        helmBootsEnch.put("mending", 1);

        Map<String, Integer> chestLegsEnch = new LinkedHashMap<>();
        chestLegsEnch.put("protection", 9);
        chestLegsEnch.put("elemental_protection", 8);
        chestLegsEnch.put("unbreaking", 5);
        chestLegsEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_HELMET, "&d&lSUPREME Helmet", helmBootsEnch));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&d&lSUPREME Chestplate", chestLegsEnch));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&d&lSUPREME Leggings", chestLegsEnch));
        items.add(createItem(Material.NETHERITE_BOOTS, "&d&lSUPREME Boots", helmBootsEnch));

        Map<String, Integer> swordEnch = new LinkedHashMap<>();
        swordEnch.put("sharpness", 8);
        swordEnch.put("fire_aspect", 3);
        swordEnch.put("vampire", 4);
        swordEnch.put("rage", 4);
        swordEnch.put("unbreaking", 5);
        swordEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_SWORD, "&d&lSUPREME Sword", swordEnch));
        items.add(createItem(Material.NETHERITE_AXE, "&d&lSUPREME Axe", Map.of("sharpness", 8, "efficiency", 7, "unbreaking", 5, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&d&lSUPREME Pickaxe", Map.of("efficiency", 7, "fortune", 5, "unbreaking", 5, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 64));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 16));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 4));
        return items;
    }

    private List<ItemStack> buildFireKit() {
        // Top Tier Server Rank Kit (Protection IX + Elemental Protection VIII + Full PvP Supply)
        List<ItemStack> items = new ArrayList<>();
        Map<String, Integer> fireArmorEnch = new LinkedHashMap<>();
        fireArmorEnch.put("protection", 9);
        fireArmorEnch.put("elemental_protection", 8);
        fireArmorEnch.put("unbreaking", 6);
        fireArmorEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_HELMET, "&c&lFIRE God Helmet", fireArmorEnch));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&c&lFIRE God Chestplate", fireArmorEnch));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&c&lFIRE God Leggings", fireArmorEnch));
        items.add(createItem(Material.NETHERITE_BOOTS, "&c&lFIRE God Boots", fireArmorEnch));

        Map<String, Integer> fireSwordEnch = new LinkedHashMap<>();
        fireSwordEnch.put("sharpness", 9);
        fireSwordEnch.put("fire_aspect", 3);
        fireSwordEnch.put("vampire", 5);
        fireSwordEnch.put("rage", 5);
        fireSwordEnch.put("unbreaking", 6);
        fireSwordEnch.put("mending", 1);

        items.add(createItem(Material.NETHERITE_SWORD, "&c&lFIRE God Blade", fireSwordEnch));
        items.add(createItem(Material.NETHERITE_AXE, "&c&lFIRE God Cleaver", Map.of("sharpness", 9, "efficiency", 8, "unbreaking", 6, "mending", 1)));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 64));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 32));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 6));
        items.add(new ItemStack(Material.END_CRYSTAL, 32));
        items.add(new ItemStack(Material.OBSIDIAN, 64));
        return items;
    }

    private List<ItemStack> buildMediaKit() {
        // Balanced Vanilla Maxed Netherite Set (No OP/Custom Enchants)
        List<ItemStack> items = new ArrayList<>();
        items.add(createItem(Material.NETHERITE_HELMET, "&e&lMEDIA Helmet", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_CHESTPLATE, "&e&lMEDIA Chestplate", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_LEGGINGS, "&e&lMEDIA Leggings", Map.of("protection", 4, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_BOOTS, "&e&lMEDIA Boots", Map.of("protection", 4, "unbreaking", 3, "mending", 1, "feather_falling", 4)));
        items.add(createItem(Material.NETHERITE_SWORD, "&e&lMEDIA Sword", Map.of("sharpness", 5, "unbreaking", 3, "mending", 1)));
        items.add(createItem(Material.NETHERITE_PICKAXE, "&e&lMEDIA Pickaxe", Map.of("efficiency", 5, "unbreaking", 3, "mending", 1)));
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
        // Checks both minecraft: and excellentenchants: namespaces safely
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

    // --- RANK MANAGEMENT & EVENTS ---

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String path = "players." + player.getUniqueId() + ".rank";
        if (!dataConfig.contains(path)) {
            dataConfig.set(path, "member"); // Auto-assign Member rank to every player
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

        String formattedName = color(rank.prefix + " &f" + player.getName());
        player.setDisplayName(formattedName);
        player.setPlayerListName(formattedName);
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String rankKey = dataConfig.getString("players." + player.getUniqueId() + ".rank", "member").toLowerCase();
        RankData rank = ranks.getOrDefault(rankKey, ranks.get("member"));
        event.setFormat(color(rank.prefix + " &f%s &8» &7%s"));
    }

    // --- SHULKER BOX GUI MENU (27 SLOTS) ---

    public void openKitsMenu(Player player) {
        Inventory gui = Bukkit.createInventory(null, 27, GUI_TITLE);

        // Fill background with dark glass panes
        ItemStack glass = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta glassMeta = glass.getItemMeta();
        if (glassMeta != null) {
            glassMeta.setDisplayName(" ");
            glass.setItemMeta(glassMeta);
        }
        for (int i = 0; i < 27; i++) {
            gui.setItem(i, glass);
        }

        // Place 9 Shulker Boxes
        for (KitData kit : kits.values()) {
            ItemStack shulker = new ItemStack(kit.icon);
            ItemMeta meta = shulker.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(color(kit.displayName));
                List<String> lore = new ArrayList<>();
                lore.add(color("&8&m-----------------------"));

                boolean hasPerm = player.hasPermission("minex.kit." + kit.id) || player.isOp();
                long remaining = getRemainingCooldown(player.getUniqueId(), kit.id);

                if (!hasPerm) {
                    lore.add(color("&c✖ Status: &4Locked (Requires " + kit.id.toUpperCase() + " Rank)"));
                } else if (remaining > 0) {
                    lore.add(color("&e⏳ Cooldown: &f" + formatDuration(remaining)));
                } else {
                    lore.add(color("&a✔ Status: &2Ready to Claim!"));
                }

                lore.add("");
                lore.add(color("&e▸ Left-Click &7to Claim Kit"));
                lore.add(color("&b▸ Right-Click &7to Preview Items"));
                lore.add(color("&8&m-----------------------"));

                meta.setLore(lore);
                shulker.setItemMeta(meta);
            }
            gui.setItem(kit.slot, shulker);
        }

        player.openInventory(gui);
    }

    private void openPreviewMenu(Player player, KitData kit) {
        Inventory preview = Bukkit.createInventory(null, 27, PREVIEW_PREFIX + ChatColor.stripColor(color(kit.displayName)));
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

        // Give items (drop on ground if inventory is full)
        for (ItemStack item : kit.items) {
            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }

        dataConfig.set("cooldowns." + player.getUniqueId() + "." + kit.id, System.currentTimeMillis());
        saveDataFile();

        player.closeInventory();
        player.sendMessage(color("&a&lMinex SMP &8» &aAapne safaltapoorvak " + kit.displayName + " &aclaim kar li hai! Agli kit 7 din baad milegi."));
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
            sender.sendMessage(color("&6&lMinex SMP Ranks &8» &f" + String.join(", ", ranks.keySet()).toUpperCase()));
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
            sender.sendMessage(color("&a&lMinex SMP &8» &f" + target.getName() + " &ako " + rank.prefix + " &arank de di gayi hai!"));
            target.sendMessage(color("&a&lMinex SMP &8» &aAapki nayi rank ab " + rank.prefix + " &ahai!"));
            return true;
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("setrank")) {
            if (args.length == 1) {
                return null; // Default online player list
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

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    // --- HELPER DATA CLASSES ---

    private static class RankData {
        final String name;
        final String prefix;
        final int weight;
        final List<String> permissions;

        RankData(String name, String prefix, int weight, List<String> permissions) {
            this.name = name;
            this.prefix = prefix;
            this.weight = weight;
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
