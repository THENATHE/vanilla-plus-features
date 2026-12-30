package com.thenathe.vanillaplus.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.thenathe.vanillaplus.protection.config.ModConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Gameplay settings. The server owns them: they live in {@code config/vanilla_plus_features-server.json},
 * operators can edit them from the settings screen, and clients receive a copy to show.
 *
 * <p>Every feature starts enabled. Fields keep their names across versions because the JSON file and the
 * settings sync both use them; a file written by an older version fills its missing fields from the defaults.
 */
public final class ServerConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("vanilla_plus_features");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "vanilla_plus_features-server.json";
    private static ServerConfig current;

    /** A grave lasts between one minute and twelve hours before it despawns. */
    public static final int MIN_GRAVE_DESPAWN_TICKS = 20 * 60;
    public static final int MAX_GRAVE_DESPAWN_TICKS = 20 * 60 * 60 * 12;
    /** Catch-up: a chunk counts as lived in after 0 minutes to a day of players nearby, and catches up 1 to 10 days. */
    public static final int MAX_CATCH_UP_LIVED_IN_MINUTES = 24 * 60;
    public static final int MAX_CATCH_UP_DAYS = 10;
    public static final double MIN_CATCH_UP_BUDGET_MS = 0.05;
    public static final double MAX_CATCH_UP_BUDGET_MS = 5;

    /** Fast leaf decay waits between these many ticks (one tick up to ten seconds) before a cut-off leaf decays. */
    public static final int MIN_LEAF_DECAY_TICKS = 1;
    public static final int MAX_LEAF_DECAY_TICKS = 200;

    /** Tree felling limits: the largest tree, the most natural leaves asked for, and the strongest slowdown. */
    public static final int MAX_TREE_FELLING_LOGS = 2048;
    public static final int MAX_TREE_FELLING_MIN_LEAVES = 64;
    public static final double MAX_TREE_FELLING_SLOWDOWN = 10.0;

    /** A mob count can go up to three times vanilla's own for its category. */
    public static final int MAX_MOB_COUNT_FACTOR = 3;
    public static final int MIN_AFK_MINUTES = 1;
    public static final int MAX_AFK_MINUTES = 60;
    public static final int MAX_OUTPOST_KILLS = 1000;
    /** The counting radius around an outpost; 96 blocks keeps the search after each kill small. */
    public static final int MIN_OUTPOST_RADIUS = 16;
    public static final int MAX_OUTPOST_RADIUS = 96;

    /** The rule book comes back this many seconds after it is closed; the time limit goes up to an hour, 0 is none. */
    public static final int MAX_RULE_BOOK_REOPEN_SECONDS = 60;
    public static final int MAX_RULE_BOOK_TIMEOUT_MINUTES = 60;
    public static final int MAX_RULE_BOOK_LABEL_LENGTH = 40;
    public static final int MAX_RULE_BOOK_TEXT_LENGTH = 200;

    public int version = 1;

    // Drops into Shulker
    public boolean dropsIntoShulker = true;

    // Better Beacon Placement
    public boolean beaconPlacement = true;
    public int beaconMaximumLayers = 4;
    public boolean breakBeaconBase = true;
    public boolean dropReplacedBeaconBlocks = true;

    // Better Conduit Placement
    public boolean conduitPlacement = true;
    public int conduitPlacementDistance = 4;
    public boolean breakConduitFrame = true;
    public boolean dropReplacedConduitBlocks = true;
    public boolean clearCompletedConduit = true;

    // Grind Enchantments
    public boolean grindEnchantments = true;
    public boolean grindExtraction = true;
    public boolean grindTransfer = true;
    public boolean extractCurses = false;
    public boolean grindConsumeSource = false;
    public boolean grindOnlyFirst = false;
    public boolean grindCostInPoints = false;
    public double grindExtractionFactor = 0.3;
    public double grindExtractionOffset = 8.0;
    public double grindTransferNormalFactor = 3.0;
    public double grindTransferTreasureFactor = 8.0;
    public double grindTransferFactor = 0.5;
    public double grindTransferOffset = 0.5;

    // Netherite Instamine
    public boolean netheriteInstamine = true;
    public double instaminePickaxeSpeed = 30.0;
    public double instamineAxeSpeed = 10.0;

    // No Enderman Grief and Trident All Weather Channeling
    public boolean noEndermanGrief = true;
    public boolean allWeatherChanneling = true;

    // Swift Flight
    public boolean swiftFlight = true;
    public boolean swiftFlightBookLoot = true;

    // Transfer Pet Owner and the six animal calls
    public boolean transferPetOwner = true;
    public boolean callParrot = true;
    public boolean callNautilus = true;
    public boolean callHorse = true;
    public boolean callHappyGhast = true;
    public boolean callDog = true;
    public boolean callCat = true;
    public boolean callCrossDimensions = true;
    public boolean nautilusRequiresWater = true;
    public boolean callMountedPets = false;
    public boolean callOccupiedHappyGhasts = true;
    public boolean callUnownedHornsShared = true;
    public boolean mountCalledPets = false;
    public boolean preservePetLeashes = true;
    public String callHorseTypes = "horse,donkey,mule,llama,trader_llama,skeleton_horse,zombie_horse,camel,camel_husk";
    public String callNautilusTypes = "nautilus,zombie_nautilus";

    // Amethyst Curse Cleanser
    public boolean curseCleanser = true;

    // Repairs
    public boolean noRepairPenalty = true;
    public boolean diamondNetheriteRepair = true;
    public boolean penaltyReset = true;
    public int penaltyResetCost = 1;
    public boolean noAnvilLimit = true;

    // Feather Falling saves crops
    public boolean featherFallingSavesCrops = true;

    // Portable containers
    public boolean openShulkerBoxes = true;
    public boolean openEnderChests = true;
    public boolean nestedOpening = true;
    public boolean openHintLore = true;
    public boolean enderChestSelfDrop = true;
    public boolean openingSounds = true;
    public boolean openNowLore = true;
    public boolean openingCounts = true;
    public boolean openStations = false;

    // Turtle Shell Box. Switches the recipe by a load condition; changing it reloads the data packs.
    public boolean turtleShellBox = true;

    // Armored elytra
    public boolean armoredElytra = true;
    public int armoredElytraCost = 1;
    public boolean armoredElytraWings = true;
    public boolean armoredElytraIcons = true;
    public boolean importArmoredElytra = true;

    // Graves. The defaults are the Graves datapack's own (lullaby6, 3.0.0); despawning is counted in ticks as there.
    public boolean graves = true;
    public boolean graveDespawn = true;
    public int graveDespawnTicks = 100000;
    public boolean graveOwnerOnly = true;
    public boolean graveShowName = true;
    public boolean graveNameFromAfar = true;
    public boolean graveKeepsExperience = true;
    public boolean graveDeathMessage = true;
    public boolean graveCommands = true;
    public boolean graveEffects = true;
    public boolean graveAutoEquip = true;
    public boolean graveGlowing = false;
    public boolean graveGlowingItems = false;
    public boolean graveSneakDropsAtGrave = true;
    public boolean graveInsideBlocks = true;
    public boolean graveLavaProtection = true;
    public boolean graveWaterProtection = true;
    public boolean graveEndProtection = true;
    public boolean graveVoidProtection = true;

    // Unbreakable leads
    public boolean unbreakableLeads = true;
    public boolean leadsBringToHolder = true;
    public boolean leadsKeepOnFirework = true;

    // Chalk, merged from Vanilla Chalk (its config/vanilla_chalk.json is read once, see StandaloneSettings)
    public boolean chalk = true;
    public boolean chalkParticles = true;
    public boolean chalkGlowLight = true;
    public int chalkGlowLightLevel = 7;
    public boolean chalkWaterRemovesMarks = false;
    public int chalkViewDistance = 48;

    // Protection fields and sign shops, merged from Vanilla Friendly Protection and Shop. The two switches are
    // separate; everything else is that mod's own settings object, kept whole so field types and lists stay as
    // they were in config/preciousstones.json (read once, see StandaloneSettings).
    public boolean protection = true;
    public boolean shops = true;
    public ModConfig protectionSettings;

    // Hopper modules
    public boolean hopperModules = true;
    public boolean hopperModuleComparators = true;

    // More stonecutter recipes. The recipes are switched by load conditions; changing one reloads the data packs.
    public boolean stonecutterRecipes = true;
    public boolean stonecutterWood = true;
    public boolean stonecutterCopper = true;
    public boolean stonecutterStone = true;
    public boolean stonecutterStoneRecycling = true;
    public boolean stonecutterWoodRecycling = true;
    public boolean slabReassembly = true;

    // Fast leaf decay
    public boolean fastLeafDecay = true;
    public int leafDecayMinTicks = 2;
    public int leafDecayMaxTicks = 20;
    public boolean leafDecayParticles = true;
    public boolean leafDecaySound = false;
    public boolean leafDecaySameKind = false;

    // Tree felling. Each player chooses their own trigger; this is the choice of players who haven't made one.
    public boolean treeFelling = true;
    public String treeFellingDefaultTrigger = "unless_crouching";
    public int treeFellingMaxLogs = 256;
    public int treeFellingMinLeaves = 4;
    public boolean treeFellingSlowdown = true;
    public double treeFellingMaxSlowdown = 4.0;
    public boolean treeFellingDropsAtStump = true;
    public boolean treeFellingNetherFungi = true;
    public boolean treeFellingTrackPlacedLogs = true;

    // Villager inventories. The openers are item IDs; with none listed, an empty hand opens it.
    public boolean villagerInventories = true;
    public String villagerInventoryOpeners = "minecraft:stick";
    public boolean villagerInventoryEditable = true;
    public boolean villagerInventoryOperatorsOnly = false;
    public boolean villagerInventoryWanderingTraders = true;

    // Bulk trading
    public boolean bulkTrading = true;
    public boolean bulkTradeSkipDamageable = true;
    public boolean bulkTradeSkipUnstackable = false;
    public boolean bulkTradeExactPayment = true;
    public boolean bulkTradeStopOnPriceRise = true;
    public boolean bulkTradeStopOnLevelUp = false;
    public boolean bulkTradeHint = true;

    // Mob counts. The counts start at vanilla's own, so the defaults spawn exactly as vanilla does.
    public boolean mobCounts = true;
    public int monsterCount = 70;
    public int creatureCount = 10;
    public int ambientCount = 15;
    public int axolotlCount = 5;
    public int undergroundWaterCreatureCount = 5;
    public int waterCreatureCount = 5;
    public int waterAmbientCount = 20;
    public boolean perPlayerSpawning = false;
    public boolean spawnCeiling = true;
    public boolean afkPlayersShareless = true;
    public int afkMinutes = 5;

    // Clearable outposts
    public boolean clearableOutposts = true;
    public int outpostKillsNeeded = 100;
    public int outpostRadius = 64;
    public boolean outpostPlayerKillsOnly = true;
    public boolean outpostMessages = true;

    // Harder mobs: which spawns the four features below change besides natural spawning. All off by default, so
    // farms, trial chambers, raids and structures keep their vanilla balance.
    public boolean harderMobsFromSpawners = false;
    public boolean harderMobsFromSpawnEggs = false;
    public boolean harderMobsInRaids = false;
    public boolean harderMobsInStructures = false;

    // The four harder-mobs switches (gear, elites, scaling, packs) start off, so a server that updates never gets
    // harder mobs it didn't ask for.

    // Armoured and armed mobs. Chances are at Normal difficulty before the scaling factor. Tiers: 0 leather,
    // 1 copper, 2 gold, 3 chainmail, 4 iron, 5 diamond, 6 netherite (vanilla's order, with netherite added).
    public boolean mobGear = false;
    public double mobArmorChance = 0.15;
    public double mobWeaponChance = 0.1;
    public double mobTippedArrowChance = 0.1;
    public int mobGearCeiling = 5;
    public double mobGearEnchantChance = 0.25;
    public int mobGearEnchantLevel = 20;
    public double mobGearDropChance = 0.085;

    // Elite mobs
    public boolean eliteMobs = false;
    public double eliteChance = 0.04;
    public double eliteHealthMultiplier = 2.0;
    public double eliteDamageMultiplier = 1.5;
    public double eliteExperienceMultiplier = 3.0;
    public double eliteSize = 1.1;
    public boolean eliteParticles = true;
    public String eliteTypes = "zombie,husk,drowned,frostbite,zombie_villager,skeleton,stray,bogged,parched,wither_skeleton,"
            + "spider,cave_spider,creeper,enderman,witch,blaze,hoglin";

    // Difficulty that scales with distance from spawn, depth and the world's age
    public boolean mobScaling = false;
    public boolean mobScalingStats = true;
    public int mobScalingDistanceStart = 500;
    public double mobScalingDistanceBonus = 0.2;
    public double mobScalingDistanceCap = 1.0;
    public double mobScalingDepthBonus = 0.04;
    public double mobScalingDepthCap = 0.3;
    public double mobScalingAgeBonus = 0.1;
    public double mobScalingAgeCap = 0.5;

    // Packs with a leader
    public boolean mobPacks = false;
    public double mobPackChance = 0.03;
    public int mobPackSize = 3;
    public int mobPackLeaderBonus = 1;

    // Pet collars. With everyPetLeavesCollar off, only pets wearing a collar leave one when they die, as in 1.3.0.
    public boolean petCollars = true;
    public boolean everyPetLeavesCollar = true;

    // Healthier pets. The bonus is a share of the animal's own maximum health; overrides are "type=percent".
    public boolean healthierPets = true;
    public double petHealthBonus = 0.5;
    public String petHealthOverrides = "";
    public double petHealAmount = 1.0;
    public int petHealSeconds = 5;

    // Riding through leaves
    public boolean rideThroughLeaves = true;

    // Time keeps passing. Experimental in 1.3.0: its tick budget is not yet proven, so the master switch starts
    // off. The per-kind switches below keep their defaults and apply once it is switched on.
    public boolean catchUp = false;
    public int catchUpLivedInMinutes = 120;
    public int catchUpMaxDays = 3;
    public double catchUpBudgetMs = 0.5;
    public boolean catchUpCrops = true;
    public boolean catchUpStems = true;
    public boolean catchUpSaplings = true;
    public boolean catchUpSugarCane = true;
    public boolean catchUpCactus = true;
    public boolean catchUpBamboo = true;
    public boolean catchUpCocoa = true;
    public boolean catchUpSweetBerries = true;
    public boolean catchUpNetherWart = true;
    public boolean catchUpFurnaces = true;
    public boolean catchUpBabies = true;
    public boolean catchUpSheepGrazing = true;

    // Rule book. The book itself, who accepted it and the welcome items are world data, see RuleBookData. It starts
    // off, and does nothing until an operator has stored a book.
    public boolean ruleBook = false;
    public int ruleBookReopenSeconds = 3;
    public int ruleBookTimeoutMinutes = 0;
    public boolean ruleBookHoldStill = true;
    public boolean ruleBookBlockActions = true;
    public boolean ruleBookBlockCommands = true;
    public boolean ruleBookProtect = true;
    public boolean ruleBookNewBookAsksAgain = true;
    public boolean ruleBookOperatorsToo = false;
    public boolean ruleBookCopies = true;
    public boolean ruleBookWelcomeItems = false;
    public String ruleBookQuestion = "Do you accept these rules?";
    public String ruleBookAcceptLabel = "I accept";
    public String ruleBookDeclineLabel = "I decline";
    public String ruleBookDeclineMessage = "You need to accept the rules to play here.";
    public String ruleBookTimeoutMessage = "You didn't answer the rule book in time. Join again to read it.";

    public static ServerConfig get() {
        if (current == null) {
            current = load();
        }
        return current;
    }

    /** Uses {@code settings} without reading or writing the file, for unit tests, which run without Fabric Loader. */
    public static void useWithoutFile(ServerConfig settings) {
        current = settings.validated();
    }

    /** Replaces the live settings, for example after an operator saves the settings screen. */
    public static void replace(ServerConfig replacement) {
        current = replacement.validated();
        save();
    }

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    private static ServerConfig load() {
        Path file = file();
        if (Files.isRegularFile(file)) {
            try {
                String json = Files.readString(file);
                ServerConfig read = fromJson(json);
                if (read != null) {
                    if (StandaloneSettings.importMissing(read, json)) {
                        current = read;
                        save();
                    }
                    return read;
                }
            } catch (IOException | RuntimeException failure) {
                LOGGER.warn("Couldn't read {}; using the defaults for now and leaving the file untouched", file, failure);
                return new ServerConfig();
            }
        }
        ServerConfig defaults = new ServerConfig().validated();
        StandaloneSettings.importMissing(defaults, "{}");
        current = defaults;
        save();
        return defaults;
    }

    /** Reads the settings file again, for {@code /protect reload}; null if it is missing or can't be read. */
    public static ServerConfig readFile() {
        Path file = file();
        try {
            return fromJson(Files.readString(file));
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Couldn't read {}", file, failure);
            return null;
        }
    }

    public static void save() {
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            // Write beside the real file first so a crash mid-write can't leave it half written.
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(get()));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException failure) {
            LOGGER.warn("Couldn't save {}", file, failure);
        }
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    /** Parses settings from a file or a client and clamps every value; returns null for unreadable text. */
    public static ServerConfig fromJson(String json) {
        try {
            ServerConfig read = GSON.fromJson(json, ServerConfig.class);
            return read == null ? null : read.validated();
        } catch (JsonParseException invalid) {
            return null;
        }
    }

    /**
     * A copy with the settings a client sent; null for unreadable text. A client with an older version of the mod leaves out
     * those it doesn't know, and they stay as they are here.
     */
    public ServerConfig changedBy(String json) {
        try {
            if (!(JsonParser.parseString(json) instanceof JsonObject sent)) {
                return null;
            }
            JsonObject merged = GSON.toJsonTree(this).getAsJsonObject();
            sent.entrySet().forEach(setting -> merged.add(setting.getKey(), setting.getValue()));
            return fromJson(merged.toString());
        } catch (JsonParseException invalid) {
            return null;
        }
    }

    public ServerConfig copy() {
        return fromJson(toJson());
    }

    /** Keeps every number inside its documented range and fills in fields an older file lacked. */
    public ServerConfig validated() {
        ServerConfig defaults = new ServerConfig();
        beaconMaximumLayers = Math.clamp(beaconMaximumLayers, 1, 4);
        conduitPlacementDistance = Math.clamp(conduitPlacementDistance, 0, 64);
        grindExtractionFactor = clamp(grindExtractionFactor, 0, 100, defaults.grindExtractionFactor);
        grindExtractionOffset = clamp(grindExtractionOffset, 0, 1000, defaults.grindExtractionOffset);
        grindTransferNormalFactor = clamp(grindTransferNormalFactor, 0, 100, defaults.grindTransferNormalFactor);
        grindTransferTreasureFactor = clamp(grindTransferTreasureFactor, 0, 100, defaults.grindTransferTreasureFactor);
        grindTransferFactor = clamp(grindTransferFactor, 0, 100, defaults.grindTransferFactor);
        grindTransferOffset = clamp(grindTransferOffset, 0, 1000, defaults.grindTransferOffset);
        instaminePickaxeSpeed = clamp(instaminePickaxeSpeed, 0, 1024, defaults.instaminePickaxeSpeed);
        instamineAxeSpeed = clamp(instamineAxeSpeed, 0, 1024, defaults.instamineAxeSpeed);
        penaltyResetCost = Math.clamp(penaltyResetCost, 0, 39);
        armoredElytraCost = Math.clamp(armoredElytraCost, 0, 39);
        graveDespawnTicks = Math.clamp(graveDespawnTicks, MIN_GRAVE_DESPAWN_TICKS, MAX_GRAVE_DESPAWN_TICKS);
        chalkGlowLightLevel = Math.clamp(chalkGlowLightLevel, 1, 15);
        chalkViewDistance = Math.clamp(chalkViewDistance, 8, 512);
        if (protectionSettings == null) {
            protectionSettings = ModConfig.defaults();
        }
        catchUpLivedInMinutes = Math.clamp(catchUpLivedInMinutes, 0, MAX_CATCH_UP_LIVED_IN_MINUTES);
        catchUpMaxDays = Math.clamp(catchUpMaxDays, 1, MAX_CATCH_UP_DAYS);
        catchUpBudgetMs = clamp(catchUpBudgetMs, MIN_CATCH_UP_BUDGET_MS, MAX_CATCH_UP_BUDGET_MS, defaults.catchUpBudgetMs);
        if (callHorseTypes == null) {
            callHorseTypes = defaults.callHorseTypes;
        }
        if (callNautilusTypes == null) {
            callNautilusTypes = defaults.callNautilusTypes;
        }
        leafDecayMinTicks = Math.clamp(leafDecayMinTicks, MIN_LEAF_DECAY_TICKS, MAX_LEAF_DECAY_TICKS);
        leafDecayMaxTicks = Math.clamp(leafDecayMaxTicks, leafDecayMinTicks, MAX_LEAF_DECAY_TICKS);
        if (treeFellingDefaultTrigger == null) {
            treeFellingDefaultTrigger = defaults.treeFellingDefaultTrigger;
        }
        treeFellingMaxLogs = Math.clamp(treeFellingMaxLogs, 1, MAX_TREE_FELLING_LOGS);
        treeFellingMinLeaves = Math.clamp(treeFellingMinLeaves, 0, MAX_TREE_FELLING_MIN_LEAVES);
        treeFellingMaxSlowdown = clamp(treeFellingMaxSlowdown, 1, MAX_TREE_FELLING_SLOWDOWN, defaults.treeFellingMaxSlowdown);
        if (villagerInventoryOpeners == null) {
            villagerInventoryOpeners = defaults.villagerInventoryOpeners;
        }
        monsterCount = Math.clamp(monsterCount, 0, defaults.monsterCount * MAX_MOB_COUNT_FACTOR);
        creatureCount = Math.clamp(creatureCount, 0, defaults.creatureCount * MAX_MOB_COUNT_FACTOR);
        ambientCount = Math.clamp(ambientCount, 0, defaults.ambientCount * MAX_MOB_COUNT_FACTOR);
        axolotlCount = Math.clamp(axolotlCount, 0, defaults.axolotlCount * MAX_MOB_COUNT_FACTOR);
        undergroundWaterCreatureCount = Math.clamp(undergroundWaterCreatureCount, 0, defaults.undergroundWaterCreatureCount * MAX_MOB_COUNT_FACTOR);
        waterCreatureCount = Math.clamp(waterCreatureCount, 0, defaults.waterCreatureCount * MAX_MOB_COUNT_FACTOR);
        waterAmbientCount = Math.clamp(waterAmbientCount, 0, defaults.waterAmbientCount * MAX_MOB_COUNT_FACTOR);
        afkMinutes = Math.clamp(afkMinutes, MIN_AFK_MINUTES, MAX_AFK_MINUTES);
        outpostKillsNeeded = Math.clamp(outpostKillsNeeded, 1, MAX_OUTPOST_KILLS);
        outpostRadius = Math.clamp(outpostRadius, MIN_OUTPOST_RADIUS, MAX_OUTPOST_RADIUS);
        validateHarderMobs(defaults);
        validatePetCare(defaults);
        validateRuleBook(defaults);
        version = defaults.version;
        return this;
    }

    private void validateHarderMobs(ServerConfig defaults) {
        mobArmorChance = clamp(mobArmorChance, 0, 1, defaults.mobArmorChance);
        mobWeaponChance = clamp(mobWeaponChance, 0, 1, defaults.mobWeaponChance);
        mobTippedArrowChance = clamp(mobTippedArrowChance, 0, 1, defaults.mobTippedArrowChance);
        mobGearCeiling = Math.clamp(mobGearCeiling, 0, 6);
        mobGearEnchantChance = clamp(mobGearEnchantChance, 0, 1, defaults.mobGearEnchantChance);
        mobGearEnchantLevel = Math.clamp(mobGearEnchantLevel, 5, 30);
        mobGearDropChance = clamp(mobGearDropChance, 0, 1, defaults.mobGearDropChance);
        eliteChance = clamp(eliteChance, 0, 1, defaults.eliteChance);
        eliteHealthMultiplier = clamp(eliteHealthMultiplier, 1, 10, defaults.eliteHealthMultiplier);
        eliteDamageMultiplier = clamp(eliteDamageMultiplier, 1, 10, defaults.eliteDamageMultiplier);
        eliteExperienceMultiplier = clamp(eliteExperienceMultiplier, 1, 20, defaults.eliteExperienceMultiplier);
        eliteSize = clamp(eliteSize, 1, 1.5, defaults.eliteSize);
        if (eliteTypes == null) {
            eliteTypes = defaults.eliteTypes;
        }
        mobScalingDistanceStart = Math.clamp(mobScalingDistanceStart, 0, 100_000);
        mobScalingDistanceBonus = clamp(mobScalingDistanceBonus, 0, 10, defaults.mobScalingDistanceBonus);
        mobScalingDistanceCap = clamp(mobScalingDistanceCap, 0, 10, defaults.mobScalingDistanceCap);
        mobScalingDepthBonus = clamp(mobScalingDepthBonus, 0, 10, defaults.mobScalingDepthBonus);
        mobScalingDepthCap = clamp(mobScalingDepthCap, 0, 10, defaults.mobScalingDepthCap);
        mobScalingAgeBonus = clamp(mobScalingAgeBonus, 0, 10, defaults.mobScalingAgeBonus);
        mobScalingAgeCap = clamp(mobScalingAgeCap, 0, 10, defaults.mobScalingAgeCap);
        mobPackChance = clamp(mobPackChance, 0, 1, defaults.mobPackChance);
        mobPackSize = Math.clamp(mobPackSize, 1, 8);
        mobPackLeaderBonus = Math.clamp(mobPackLeaderBonus, 1, 3);
    }

    private void validatePetCare(ServerConfig defaults) {
        petHealthBonus = clamp(petHealthBonus, 0, 10, defaults.petHealthBonus);
        if (petHealthOverrides == null) {
            petHealthOverrides = defaults.petHealthOverrides;
        }
        petHealAmount = clamp(petHealAmount, 0, 20, defaults.petHealAmount);
        petHealSeconds = Math.clamp(petHealSeconds, 1, 600);
    }

    private void validateRuleBook(ServerConfig defaults) {
        ruleBookReopenSeconds = Math.clamp(ruleBookReopenSeconds, 1, MAX_RULE_BOOK_REOPEN_SECONDS);
        ruleBookTimeoutMinutes = Math.clamp(ruleBookTimeoutMinutes, 0, MAX_RULE_BOOK_TIMEOUT_MINUTES);
        ruleBookQuestion = text(ruleBookQuestion, MAX_RULE_BOOK_TEXT_LENGTH, defaults.ruleBookQuestion);
        ruleBookAcceptLabel = text(ruleBookAcceptLabel, MAX_RULE_BOOK_LABEL_LENGTH, defaults.ruleBookAcceptLabel);
        ruleBookDeclineLabel = text(ruleBookDeclineLabel, MAX_RULE_BOOK_LABEL_LENGTH, defaults.ruleBookDeclineLabel);
        ruleBookDeclineMessage = text(ruleBookDeclineMessage, MAX_RULE_BOOK_TEXT_LENGTH, defaults.ruleBookDeclineMessage);
        ruleBookTimeoutMessage = text(ruleBookTimeoutMessage, MAX_RULE_BOOK_TEXT_LENGTH, defaults.ruleBookTimeoutMessage);
    }

    /** Text shown to players: never blank, or there would be nothing to click or read. */
    private static String text(String value, int maxLength, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }
}
