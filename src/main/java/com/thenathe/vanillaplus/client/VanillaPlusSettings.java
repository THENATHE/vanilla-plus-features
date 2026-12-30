package com.thenathe.vanillaplus.client;

import com.thenathe.vanillaplus.client.bars.LayerColours;
import com.thenathe.vanillaplus.client.settings.Accent;
import com.thenathe.vanillaplus.client.settings.KitSettingsScreen;
import com.thenathe.vanillaplus.client.settings.LookPreferences;
import com.thenathe.vanillaplus.client.settings.Setting;
import com.thenathe.vanillaplus.client.settings.SettingsPage;
import com.thenathe.vanillaplus.client.settings.SettingsStyle;
import com.thenathe.vanillaplus.client.settings.TextListSetting;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.features.TemperTakeover;
import com.thenathe.vanillaplus.network.SettingsPayloads;
import com.thenathe.vanillaplus.protection.config.ModConfig;
import com.thenathe.vanillaplus.trees.FellingTrigger;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The one settings screen: the server's gameplay settings, which operators and the singleplayer host can change,
 * and this client's own choices. It opens from Mod Menu or a key binding.
 */
public final class VanillaPlusSettings {
    private VanillaPlusSettings() {
    }

    /** Where the server settings shown on the screen come from, and where they go when it closes. */
    private enum ServerSource {
        /** Connected to a server with the mod (singleplayer included) and allowed to change its settings. */
        CONNECTED_EDITABLE,
        /** Connected, but only operators may change the settings. */
        CONNECTED_READ_ONLY,
        /** Connected to a server without the mod. */
        CONNECTED_WITHOUT_MOD,
        /** Not in a world: the file the next singleplayer world will use. */
        LOCAL_FILE
    }

    public static Screen create(Screen parent) {
        ClientConfig client = ClientConfig.get();
        ServerSource source = serverSource();
        ServerConfig original = switch (source) {
            case CONNECTED_EDITABLE, CONNECTED_READ_ONLY -> ClientState.serverSettings();
            case LOCAL_FILE -> ServerConfig.get();
            case CONNECTED_WITHOUT_MOD -> null;
        };
        ServerConfig edited = original == null ? null : original.copy();
        boolean editable = source == ServerSource.CONNECTED_EDITABLE || source == ServerSource.LOCAL_FILE;

        Runnable save = () -> {
            ClientConfig.save();
            TreeFellingChoice.save();
            if (editable && edited != null && !edited.toJson().equals(original.toJson())) {
                if (source == ServerSource.LOCAL_FILE) {
                    ServerConfig.replace(edited.copy());
                } else if (ClientPlayNetworking.canSend(SettingsPayloads.Update.TYPE)) {
                    ClientPlayNetworking.send(new SettingsPayloads.Update(edited.toJson()));
                }
            }
        };
        return new KitSettingsScreen(Component.translatable("vanilla_plus_features.title"), parent,
                pages(source, editable ? edited : null, client), new ConfigLook(client), save);
    }

