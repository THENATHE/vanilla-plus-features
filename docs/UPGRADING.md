# Upgrading to 1.3.0+26.4

Vanilla+ Features 1.3.0 takes in two mods that are now retired: Vanilla Chalk and Vanilla Friendly Protection and
Shop. It also adds new features of its own (see [New features and their defaults](#new-features-and-their-defaults)).
This page lists everything each of the retired mods, and Vanilla+ Features 1.1.1, stored, and what 1.3.0 does with it.
Nothing is renamed: every ID, namespace, saved-data key, permission node, command and resource pack path stays as it
was, so there is no conversion step and nothing for an older version to miss. The one change is where settings live;
those are read once from the old files, which are left exactly as they were.

## From 1.3.3+26.4 to 1.4.0+26.4

Replace the JAR. Everything 1.3.3 stored loads unchanged, and nothing it stored is renamed or converted. The resource pack
changed (it now draws the Turtle Shell Box), so a server that offers it serves 1.4.0's
`vanilla-plus-features-resources-1.4.0+26.4.zip` and updates `resource-pack-sha1`.

New settings, added to the settings file at their defaults the next time the settings are saved:

- `turtleShellBox` ("Turtle Shell Box") starts **on** for an updating server too, so the recipe is there from the first start.
  Switch it off to take the recipe away; boxes already made stay what they are.
- `openingCounts` ("Count as a real opening") starts **on** too. From the first start, a box or ender chest opened from the
  inventory counts in the statistics, and sculk sensors and wardens notice it. Switch it off to keep 1.3.3's way.
- `openStations` ("Open crafting blocks in hand") starts off.
- `ruleBook` and the other `ruleBook...` keys start off, and the rule book does nothing until a book is stored.
- On the client, `keepPointer` ("Keep the mouse pointer in place") starts on.

New things that are stored, all under this mod's own names:

- saved data `vanilla_plus_features:rule_book` (the book, who accepted it and the welcome items), written only once the rule
  book is used;
- a Turtle Shell Box is the game's green shulker box with ordinary data on the item: custom data
  `vanilla_plus_features:turtle_shell_box`, an item name and a custom model data string. A placed one keeps them in its
  block entity. Without the mod it stays a green shulker box with everything in it.

Clients with an older version of the mod can still join; they don't know the new settings and leave them as they are on the
server.

## From 1.3.2+26.4 to 1.3.3+26.4

Replace the JAR; the resource pack stays the same and nothing stored changes. Two settings are new and start on for an
updating server too: `noAnvilLimit` ("Anvils are never too expensive") and `featherFallingSavesCrops` ("Feather Falling saves
crops"). Switch them off on the settings screen, under "Repairs and enchanting", to keep vanilla's limit of 39 levels and
vanilla's trampling. The settings file gets the new keys the next time the settings are saved; until then both are on as
their defaults. Beside Temper 0.4.0 or newer both are left to Temper, and their saved values are kept.

Swift Flight is left to such a Temper too, whose enchantment Swiftness replaces it. Temper turns `swift_flight:swift_flight`
into Swiftness of the same level on what players carry, on the screen they have open and on animals. The enchantment stays
registered, so items nobody has touched yet keep it, as do all of them while Swiftness is switched off in Temper; it does
nothing there, and no new ones turn up. Without
Temper, or beside an older one, Swift Flight is as it was.

Clients with an older version of the mod can still join. Their anvil says "Too Expensive!" from 40 levels on, as without the
mod, with the price in the item's description, and taking the item works. If an operator saves the settings screen on such a
client, the settings it doesn't know stay as they are on the server; servers before 1.3.3 put them back to their defaults.

## From 1.3.1+26.4 to 1.3.2+26.4

Replace the JAR; the resource pack stays the same and nothing stored changes. If Temper 0.3.0 or newer is installed
too, Temper's settings decide from now on about lifting curses, clearing the repair cost with netherite scrap and repairs,
and Grind Enchantments is off. The settings for these here do nothing while it is installed; their saved values are kept.

## From 1.3.0+26.4 to 1.3.1+26.4

Replace the JAR; the resource pack stays the same. Everything 1.3.0 stored loads unchanged: the settings file, pets
waiting to come back (`vanilla_plus_features:pet_collars`), collars lying in the world or carried, and pets wearing a
collar. One setting is new, `everyPetLeavesCollar` ("Every tamed pet leaves a collar"). It starts on for an updating
server too, so from the first start every tamed pet leaves a collar when it dies, not only pets wearing one; switch
it off on the settings screen to keep 1.3.0's way. The settings file gets the new key the next time the settings
are saved; until then it is on as its default. Everything below is about updating to 1.3.0 from older releases.

## Steps for a server

1. Stop the server and back up the world and the `config` folder.
2. Remove `vanilla-chalk-*.jar` and `vanilla-friendly-protection-and-shop-*.jar` from `mods`, and replace the old
   Vanilla+ Features JAR with 1.3.0. Fabric refuses to start with either standalone mod beside 1.3.0.
3. Start the server. On the first start, the log says which old settings files were imported. A world that had
   Vanilla Chalk also logs `Missing data pack vanilla_chalk` once, followed by `Found new data pack
   vanilla_plus_features, loading it automatically`: the chalk recipes now come with Vanilla+ Features' own data
   pack, so nothing is missing.
4. If players get a server resource pack, serve 1.3.0's `vanilla-plus-features-resources-1.3.0+26.4.zip`, which
   has chalk in it, and update `resource-pack-sha1`. See below for servers that still send the old chalk pack.

Downgrading is not supported.

## Vanilla Chalk 1.0.1+26.3 (and the unreleased 1.1.0+26.4 port)

| What was stored | Where | In 1.3.0 |
| --- | --- | --- |
| Chalk items | `minecraft:flower_banner_pattern` with data components: `minecraft:item_model` `vanilla_chalk:<color>_chalk` or `vanilla_chalk:<color>_glow_chalk`, `minecraft:item_name` `item.vanilla_chalk.<color>_chalk`, `minecraft:custom_data` `{vanilla_chalk: {color, glow}}`, 64 durability, stack size 1, no banner pattern | Same item, same components; loads unchanged |
| Marks | Chunk data attachment `vanilla_chalk:marks` (position, face, color, glow, orientation 0 to 8, lit) | Same attachment ID and codec |
| Glow mark light | A vanilla `minecraft:light` block in the mark's space | Unchanged (vanilla block) |
| Recipes | `vanilla_chalk:<color>_chalk`, `vanilla_chalk:<color>_glow_chalk` (32) and `vanilla_chalk:chalk_conversion`, in the mod data pack `vanilla_chalk` | Same IDs; recipe serializer `vanilla_chalk:chalk_conversion` kept; now in the mod data pack `vanilla_plus_features`, which the world enables by itself |
| Settings | `config/vanilla_chalk.json`: `emitParticles`, `glowMarksEmitLight`, `glowLightLevel`, `waterRemovesMarks`, `markViewDistance` | Imported once into `config/vanilla_plus_features-server.json` as `chalkParticles`, `chalkGlowLight`, `chalkGlowLightLevel`, `chalkWaterRemovesMarks`, `chalkViewDistance`. The old file is read, never changed, and no longer used afterwards |
| Command | `/chalk give <targets> <color> [glow] [count]`, permission level 2 | Same |
| Resource pack | `assets/vanilla_chalk/` (item definitions, models, textures, `lang/en_us.json`) | Same paths and files, now inside Vanilla+ Features' pack and JAR |
| Original Chalk worlds | `chalk:` mark blocks and items, converted as they load | Still converted, even with the chalk switch off |

Displays for marks are packet-only and never saved, so there is nothing of them to carry over.

**The old chalk pack.** Its files are the same as the chalk files in Vanilla+ Features' pack, path for path. A
server that keeps sending the Vanilla Chalk pack instead of 1.3.0's pack shows chalk correctly but not the armored
elytra wings or the gravestone; a player who has both packs sees no conflict. The merged "Vanilla+ Features with
Vanilla Chalk" pack released before 1.3.0 is no longer needed.

## Vanilla Friendly Protection and Shop 0.5.3+26.3

| What was stored | Where | In 1.3.0 |
| --- | --- | --- |
| Claims, shops, locks, clusters, placement preferences, owned blocks | `<world>/data/protection-shop.sqlite`: tables `claims`, `shops`, `placement_disabled`, `owned_blocks`; application ID `0x56505348`, schema version 1 | Same file, opened unchanged |
| Older test metadata | `preciousstones-fields.json`, `preciousstones-shops.json` in the world's data | Left untouched and not imported, as in 0.5.x |
| Settings | `config/preciousstones.json`, config version 5 (older versions migrated on load) | Imported once into `protectionSettings` in `config/vanilla_plus_features-server.json`, the same JSON layout. Older layouts are brought up to date as 0.5.3 did, the `[PreciousStones]` prefix still becomes `[Protection] `, and the old file is read, never changed, and no longer used afterwards. `preciousstones.v<N>.backup.json` files are no longer written |
| Issued stones | Item custom data key `preciousstones_field` | Same |
| Permission nodes | `preciousstones.create`, `preciousstones.command.use`, `preciousstones.bypass`, `preciousstones.admin`, and any `requiredPermission` a field type names | Same nodes and defaults |
| Commands | `/protect` (alias `/protection`) and `/shop`, with every subcommand | Same |
| Help dialogs | Custom click IDs `preciousstones:help/...` | Same |
| Shop sign colors | Vanilla sign text | Unchanged (vanilla data) |
| Resource pack | None | None needed |

## Vanilla+ Features 1.1.1+26.3 (and 1.2.0+26.4)

| What was stored | Where | In 1.3.0 |
| --- | --- | --- |
| Server settings | `config/vanilla_plus_features-server.json` | Same file and keys. New keys are added at their defaults: `chalk...`, `protection`, `shops`, `protectionSettings`, and the new features' keys (`hopperModule...`, `stonecutter...`, `slabReassembly`, `fastLeafDecay` and `leafDecay...`, `treeFelling...`, `villagerInventor...`, `bulkTrad...`, `mobCounts` and the `...Count` keys, `perPlayerSpawning`, `spawnCeiling`, `afk...`, `clearableOutposts` and `outpost...`, `harderMobs...`, `mob...` and `elite...`, `petCollars`, `healthierPets` and `pet...`, `openingSounds`, `openNowLore`, `openingCounts`, `openStations`, `rideThroughLeaves`, `catchUp...`) |
| Client settings | `config/vanilla_plus_features-client.json` | Same file and keys; the new client-only features' keys are added at their defaults (on) |
| Graves | Saved data `vanilla_plus_features:graves` | Unchanged |
| Armored chestplates, pet horns, Swift Flight | Item components, custom data `vpp_pet_call`, saved data `vpp_mod_suite:called_pets`, enchantment `swift_flight:swift_flight` | Unchanged |
| Resource pack | `assets/vanilla_plus_features/`, `assets/minecraft/` (wing trims, mossy stone brick wall blockstate) | Unchanged, plus `assets/vanilla_chalk/`, the pet collar and hopper module models, and `minecraft:items/name_tag.json`, `globe_banner_pattern.json` and `bordure_indented_banner_pattern.json`. The pack keeps its ID, so a player's pack order and choice carry over |
| Open protocol | Version 1 | Unchanged; the mod's own client also has new payloads of its own (`villager_screen`, `opened_item`, `ride_leaves_hello`, `ride_leaves`), see `docs/PROTOCOL.md` |

## Where the settings come from on the first start

When `config/vanilla_plus_features-server.json` has no `chalk` key yet, chalk's settings are taken from
`config/vanilla_chalk.json` if it exists, and start at Vanilla Chalk's defaults if not. Likewise, when it has no
`protectionSettings` key, those are taken from `config/preciousstones.json` if it exists. Either way the file is
written once with the result, and from then on the old files are ignored, so later edits to them change nothing.
An old file that can't be read is logged and left alone, and that feature starts with its defaults.

The new switches (`chalk`, `protection`, `shops`) start on, like most features (see below). A server that updates from
Vanilla+ Features alone therefore gets chalk recipes and protection claims (sneak-place a diamond block) unless it
switches them off.

## New features and their defaults

Everything the new features save is new, under this mod's own names, so nothing older is read or changed:

- saved data `vanilla_plus_features:pet_collars` (pets waiting to come back), `vanilla_plus_features:clearable_outposts`
  (outpost progress) and `vanilla_plus_features:catch_up` (Time keeps passing's clock, which counts slept nights);
- chunk attachment `vanilla_plus_features:placed_logs` (logs players placed, which tree felling leaves alone) and player
  attachment `vanilla_plus_features:tree_felling_trigger` (each player's choice);
- chunk attachment `vanilla_plus_features:catch_up_clock` and the same key in an animal's saved data: when that chunk
  or animal last ticked, for Time keeps passing. Only lived-in chunks, and animals that tick, get one, and only while
  the feature is on; the game ignores it without the mod;
- on items and mobs, ordinary vanilla data: custom model data on hopper modules and pet collars, and attribute
  modifiers `vanilla_plus_features:elite_*`, `scaled_*` and `healthier_pet`.

Most new features start on, like the rest of the mod: hopper modules, the stonecutter recipes, fast leaf decay, tree
felling (unless crouching), villager inventories, bulk trading, mob counts at vanilla's own numbers, clearable
outposts, pet collars, healthier pets, opening sounds, "Open now", riding through leaves and every client-only
feature. Those that change the game's balance start off, so an updating server doesn't get them unasked: per-player
spawning, and the four harder-mobs features (armoured and armed mobs, elite mobs, growing difficulty, packs with a
leader). Mobs already in the world are never changed by switching harder mobs on later.

Time keeps passing also starts off, for a different reason: it is experimental in 1.3.0. Its cost per tick isn't
proven yet (on a busy test machine single steps were seen far over its 0.5 ms budget, cause not settled). Its switches
for each kind start on, so switching the main switch on brings back everything it catches up. Chunks and animals
start counting the first time they tick with it on, so switching it on never grows a burst from before.