    private static ServerSource serverSource() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() == null) {
            return ServerSource.LOCAL_FILE;
        }
        if (ClientState.serverSettings() == null) {
            return ServerSource.CONNECTED_WITHOUT_MOD;
        }
        return ClientState.mayEditServerSettings() ? ServerSource.CONNECTED_EDITABLE : ServerSource.CONNECTED_READ_ONLY;
    }

    private static List<SettingsPage> pages(ServerSource source, ServerConfig server, ClientConfig client) {
        ServerConfig defaults = new ServerConfig();
        SettingsPage containers = new SettingsPage(Component.translatable("vanilla_plus_features.page.containers"));
        SettingsPage repairs = new SettingsPage(Component.translatable("vanilla_plus_features.page.repairs"));
        SettingsPage building = new SettingsPage(Component.translatable("vanilla_plus_features.page.building"));
        SettingsPage creatures = new SettingsPage(Component.translatable("vanilla_plus_features.page.creatures"));
        SettingsPage graves = new SettingsPage(Component.translatable("vanilla_plus_features.page.graves"));
        SettingsPage villagers = new SettingsPage(Component.translatable("vanilla_plus_features.page.villagers"));
        SettingsPage spawning = new SettingsPage(Component.translatable("vanilla_plus_features.page.spawning"));
        SettingsPage harderMobs = new SettingsPage(Component.translatable("vanilla_plus_features.page.harder_mobs"));
        SettingsPage chalk = new SettingsPage(Component.translatable("vanilla_plus_features.page.chalk"));
        SettingsPage protection = new SettingsPage(Component.translatable("vanilla_plus_features.page.protection"));
        SettingsPage catchUp = new SettingsPage(Component.translatable("vanilla_plus_features.page.catch_up"));
        SettingsPage ruleBook = new SettingsPage(Component.translatable("vanilla_plus_features.page.rule_book"));

        if (server == null) {
            String reason = source == ServerSource.CONNECTED_WITHOUT_MOD ? "server_without_mod" : "server_read_only";
            for (SettingsPage page : List.of(containers, repairs, building, creatures, graves, villagers, spawning, harderMobs, chalk, protection, catchUp, ruleBook)) {
                page.caption("server").note(reason);
            }
        } else {
            containerRows(containers, server, defaults);
            Set<TemperTakeover.Feature> leftToTemper = source == ServerSource.LOCAL_FILE ? TemperTakeover.leftToTemper() : ClientState.leftToTemper();
            repairRows(repairs, server, defaults, leftToTemper);
            buildingRows(building, server, defaults);
            creatureRows(creatures, server, defaults, leftToTemper);
            petCareRows(creatures, server, defaults);
            graveRows(graves, server, defaults);
            chalkRows(chalk, server, defaults);
            protectionRows(protection, server);
            hopperRows(containers, server, defaults);
            stonecutterRows(building, server, defaults);
            treeRows(building, server, defaults);
            villagerRows(villagers, server, defaults);
            spawningRows(spawning, server, defaults);
            harderMobRows(harderMobs, server, defaults);
            catchUpRows(catchUp, server, defaults);
            RuleBookPage.addRows(ruleBook, server, defaults);
        }

        SettingsPage thisClient = new SettingsPage(Component.translatable("vanilla_plus_features.page.client"))
                .caption("opening_here")
                .add(toggle("return_to_inventory", true, () -> client.returnToInventory, value -> client.returnToInventory = value))
                .add(toggle("creative_opening", true, () -> client.creativeOpening, value -> client.creativeOpening = value))
                .add(toggle("tooltip_hint", true, () -> client.tooltipHint, value -> client.tooltipHint = value))
                .add(toggle("close_button", true, () -> client.closeButton, value -> client.closeButton = value))
                .add(toggle("open_item_overlay", true, () -> client.openItemOverlay, value -> client.openItemOverlay = value))
                .add(toggle("keep_pointer", true, () -> client.keepPointer, value -> client.keepPointer = value))
                .caption("screens_here")
                .add(toggle("roomy_advancements", true, () -> client.roomyAdvancements, value -> client.roomyAdvancements = value))
                .add(toggle("advancement_parts", true, () -> client.advancementParts, value -> client.advancementParts = value))
                .add(toggle("roomy_stonecutter", true, () -> client.roomyStonecutter, value -> client.roomyStonecutter = value))
                .add(toggle("remember_stonecutter_recipe", true, () -> client.rememberStonecutterRecipe,
                        value -> client.rememberStonecutterRecipe = value))
                .add(toggle("stonecutter_refill", true, () -> client.stonecutterRefill, value -> client.stonecutterRefill = value))
                .caption("bars_here")
                .add(toggle("compact_bars", true, () -> client.compactBars, value -> client.compactBars = value))
                .add(toggle("compact_health", true, () -> client.compactHealth, value -> client.compactHealth = value))
                .add(toggle("compact_armour", true, () -> client.compactArmour, value -> client.compactArmour = value))
                .add(toggle("toughness_bar", true, () -> client.toughnessBar, value -> client.toughnessBar = value))
                .add(toggle("layer_counters", true, () -> client.layerCounters, value -> client.layerCounters = value))
                .add(Setting.colour("layer_colour", LayerColours.DEFAULT, LayerColours.swatches(),
                        () -> client.layerColour, value -> client.layerColour = value))
                .add(toggle("riding_keeps_bars", true, () -> client.ridingKeepsBars, value -> client.ridingKeepsBars = value));
        Setting fellingTrigger = TreeFellingChoice.row();
        if (fellingTrigger != null) {
            thisClient.caption("trees_here").add(fellingTrigger);
        }

        SettingsPage help = new SettingsPage(Component.translatable("vanilla_plus_features.page.help"))
                .caption("who_can_change")
                .note("permissions")
                .caption("when_changes_apply")
                .note("live_changes")
                .note("restart_changes")
                .caption("keys")
                .note("keys")
                .caption("vanilla_players")
                .note("vanilla_players");

        return List.of(containers, repairs, building, creatures, graves, villagers, spawning, harderMobs, chalk, protection, catchUp, ruleBook,
                thisClient, help);
    }

    private static void containerRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("open_from_inventory")
                .add(toggle("open_shulker_boxes", defaults.openShulkerBoxes, () -> server.openShulkerBoxes, value -> server.openShulkerBoxes = value))
                .add(toggle("open_ender_chests", defaults.openEnderChests, () -> server.openEnderChests, value -> server.openEnderChests = value))
                .add(toggle("open_stations", defaults.openStations, () -> server.openStations, value -> server.openStations = value))
                .add(toggle("nested_opening", defaults.nestedOpening, () -> server.nestedOpening, value -> server.nestedOpening = value))
                .add(toggle("open_hint_lore", defaults.openHintLore, () -> server.openHintLore, value -> server.openHintLore = value))
                .add(toggle("open_now_lore", defaults.openNowLore, () -> server.openNowLore, value -> server.openNowLore = value))
                .add(toggle("opening_sounds", defaults.openingSounds, () -> server.openingSounds, value -> server.openingSounds = value))
                .add(toggle("opening_counts", defaults.openingCounts, () -> server.openingCounts, value -> server.openingCounts = value))
                .caption("storage")
                .add(toggle("drops_into_shulker", defaults.dropsIntoShulker, () -> server.dropsIntoShulker, value -> server.dropsIntoShulker = value))
                .add(toggle("ender_chest_self_drop", defaults.enderChestSelfDrop, () -> server.enderChestSelfDrop, value -> server.enderChestSelfDrop = value))
                .add(toggle("turtle_shell_box", defaults.turtleShellBox, () -> server.turtleShellBox, value -> server.turtleShellBox = value));
    }

    private static void repairRows(SettingsPage page, ServerConfig server, ServerConfig defaults, Set<TemperTakeover.Feature> leftToTemper) {
        page.caption("anvil");
        if (leftToTemper.contains(TemperTakeover.Feature.CLEAR_COST)) {
            page.note("repairs_temper").note("penalty_reset_temper");
        } else {
            page.add(toggle("no_repair_penalty", defaults.noRepairPenalty, () -> server.noRepairPenalty, value -> server.noRepairPenalty = value))
                    .add(toggle("diamond_netherite_repair", defaults.diamondNetheriteRepair, () -> server.diamondNetheriteRepair, value -> server.diamondNetheriteRepair = value))
                    .add(toggle("penalty_reset", defaults.penaltyReset, () -> server.penaltyReset, value -> server.penaltyReset = value))
                    .add(levels("penalty_reset_cost", defaults.penaltyResetCost, () -> server.penaltyResetCost, value -> server.penaltyResetCost = value));
        }
        if (leftToTemper.contains(TemperTakeover.Feature.NO_ANVIL_LIMIT)) {
            page.note("no_anvil_limit_temper");
        } else {
            page.add(toggle("no_anvil_limit", defaults.noAnvilLimit, () -> server.noAnvilLimit, value -> server.noAnvilLimit = value));
        }
        page.caption("boots");
        if (leftToTemper.contains(TemperTakeover.Feature.SAVE_CROPS)) {
            page.note("feather_falling_saves_crops_temper");
        } else {
            page.add(toggle("feather_falling_saves_crops", defaults.featherFallingSavesCrops, () -> server.featherFallingSavesCrops, value -> server.featherFallingSavesCrops = value));
        }
        page.caption("armored_elytra")
                .add(toggle("armored_elytra", defaults.armoredElytra, () -> server.armoredElytra, value -> server.armoredElytra = value))
                .add(levels("armored_elytra_cost", defaults.armoredElytraCost, () -> server.armoredElytraCost, value -> server.armoredElytraCost = value))
                .add(toggle("armored_elytra_wings", defaults.armoredElytraWings, () -> server.armoredElytraWings, value -> server.armoredElytraWings = value))
                .add(toggle("armored_elytra_icons", defaults.armoredElytraIcons, () -> server.armoredElytraIcons, value -> server.armoredElytraIcons = value))
                .add(toggle("import_armored_elytra", defaults.importArmoredElytra, () -> server.importArmoredElytra, value -> server.importArmoredElytra = value))
                .caption("grindstone");
        if (leftToTemper.contains(TemperTakeover.Feature.LIFT_CURSES)) {
            page.note("curse_cleanser_temper").note("grind_enchantments_temper");
            return;
        }
        page.add(toggle("curse_cleanser", defaults.curseCleanser, () -> server.curseCleanser, value -> server.curseCleanser = value))
                .add(toggle("grind_enchantments", defaults.grindEnchantments, () -> server.grindEnchantments, value -> server.grindEnchantments = value))
                .add(toggle("grind_extraction", defaults.grindExtraction, () -> server.grindExtraction, value -> server.grindExtraction = value))
                .add(toggle("grind_transfer", defaults.grindTransfer, () -> server.grindTransfer, value -> server.grindTransfer = value))
                .add(toggle("extract_curses", defaults.extractCurses, () -> server.extractCurses, value -> server.extractCurses = value))
                .add(toggle("grind_consume_source", defaults.grindConsumeSource, () -> server.grindConsumeSource, value -> server.grindConsumeSource = value))
                .add(toggle("grind_only_first", defaults.grindOnlyFirst, () -> server.grindOnlyFirst, value -> server.grindOnlyFirst = value))
                .add(toggle("grind_cost_in_points", defaults.grindCostInPoints, () -> server.grindCostInPoints, value -> server.grindCostInPoints = value))
                .foldedCaption("grind_costs")
                .add(decimal("grind_extraction_factor", defaults.grindExtractionFactor, 0, 2, 0.05,
                        () -> server.grindExtractionFactor, value -> server.grindExtractionFactor = value))
                .add(decimal("grind_extraction_offset", defaults.grindExtractionOffset, 0, 50, 0.5,
                        () -> server.grindExtractionOffset, value -> server.grindExtractionOffset = value))
                .add(decimal("grind_transfer_normal_factor", defaults.grindTransferNormalFactor, 0, 20, 0.5,
                        () -> server.grindTransferNormalFactor, value -> server.grindTransferNormalFactor = value))
                .add(decimal("grind_transfer_treasure_factor", defaults.grindTransferTreasureFactor, 0, 20, 0.5,
                        () -> server.grindTransferTreasureFactor, value -> server.grindTransferTreasureFactor = value))
                .add(decimal("grind_transfer_factor", defaults.grindTransferFactor, 0, 2, 0.05,
                        () -> server.grindTransferFactor, value -> server.grindTransferFactor = value))
                .add(decimal("grind_transfer_offset", defaults.grindTransferOffset, 0, 10, 0.5,
                        () -> server.grindTransferOffset, value -> server.grindTransferOffset = value));
    }

    private static void buildingRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("beacons")
                .add(toggle("beacon_placement", defaults.beaconPlacement, () -> server.beaconPlacement, value -> server.beaconPlacement = value))
                .add(Setting.slider("beacon_maximum_layers", defaults.beaconMaximumLayers, 1, 4, 1,
                        value -> Component.literal(Integer.toString(value)),
                        () -> server.beaconMaximumLayers, value -> server.beaconMaximumLayers = value))
                .add(toggle("break_beacon_base", defaults.breakBeaconBase, () -> server.breakBeaconBase, value -> server.breakBeaconBase = value))
                .add(toggle("drop_replaced_beacon_blocks", defaults.dropReplacedBeaconBlocks, () -> server.dropReplacedBeaconBlocks, value -> server.dropReplacedBeaconBlocks = value))
                .caption("conduits")
                .add(toggle("conduit_placement", defaults.conduitPlacement, () -> server.conduitPlacement, value -> server.conduitPlacement = value))
                .add(Setting.slider("conduit_placement_distance", defaults.conduitPlacementDistance, 0, 16, 1,
                        value -> Component.translatable("vanilla_plus_features.blocks", value),
                        () -> server.conduitPlacementDistance, value -> server.conduitPlacementDistance = value))
                .add(toggle("break_conduit_frame", defaults.breakConduitFrame, () -> server.breakConduitFrame, value -> server.breakConduitFrame = value))
                .add(toggle("drop_replaced_conduit_blocks", defaults.dropReplacedConduitBlocks, () -> server.dropReplacedConduitBlocks, value -> server.dropReplacedConduitBlocks = value))
                .add(toggle("clear_completed_conduit", defaults.clearCompletedConduit, () -> server.clearCompletedConduit, value -> server.clearCompletedConduit = value))
                .caption("mining")
                .add(toggle("netherite_instamine", defaults.netheriteInstamine, () -> server.netheriteInstamine, value -> server.netheriteInstamine = value))
                .add(decimal("instamine_pickaxe_speed", defaults.instaminePickaxeSpeed, 0, 100, 1,
                        () -> server.instaminePickaxeSpeed, value -> server.instaminePickaxeSpeed = value))
                .add(decimal("instamine_axe_speed", defaults.instamineAxeSpeed, 0, 100, 1,
                        () -> server.instamineAxeSpeed, value -> server.instamineAxeSpeed = value));
    }

    private static void creatureRows(SettingsPage page, ServerConfig server, ServerConfig defaults, Set<TemperTakeover.Feature> leftToTemper) {
        page.caption("mobs_and_weather")
                .add(toggle("no_enderman_grief", defaults.noEndermanGrief, () -> server.noEndermanGrief, value -> server.noEndermanGrief = value))
                .add(toggle("all_weather_channeling", defaults.allWeatherChanneling, () -> server.allWeatherChanneling, value -> server.allWeatherChanneling = value))
                .caption("happy_ghasts");
        if (leftToTemper.contains(TemperTakeover.Feature.SWIFT_FLIGHT)) {
            page.note("swift_flight_temper");
        } else {
            page.add(toggle("swift_flight", defaults.swiftFlight, () -> server.swiftFlight, value -> server.swiftFlight = value))
                    .add(toggle("swift_flight_book_loot", defaults.swiftFlightBookLoot, () -> server.swiftFlightBookLoot, value -> server.swiftFlightBookLoot = value));
        }
        page.caption("pets")
                .add(toggle("transfer_pet_owner", defaults.transferPetOwner, () -> server.transferPetOwner, value -> server.transferPetOwner = value))
                .add(toggle("call_parrot", defaults.callParrot, () -> server.callParrot, value -> server.callParrot = value))
                .add(toggle("call_nautilus", defaults.callNautilus, () -> server.callNautilus, value -> server.callNautilus = value))
                .add(toggle("call_horse", defaults.callHorse, () -> server.callHorse, value -> server.callHorse = value))
                .add(toggle("call_happy_ghast", defaults.callHappyGhast, () -> server.callHappyGhast, value -> server.callHappyGhast = value))
                .add(toggle("call_dog", defaults.callDog, () -> server.callDog, value -> server.callDog = value))
                .add(toggle("call_cat", defaults.callCat, () -> server.callCat, value -> server.callCat = value))
                .foldedCaption("calling_details")
                .add(toggle("call_cross_dimensions", defaults.callCrossDimensions, () -> server.callCrossDimensions, value -> server.callCrossDimensions = value))
                .add(toggle("nautilus_requires_water", defaults.nautilusRequiresWater, () -> server.nautilusRequiresWater, value -> server.nautilusRequiresWater = value))
                .add(toggle("call_mounted_pets", defaults.callMountedPets, () -> server.callMountedPets, value -> server.callMountedPets = value))
                .add(toggle("call_occupied_happy_ghasts", defaults.callOccupiedHappyGhasts, () -> server.callOccupiedHappyGhasts, value -> server.callOccupiedHappyGhasts = value))
                .add(toggle("call_unowned_horns_shared", defaults.callUnownedHornsShared, () -> server.callUnownedHornsShared, value -> server.callUnownedHornsShared = value))
                .add(toggle("mount_called_pets", defaults.mountCalledPets, () -> server.mountCalledPets, value -> server.mountCalledPets = value))
                .add(toggle("preserve_pet_leashes", defaults.preservePetLeashes, () -> server.preservePetLeashes, value -> server.preservePetLeashes = value))
                .add(typeList("call_horse_types", defaults.callHorseTypes, () -> server.callHorseTypes, value -> server.callHorseTypes = value))
                .add(typeList("call_nautilus_types", defaults.callNautilusTypes, () -> server.callNautilusTypes, value -> server.callNautilusTypes = value))
                .caption("leads")
                .add(toggle("unbreakable_leads", defaults.unbreakableLeads, () -> server.unbreakableLeads, value -> server.unbreakableLeads = value))
                .add(toggle("leads_bring_to_holder", defaults.leadsBringToHolder, () -> server.leadsBringToHolder, value -> server.leadsBringToHolder = value))
                .add(toggle("leads_keep_on_firework", defaults.leadsKeepOnFirework, () -> server.leadsKeepOnFirework, value -> server.leadsKeepOnFirework = value))
                .caption("riding")
                .add(toggle("ride_through_leaves", defaults.rideThroughLeaves, () -> server.rideThroughLeaves, value -> server.rideThroughLeaves = value));
    }

    private static void petCareRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("pet_collars")
                .add(toggle("pet_collars", defaults.petCollars, () -> server.petCollars, value -> server.petCollars = value))
                .add(toggle("every_pet_leaves_collar", defaults.everyPetLeavesCollar, () -> server.everyPetLeavesCollar, value -> server.everyPetLeavesCollar = value))
                .caption("healthier_pets")
                .add(toggle("healthier_pets", defaults.healthierPets, () -> server.healthierPets, value -> server.healthierPets = value))
                .add(percent("pet_health_bonus", defaults.petHealthBonus, 0, 300, 5, () -> server.petHealthBonus, value -> server.petHealthBonus = value))
                .add(new TextListSetting("pet_health_overrides", split(defaults.petHealthOverrides),
                        () -> split(server.petHealthOverrides), values -> server.petHealthOverrides = String.join(",", values)))
                .add(decimal("pet_heal_amount", defaults.petHealAmount, 0, 10, 0.5, () -> server.petHealAmount, value -> server.petHealAmount = value))
                .add(Setting.slider("pet_heal_seconds", defaults.petHealSeconds, 1, 120, 1, VanillaPlusSettings::formatSeconds,
                        () -> server.petHealSeconds, value -> server.petHealSeconds = value));
    }

    private static void harderMobRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        List<Component> tiers = List.of("leather", "copper", "gold", "chainmail", "iron", "diamond", "netherite").stream()
                .map(tier -> (Component) Component.translatable("vanilla_plus_features.gear_tier." + tier)).toList();
        page.caption("harder_mobs_sources")
                .note("harder_mobs")
                .add(toggle("harder_mobs_from_spawners", defaults.harderMobsFromSpawners, () -> server.harderMobsFromSpawners, value -> server.harderMobsFromSpawners = value))
                .add(toggle("harder_mobs_from_spawn_eggs", defaults.harderMobsFromSpawnEggs, () -> server.harderMobsFromSpawnEggs, value -> server.harderMobsFromSpawnEggs = value))
                .add(toggle("harder_mobs_in_raids", defaults.harderMobsInRaids, () -> server.harderMobsInRaids, value -> server.harderMobsInRaids = value))
                .add(toggle("harder_mobs_in_structures", defaults.harderMobsInStructures, () -> server.harderMobsInStructures, value -> server.harderMobsInStructures = value))
                .caption("mob_gear")
                .add(toggle("mob_gear", defaults.mobGear, () -> server.mobGear, value -> server.mobGear = value))
                .add(percent("mob_armor_chance", defaults.mobArmorChance, 0, 100, 1, () -> server.mobArmorChance, value -> server.mobArmorChance = value))
                .add(percent("mob_weapon_chance", defaults.mobWeaponChance, 0, 100, 1, () -> server.mobWeaponChance, value -> server.mobWeaponChance = value))
                .add(percent("mob_tipped_arrow_chance", defaults.mobTippedArrowChance, 0, 100, 1, () -> server.mobTippedArrowChance, value -> server.mobTippedArrowChance = value))
                .add(Setting.choice("mob_gear_ceiling", defaults.mobGearCeiling, tiers, () -> server.mobGearCeiling, value -> server.mobGearCeiling = value))
                .add(percent("mob_gear_enchant_chance", defaults.mobGearEnchantChance, 0, 100, 1, () -> server.mobGearEnchantChance, value -> server.mobGearEnchantChance = value))
                .add(Setting.slider("mob_gear_enchant_level", defaults.mobGearEnchantLevel, 5, 30, 1,
                        value -> Component.translatable("vanilla_plus_features.levels", value),
                        () -> server.mobGearEnchantLevel, value -> server.mobGearEnchantLevel = value))
                .add(percent("mob_gear_drop_chance", defaults.mobGearDropChance, 0, 100, 0.5, () -> server.mobGearDropChance, value -> server.mobGearDropChance = value))
                .caption("elite_mobs")
                .add(toggle("elite_mobs", defaults.eliteMobs, () -> server.eliteMobs, value -> server.eliteMobs = value))
                .add(percent("elite_chance", defaults.eliteChance, 0, 50, 0.5, () -> server.eliteChance, value -> server.eliteChance = value))
                .add(decimal("elite_health_multiplier", defaults.eliteHealthMultiplier, 1, 10, 0.25,
                        () -> server.eliteHealthMultiplier, value -> server.eliteHealthMultiplier = value))
                .add(decimal("elite_damage_multiplier", defaults.eliteDamageMultiplier, 1, 10, 0.25,
                        () -> server.eliteDamageMultiplier, value -> server.eliteDamageMultiplier = value))
                .add(decimal("elite_experience_multiplier", defaults.eliteExperienceMultiplier, 1, 20, 0.5,
                        () -> server.eliteExperienceMultiplier, value -> server.eliteExperienceMultiplier = value))
                .add(decimal("elite_size", defaults.eliteSize, 1, 1.5, 0.05, () -> server.eliteSize, value -> server.eliteSize = value))
                .add(toggle("elite_particles", defaults.eliteParticles, () -> server.eliteParticles, value -> server.eliteParticles = value))
                .add(typeList("elite_types", defaults.eliteTypes, () -> server.eliteTypes, value -> server.eliteTypes = value))
                .caption("mob_packs")
                .add(toggle("mob_packs", defaults.mobPacks, () -> server.mobPacks, value -> server.mobPacks = value))
                .add(percent("mob_pack_chance", defaults.mobPackChance, 0, 50, 0.5, () -> server.mobPackChance, value -> server.mobPackChance = value))
                .add(Setting.slider("mob_pack_size", defaults.mobPackSize, 1, 8, 1, value -> Component.literal(Integer.toString(value)),
                        () -> server.mobPackSize, value -> server.mobPackSize = value))
                .add(Setting.slider("mob_pack_leader_bonus", defaults.mobPackLeaderBonus, 1, 3, 1, value -> Component.literal(Integer.toString(value)),
                        () -> server.mobPackLeaderBonus, value -> server.mobPackLeaderBonus = value))
                .caption("mob_scaling")
                .add(toggle("mob_scaling", defaults.mobScaling, () -> server.mobScaling, value -> server.mobScaling = value))
                .add(toggle("mob_scaling_stats", defaults.mobScalingStats, () -> server.mobScalingStats, value -> server.mobScalingStats = value))
                .foldedCaption("mob_scaling_details")
                .add(Setting.slider("mob_scaling_distance_start", defaults.mobScalingDistanceStart, 0, 10000, 100,
                        value -> Component.translatable("vanilla_plus_features.blocks", value),
                        () -> server.mobScalingDistanceStart, value -> server.mobScalingDistanceStart = value))
                .add(percent("mob_scaling_distance_bonus", defaults.mobScalingDistanceBonus, 0, 100, 1,
                        () -> server.mobScalingDistanceBonus, value -> server.mobScalingDistanceBonus = value))
                .add(percent("mob_scaling_distance_cap", defaults.mobScalingDistanceCap, 0, 500, 5,
                        () -> server.mobScalingDistanceCap, value -> server.mobScalingDistanceCap = value))
                .add(percent("mob_scaling_depth_bonus", defaults.mobScalingDepthBonus, 0, 50, 1,
                        () -> server.mobScalingDepthBonus, value -> server.mobScalingDepthBonus = value))
                .add(percent("mob_scaling_depth_cap", defaults.mobScalingDepthCap, 0, 500, 5,
                        () -> server.mobScalingDepthCap, value -> server.mobScalingDepthCap = value))
                .add(percent("mob_scaling_age_bonus", defaults.mobScalingAgeBonus, 0, 100, 1,
                        () -> server.mobScalingAgeBonus, value -> server.mobScalingAgeBonus = value))
                .add(percent("mob_scaling_age_cap", defaults.mobScalingAgeCap, 0, 500, 5,
                        () -> server.mobScalingAgeCap, value -> server.mobScalingAgeCap = value));
    }

    private static void graveRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("graves")
                .add(toggle("graves", defaults.graves, () -> server.graves, value -> server.graves = value))
                .add(toggle("grave_keeps_experience", defaults.graveKeepsExperience, () -> server.graveKeepsExperience, value -> server.graveKeepsExperience = value))
                .add(toggle("grave_owner_only", defaults.graveOwnerOnly, () -> server.graveOwnerOnly, value -> server.graveOwnerOnly = value))
                .add(toggle("grave_auto_equip", defaults.graveAutoEquip, () -> server.graveAutoEquip, value -> server.graveAutoEquip = value))
                .add(toggle("grave_sneak_drops_at_grave", defaults.graveSneakDropsAtGrave, () -> server.graveSneakDropsAtGrave, value -> server.graveSneakDropsAtGrave = value))
                .add(toggle("grave_death_message", defaults.graveDeathMessage, () -> server.graveDeathMessage, value -> server.graveDeathMessage = value))
                .add(toggle("grave_commands", defaults.graveCommands, () -> server.graveCommands, value -> server.graveCommands = value))
                .caption("grave_despawning")
                .add(toggle("grave_despawn", defaults.graveDespawn, () -> server.graveDespawn, value -> server.graveDespawn = value))
                .add(Setting.slider("grave_despawn_time", defaults.graveDespawnTicks / 20, ServerConfig.MIN_GRAVE_DESPAWN_TICKS / 20,
                        ServerConfig.MAX_GRAVE_DESPAWN_TICKS / 20, 20, VanillaPlusSettings::formatSeconds,
                        () -> server.graveDespawnTicks / 20, value -> server.graveDespawnTicks = value * 20))
                .caption("grave_looks")
                .add(toggle("grave_show_name", defaults.graveShowName, () -> server.graveShowName, value -> server.graveShowName = value))
                .add(toggle("grave_name_from_afar", defaults.graveNameFromAfar, () -> server.graveNameFromAfar, value -> server.graveNameFromAfar = value))
                .add(toggle("grave_effects", defaults.graveEffects, () -> server.graveEffects, value -> server.graveEffects = value))
                .add(toggle("grave_glowing", defaults.graveGlowing, () -> server.graveGlowing, value -> server.graveGlowing = value))
                .add(toggle("grave_glowing_items", defaults.graveGlowingItems, () -> server.graveGlowingItems, value -> server.graveGlowingItems = value))
                .foldedCaption("grave_placement")
                .add(toggle("grave_inside_blocks", defaults.graveInsideBlocks, () -> server.graveInsideBlocks, value -> server.graveInsideBlocks = value))
                .add(toggle("grave_lava_protection", defaults.graveLavaProtection, () -> server.graveLavaProtection, value -> server.graveLavaProtection = value))
                .add(toggle("grave_water_protection", defaults.graveWaterProtection, () -> server.graveWaterProtection, value -> server.graveWaterProtection = value))
                .add(toggle("grave_end_protection", defaults.graveEndProtection, () -> server.graveEndProtection, value -> server.graveEndProtection = value))
                .add(toggle("grave_void_protection", defaults.graveVoidProtection, () -> server.graveVoidProtection, value -> server.graveVoidProtection = value));
    }

    private static void chalkRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("chalk")
                .add(toggle("chalk", defaults.chalk, () -> server.chalk, value -> server.chalk = value))
                .add(toggle("chalk_particles", defaults.chalkParticles, () -> server.chalkParticles, value -> server.chalkParticles = value))
                .add(toggle("chalk_water_removes_marks", defaults.chalkWaterRemovesMarks, () -> server.chalkWaterRemovesMarks, value -> server.chalkWaterRemovesMarks = value))
                .add(Setting.slider("chalk_view_distance", defaults.chalkViewDistance, 8, 512, 8,
                        value -> Component.translatable("vanilla_plus_features.blocks", value),
                        () -> server.chalkViewDistance, value -> server.chalkViewDistance = value))
                .caption("glow_chalk")
                .add(toggle("chalk_glow_light", defaults.chalkGlowLight, () -> server.chalkGlowLight, value -> server.chalkGlowLight = value))
                .add(Setting.slider("chalk_glow_light_level", defaults.chalkGlowLightLevel, 1, 15, 1,
                        value -> Component.literal(Integer.toString(value)),
                        () -> server.chalkGlowLightLevel, value -> server.chalkGlowLightLevel = value));
    }

    /**
     * The two switches and the plain settings of protection fields and shops. Field types, disabled dimensions
     * and unbreakable blocks are lists of objects, so they are edited in the server settings file.
     */
    private static void protectionRows(SettingsPage page, ServerConfig server) {
        ModConfig defaults = ModConfig.defaults();
        ModConfig settings = server.protectionSettings;
        page.caption("protection_fields")
                .add(toggle("protection", true, () -> server.protection, value -> server.protection = value))
                .add(toggle("auto_visualize_on_create", defaults.autoVisualizeOnCreate, () -> settings.autoVisualizeOnCreate, value -> settings.autoVisualizeOnCreate = value))
                .add(toggle("auto_visualize_on_conflict", defaults.autoVisualizeOnConflict, () -> settings.autoVisualizeOnConflict, value -> settings.autoVisualizeOnConflict = value))
                .add(Setting.slider("visualization_seconds", defaults.visualizationSeconds, 1, 120, 1, VanillaPlusSettings::formatSeconds,
                        () -> settings.visualizationSeconds, value -> settings.visualizationSeconds = value))
                .add(toggle("visualization_long_distance", defaults.visualizationLongDistance, () -> settings.visualizationLongDistance, value -> settings.visualizationLongDistance = value))
                .add(toggle("notify_on_denied_action", defaults.notifyOnDeniedAction, () -> settings.notifyOnDeniedAction, value -> settings.notifyOnDeniedAction = value))
                .add(toggle("public_field_info", defaults.publicFieldInfo, () -> settings.publicFieldInfo, value -> settings.publicFieldInfo = value))
                .add(toggle("prevent_place_everywhere", defaults.preventPlaceEverywhere, () -> settings.preventPlaceEverywhere, value -> settings.preventPlaceEverywhere = value))
                .add(toggle("prevent_break_everywhere", defaults.preventBreakEverywhere, () -> settings.preventBreakEverywhere, value -> settings.preventBreakEverywhere = value))
                .add(Setting.slider("command_target_distance", defaults.commandTargetDistance, 1, 64, 1,
                        value -> Component.translatable("vanilla_plus_features.blocks", value),
                        () -> settings.commandTargetDistance, value -> settings.commandTargetDistance = value))
                .add(Setting.slider("max_snitch_entries", defaults.maxSnitchEntries, 10, 1000, 10,
                        value -> Component.literal(Integer.toString(value)),
                        () -> settings.maxSnitchEntries, value -> settings.maxSnitchEntries = value))
                .caption("shops")
                .add(toggle("shops", true, () -> server.shops, value -> server.shops = value))
                .add(toggle("shop_trade_by_held_item", defaults.shopTradeByHeldItem, () -> settings.shopTradeByHeldItem, value -> settings.shopTradeByHeldItem = value))
                .add(toggle("shop_buy_only", defaults.shopBuyOnly, () -> settings.shopBuyOnly, value -> settings.shopBuyOnly = value))
                .note("protection_file_settings")
                .foldedCaption("protection_diagnostics")
                .add(toggle("protection_debug", defaults.debug, () -> settings.debug, value -> settings.debug = value))
                .add(toggle("protection_debug_for_ops", defaults.debugForOps, () -> settings.debugForOps, value -> settings.debugForOps = value));
    }

    private static void hopperRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("hopper_modules")
                .add(toggle("hopper_modules", defaults.hopperModules, () -> server.hopperModules, value -> server.hopperModules = value))
                .add(toggle("hopper_module_comparators", defaults.hopperModuleComparators, () -> server.hopperModuleComparators, value -> server.hopperModuleComparators = value));
    }

    private static void stonecutterRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("stonecutter")
                .add(toggle("stonecutter_recipes", defaults.stonecutterRecipes, () -> server.stonecutterRecipes, value -> server.stonecutterRecipes = value))
                .add(toggle("stonecutter_wood", defaults.stonecutterWood, () -> server.stonecutterWood, value -> server.stonecutterWood = value))
                .add(toggle("stonecutter_copper", defaults.stonecutterCopper, () -> server.stonecutterCopper, value -> server.stonecutterCopper = value))
                .add(toggle("stonecutter_stone", defaults.stonecutterStone, () -> server.stonecutterStone, value -> server.stonecutterStone = value))
                .add(toggle("stonecutter_stone_recycling", defaults.stonecutterStoneRecycling, () -> server.stonecutterStoneRecycling, value -> server.stonecutterStoneRecycling = value))
                .add(toggle("stonecutter_wood_recycling", defaults.stonecutterWoodRecycling, () -> server.stonecutterWoodRecycling, value -> server.stonecutterWoodRecycling = value))
                .add(toggle("slab_reassembly", defaults.slabReassembly, () -> server.slabReassembly, value -> server.slabReassembly = value));
    }

    private static void treeRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        List<FellingTrigger> triggers = List.of(FellingTrigger.values());
        page.caption("leaf_decay")
                .add(toggle("fast_leaf_decay", defaults.fastLeafDecay, () -> server.fastLeafDecay, value -> server.fastLeafDecay = value))
                .add(ticks("leaf_decay_min_ticks", defaults.leafDecayMinTicks, () -> server.leafDecayMinTicks, value -> server.leafDecayMinTicks = value))
                .add(ticks("leaf_decay_max_ticks", defaults.leafDecayMaxTicks, () -> server.leafDecayMaxTicks, value -> server.leafDecayMaxTicks = value))
                .add(toggle("leaf_decay_particles", defaults.leafDecayParticles, () -> server.leafDecayParticles, value -> server.leafDecayParticles = value))
                .add(toggle("leaf_decay_sound", defaults.leafDecaySound, () -> server.leafDecaySound, value -> server.leafDecaySound = value))
                .add(toggle("leaf_decay_same_kind", defaults.leafDecaySameKind, () -> server.leafDecaySameKind, value -> server.leafDecaySameKind = value))
                .caption("tree_felling")
                .add(toggle("tree_felling", defaults.treeFelling, () -> server.treeFelling, value -> server.treeFelling = value))
                .add(Setting.choice("tree_felling_default_trigger",
                        triggers.indexOf(FellingTrigger.byId(defaults.treeFellingDefaultTrigger, FellingTrigger.UNLESS_CROUCHING)),
                        triggers.stream().<Component>map(trigger -> Component.translatable("vanilla_plus_features.tree_felling.choice." + trigger.id())).toList(),
                        () -> triggers.indexOf(FellingTrigger.byId(server.treeFellingDefaultTrigger, FellingTrigger.UNLESS_CROUCHING)),
                        index -> server.treeFellingDefaultTrigger = triggers.get(index).id()))
                .add(toggle("tree_felling_slowdown", defaults.treeFellingSlowdown, () -> server.treeFellingSlowdown, value -> server.treeFellingSlowdown = value))
                .add(decimal("tree_felling_max_slowdown", defaults.treeFellingMaxSlowdown, 1, ServerConfig.MAX_TREE_FELLING_SLOWDOWN, 0.5,
                        () -> server.treeFellingMaxSlowdown, value -> server.treeFellingMaxSlowdown = value))
                .add(toggle("tree_felling_drops_at_stump", defaults.treeFellingDropsAtStump, () -> server.treeFellingDropsAtStump, value -> server.treeFellingDropsAtStump = value))
                .add(toggle("tree_felling_nether_fungi", defaults.treeFellingNetherFungi, () -> server.treeFellingNetherFungi, value -> server.treeFellingNetherFungi = value))
                .foldedCaption("tree_felling_details")
                .add(Setting.slider("tree_felling_max_logs", defaults.treeFellingMaxLogs, 16, ServerConfig.MAX_TREE_FELLING_LOGS, 16,
                        value -> Component.literal(Integer.toString(value)),
                        () -> server.treeFellingMaxLogs, value -> server.treeFellingMaxLogs = value))
                .add(Setting.slider("tree_felling_min_leaves", defaults.treeFellingMinLeaves, 0, ServerConfig.MAX_TREE_FELLING_MIN_LEAVES, 1,
                        value -> Component.literal(Integer.toString(value)),
                        () -> server.treeFellingMinLeaves, value -> server.treeFellingMinLeaves = value))
                .add(toggle("tree_felling_track_placed_logs", defaults.treeFellingTrackPlacedLogs, () -> server.treeFellingTrackPlacedLogs, value -> server.treeFellingTrackPlacedLogs = value));
    }

    private static Setting ticks(String key, int defaultValue, Supplier<Integer> getter, Consumer<Integer> setter) {
        return Setting.slider(key, defaultValue, ServerConfig.MIN_LEAF_DECAY_TICKS, ServerConfig.MAX_LEAF_DECAY_TICKS, 1,
                value -> Component.translatable("vanilla_plus_features.ticks", value), getter::get, setter::accept);
    }

    private static void villagerRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("villager_inventories")
                .add(toggle("villager_inventories", defaults.villagerInventories, () -> server.villagerInventories, value -> server.villagerInventories = value))
                .add(typeList("villager_inventory_openers", defaults.villagerInventoryOpeners, () -> server.villagerInventoryOpeners, value -> server.villagerInventoryOpeners = value))
                .add(toggle("villager_inventory_editable", defaults.villagerInventoryEditable, () -> server.villagerInventoryEditable, value -> server.villagerInventoryEditable = value))
                .add(toggle("villager_inventory_operators_only", defaults.villagerInventoryOperatorsOnly, () -> server.villagerInventoryOperatorsOnly, value -> server.villagerInventoryOperatorsOnly = value))
                .add(toggle("villager_inventory_wandering_traders", defaults.villagerInventoryWanderingTraders, () -> server.villagerInventoryWanderingTraders, value -> server.villagerInventoryWanderingTraders = value))
                .caption("bulk_trading")
                .add(toggle("bulk_trading", defaults.bulkTrading, () -> server.bulkTrading, value -> server.bulkTrading = value))
                .add(toggle("bulk_trade_skip_damageable", defaults.bulkTradeSkipDamageable, () -> server.bulkTradeSkipDamageable, value -> server.bulkTradeSkipDamageable = value))
                .add(toggle("bulk_trade_skip_unstackable", defaults.bulkTradeSkipUnstackable, () -> server.bulkTradeSkipUnstackable, value -> server.bulkTradeSkipUnstackable = value))
                .add(toggle("bulk_trade_exact_payment", defaults.bulkTradeExactPayment, () -> server.bulkTradeExactPayment, value -> server.bulkTradeExactPayment = value))
                .add(toggle("bulk_trade_stop_on_price_rise", defaults.bulkTradeStopOnPriceRise, () -> server.bulkTradeStopOnPriceRise, value -> server.bulkTradeStopOnPriceRise = value))
                .add(toggle("bulk_trade_stop_on_level_up", defaults.bulkTradeStopOnLevelUp, () -> server.bulkTradeStopOnLevelUp, value -> server.bulkTradeStopOnLevelUp = value))
                .add(toggle("bulk_trade_hint", defaults.bulkTradeHint, () -> server.bulkTradeHint, value -> server.bulkTradeHint = value));
    }

    private static void spawningRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("mob_counts")
                .add(toggle("mob_counts", defaults.mobCounts, () -> server.mobCounts, value -> server.mobCounts = value))
                .add(mobCount("monster_count", defaults.monsterCount, () -> server.monsterCount, value -> server.monsterCount = value))
                .add(mobCount("creature_count", defaults.creatureCount, () -> server.creatureCount, value -> server.creatureCount = value))
                .add(mobCount("ambient_count", defaults.ambientCount, () -> server.ambientCount, value -> server.ambientCount = value))
                .add(mobCount("axolotl_count", defaults.axolotlCount, () -> server.axolotlCount, value -> server.axolotlCount = value))
                .add(mobCount("underground_water_creature_count", defaults.undergroundWaterCreatureCount, () -> server.undergroundWaterCreatureCount, value -> server.undergroundWaterCreatureCount = value))
                .add(mobCount("water_creature_count", defaults.waterCreatureCount, () -> server.waterCreatureCount, value -> server.waterCreatureCount = value))
                .add(mobCount("water_ambient_count", defaults.waterAmbientCount, () -> server.waterAmbientCount, value -> server.waterAmbientCount = value))
                .caption("per_player_spawning")
                .add(toggle("per_player_spawning", defaults.perPlayerSpawning, () -> server.perPlayerSpawning, value -> server.perPlayerSpawning = value))
                .add(toggle("spawn_ceiling", defaults.spawnCeiling, () -> server.spawnCeiling, value -> server.spawnCeiling = value))
                .add(toggle("afk_players_shareless", defaults.afkPlayersShareless, () -> server.afkPlayersShareless, value -> server.afkPlayersShareless = value))
                .add(Setting.slider("afk_minutes", defaults.afkMinutes, ServerConfig.MIN_AFK_MINUTES, ServerConfig.MAX_AFK_MINUTES, 1,
                        value -> Component.translatable("vanilla_plus_features.minutes", value),
                        () -> server.afkMinutes, value -> server.afkMinutes = value))
                .caption("clearable_outposts")
                .add(toggle("clearable_outposts", defaults.clearableOutposts, () -> server.clearableOutposts, value -> server.clearableOutposts = value))
                .add(Setting.slider("outpost_kills_needed", defaults.outpostKillsNeeded, 1, ServerConfig.MAX_OUTPOST_KILLS, 1,
                        value -> Component.literal(Integer.toString(value)),
                        () -> server.outpostKillsNeeded, value -> server.outpostKillsNeeded = value))
                .add(Setting.slider("outpost_radius", defaults.outpostRadius, ServerConfig.MIN_OUTPOST_RADIUS, ServerConfig.MAX_OUTPOST_RADIUS, 1,
                        value -> Component.translatable("vanilla_plus_features.blocks", value),
                        () -> server.outpostRadius, value -> server.outpostRadius = value))
                .add(toggle("outpost_player_kills_only", defaults.outpostPlayerKillsOnly, () -> server.outpostPlayerKillsOnly, value -> server.outpostPlayerKillsOnly = value))
                .add(toggle("outpost_messages", defaults.outpostMessages, () -> server.outpostMessages, value -> server.outpostMessages = value));
    }

    /** A mob count from 0 (none of that category spawns) to three times vanilla's own, which is the default. */
    private static Setting mobCount(String key, int defaultValue, Supplier<Integer> getter, Consumer<Integer> setter) {
        return Setting.slider(key, defaultValue, 0, defaultValue * ServerConfig.MAX_MOB_COUNT_FACTOR, 1,
                value -> value == 0 ? Component.translatable("vanilla_plus_features.mob_count.off") : Component.literal(Integer.toString(value)),
                getter::get, setter::accept);
    }

    private static void catchUpRows(SettingsPage page, ServerConfig server, ServerConfig defaults) {
        page.caption("time_keeps_passing")
                .note("catch_up_experimental")
                .add(toggle("catch_up", defaults.catchUp, () -> server.catchUp, value -> server.catchUp = value))
                .add(Setting.slider("catch_up_lived_in", defaults.catchUpLivedInMinutes, 0,
                        ServerConfig.MAX_CATCH_UP_LIVED_IN_MINUTES, 10, value -> formatSeconds(value * 60),
                        () -> server.catchUpLivedInMinutes, value -> server.catchUpLivedInMinutes = value))
                .add(Setting.slider("catch_up_max_days", defaults.catchUpMaxDays, 1, ServerConfig.MAX_CATCH_UP_DAYS, 1,
                        value -> Component.translatable("vanilla_plus_features.days", value),
                        () -> server.catchUpMaxDays, value -> server.catchUpMaxDays = value))
                .add(decimal("catch_up_budget", defaults.catchUpBudgetMs, ServerConfig.MIN_CATCH_UP_BUDGET_MS,
                        ServerConfig.MAX_CATCH_UP_BUDGET_MS, 0.05, () -> server.catchUpBudgetMs, value -> server.catchUpBudgetMs = value))
                .foldedCaption("catch_up_kinds")
                .add(toggle("catch_up_crops", defaults.catchUpCrops, () -> server.catchUpCrops, value -> server.catchUpCrops = value))
                .add(toggle("catch_up_stems", defaults.catchUpStems, () -> server.catchUpStems, value -> server.catchUpStems = value))
                .add(toggle("catch_up_saplings", defaults.catchUpSaplings, () -> server.catchUpSaplings, value -> server.catchUpSaplings = value))
                .add(toggle("catch_up_sugar_cane", defaults.catchUpSugarCane, () -> server.catchUpSugarCane, value -> server.catchUpSugarCane = value))
                .add(toggle("catch_up_cactus", defaults.catchUpCactus, () -> server.catchUpCactus, value -> server.catchUpCactus = value))
                .add(toggle("catch_up_bamboo", defaults.catchUpBamboo, () -> server.catchUpBamboo, value -> server.catchUpBamboo = value))
                .add(toggle("catch_up_cocoa", defaults.catchUpCocoa, () -> server.catchUpCocoa, value -> server.catchUpCocoa = value))
                .add(toggle("catch_up_sweet_berries", defaults.catchUpSweetBerries, () -> server.catchUpSweetBerries, value -> server.catchUpSweetBerries = value))
                .add(toggle("catch_up_nether_wart", defaults.catchUpNetherWart, () -> server.catchUpNetherWart, value -> server.catchUpNetherWart = value))
                .add(toggle("catch_up_furnaces", defaults.catchUpFurnaces, () -> server.catchUpFurnaces, value -> server.catchUpFurnaces = value))
                .add(toggle("catch_up_babies", defaults.catchUpBabies, () -> server.catchUpBabies, value -> server.catchUpBabies = value))
                .add(toggle("catch_up_sheep_grazing", defaults.catchUpSheepGrazing, () -> server.catchUpSheepGrazing, value -> server.catchUpSheepGrazing = value));
    }

    /** A time in seconds as hours, minutes and seconds, leaving out the parts that are zero. */
    static Component formatSeconds(int seconds) {
        int hours = seconds / 3600;
        int minutes = seconds % 3600 / 60;
        int rest = seconds % 60;
        StringBuilder text = new StringBuilder();
        if (hours > 0) {
            text.append(hours).append(" h");
        }
        if (minutes > 0) {
            text.append(text.isEmpty() ? "" : " ").append(minutes).append(" min");
        }
        if (rest > 0 || text.isEmpty()) {
            text.append(text.isEmpty() ? "" : " ").append(rest).append(" s");
        }
        return Component.literal(text.toString());
    }

    interface BooleanGetter {
        boolean get();
    }

    static Setting toggle(String key, boolean defaultValue, BooleanGetter getter, Consumer<Boolean> setter) {
        return Setting.toggle(key, defaultValue, () -> getter.get() ? 1 : 0, value -> setter.accept(value != 0));
    }

    private static Setting levels(String key, int defaultValue, Supplier<Integer> getter, Consumer<Integer> setter) {
        return Setting.slider(key, defaultValue, 0, 39, 1, value -> Component.translatable("vanilla_plus_features.levels", value),
                getter::get, setter::accept);
    }

    /** A decimal setting on a slider, stored as a whole number of {@code step}s. */
    private static Setting decimal(String key, double defaultValue, double min, double max, double step,
                                   DoubleSupplier getter, DoubleConsumer setter) {
        int scale = (int) Math.round(1 / step);
        return Setting.slider(key, (int) Math.round(defaultValue * scale), (int) Math.round(min * scale),
                (int) Math.round(max * scale), 1, value -> Component.literal(formatDecimal(value / (double) scale)),
                () -> (int) Math.round(getter.getAsDouble() * scale), value -> setter.accept(value / (double) scale));
    }

    /** A share such as 0.085 on a slider that reads 8.5%, moving in steps of {@code stepPercent}. */
    private static Setting percent(String key, double defaultValue, double minPercent, double maxPercent, double stepPercent,
                                   DoubleSupplier getter, DoubleConsumer setter) {
        double unit = stepPercent / 100;
        return Setting.slider(key, (int) Math.round(defaultValue / unit), (int) Math.round(minPercent / stepPercent),
                (int) Math.round(maxPercent / stepPercent), 1, value -> Component.literal(formatDecimal(value * stepPercent) + "%"),
                () -> (int) Math.round(getter.getAsDouble() / unit), value -> setter.accept(value * unit));
    }

    private static String formatDecimal(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(Math.round(value * 100) / 100.0);
    }

    private static TextListSetting typeList(String key, String defaultValue, Supplier<String> getter, Consumer<String> setter) {
        return new TextListSetting(key, split(defaultValue), () -> split(getter.get()), values -> setter.accept(String.join(",", values)));
    }

    private static List<String> split(String commaSeparated) {
        return Arrays.stream(commaSeparated.split(",")).map(String::trim).filter(entry -> !entry.isEmpty()).toList();
    }

    /** Keeps the look choices in this mod's own client config file. */
    private record ConfigLook(ClientConfig config) implements LookPreferences {
        @Override
        public SettingsStyle style() {
            return config.style;
        }

        @Override
        public void setStyle(SettingsStyle style) {
            config.style = style;
            ClientConfig.save();
        }

        @Override
        public boolean light() {
            return config.lightMode;
        }

        @Override
        public void setLight(boolean light) {
            config.lightMode = light;
            ClientConfig.save();
        }

        @Override
        public Accent accent() {
            return config.accent;
        }

        @Override
        public void setAccent(Accent accent) {
            config.accent = accent;
            ClientConfig.save();
        }
    }
}
