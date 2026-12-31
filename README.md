# Vanilla+ Features

A Fabric mod for Minecraft 26.4 that adds a set of quality-of-life features, all of them usable by players with an unmodded client. It needs only Fabric API.

- Every feature starts enabled, except those that change the game's balance: the four harder-mobs features and per-player spawning start off. Time keeps passing, which is experimental in this release, starts off too.
- Every feature has its own on/off switch, and most have settings of their own.
- Version **1.4.1+26.4**, mod ID `vanilla_plus_features`, by THENATHE.

Since 1.3.0 it also contains **chalk** (formerly the Vanilla Chalk mod) and **protection fields, shops and chest locks** (formerly Vanilla Friendly Protection and Shop). Both standalone mods are retired and marked incompatible, so remove their JARs (`vanilla-chalk-*.jar` and `vanilla-friendly-protection-and-shop-*.jar`) before installing this; their worlds, items and settings carry over. See [docs/UPGRADING.md](docs/UPGRADING.md).

Much of it began as native features of the Vanilla++ suite (`vpp_mod_suite`) and was rebuilt here as a standalone mod without Fzzy Config or Polymer. The two are marked incompatible, so remove Vanilla++ before installing this. Saved items and world data carry over; see [Data from Vanilla++](#data-from-vanilla). Elytras joined by the Armored Elytra mod carry over too; see [Switching from Armored Elytra](#switching-from-armored-elytra).

## Installing

| Where | What you get |
|---|---|
| **Server only** | Everything that runs on the server, for every player, including players with no mods at all. |
| **Client only** | Everything, in singleplayer and on LAN worlds you host. On a server without the mod, the mod does nothing there. |
| **Both** | The server features, plus the client extras below. |

- **Download** the mod JAR, and the resource pack ZIP for players without the mod, from this repository's Releases page.
- **Requirements:** Minecraft 26.4, Fabric Loader 0.20.1 or newer, Java 25 or newer, and Fabric API 0.169.2+26.4 or newer. For Minecraft 26.3, use 1.1.1+26.3.
- **Optional:** [Mod Menu](https://modrinth.com/mod/modmenu) adds a settings button to the mods list. Mod Menu had no release for 26.4 when this version was made (2026-12-08), so that button is untested on 26.4; the key binding below always works.
- **Resource pack:** the armored-elytra wings and item icons, the gravestone, chalk and its marks, the pet collar, the hopper modules and the Turtle Shell Box need the resource pack.
  - The mod enables its bundled copy automatically on clients that have the mod.
  - Players without the mod can install the release's `vanilla-plus-features-resources-*.zip` as a normal resource pack. It adds files under the `vanilla_plus_features` and `vanilla_chalk` namespaces and a few outside them, so it can be merged with other packs:
    - blank wing trims (`minecraft:textures/trims/entity/wings/`, which vanilla doesn't have; they keep trimmed chestplates' wings from showing the missing texture);
    - the mossy stone brick wall's blockstate (`minecraft:blockstates/mossy_stone_brick_wall.json`), which draws the gravestone. Every other state of that wall draws exactly as in vanilla. A pack that also replaces that file decides which one wins by its order in the pack list.
    - the name tag's item definition (`minecraft:items/name_tag.json`), which draws a pet collar for name tags marked as one and the plain name tag for every other. The same order rule applies.
    - the globe and bordure indented banner patterns' item definitions (`minecraft:items/globe_banner_pattern.json` and `bordure_indented_banner_pattern.json`), which draw the hopper modules and every other banner pattern as vanilla does. The same order rule applies.
    - the green shulker box's item definition (`minecraft:items/green_shulker_box.json`), which draws a turtle's shell for boxes marked as a Turtle Shell Box and the plain green box for every other. The same order rule applies.
  - A server can offer the pack to every player: put the ZIP somewhere players can download it, then set `resource-pack=<its URL>` and `resource-pack-sha1=<its SHA-1>` in `server.properties`. The release notes list the SHA-1; the ZIP is built the same way every time, so the SHA-1 only changes when the pack does.

**Client extras** (only when the mod is also on the client; never required):
- Closing a box or ender chest you opened from your inventory screen takes you back to the inventory instead of the game.
- Right-click a shulker box or ender chest in the creative inventory to open it.
- All 32 chalks in the creative menu's Tools & Utilities tab, after the brush, while chalk is switched on.
- Shulker boxes and ender chests show "Right-click to open" in their tooltip. Players without the mod see the same line, added by the server only to the copy of the item sent to their screen; it is never saved on the item.
- A box or ender chest opened from an item gets a **Close button** below its screen (or beside it in a short window), and the item itself is **greyed out** in its slot. Both are only looks: Close does exactly what Escape does. Players without the mod see an "Open now" line on that item instead.
- These work on any server, with or without the mod there, and each has its own switch on the "On this computer" page:
  - **Roomier advancements.** The advancements window grows with the game window instead of staying 252 by 140, keeping a margin for the tabs. Hovering an advancement with several parts (every food, every biome) lists each part, ticked when done, beside the usual box; long lists turn pages every four seconds.
  - **Compact bars.** Past ten hearts, health folds into coloured layers over one row instead of stacking rows, and past twenty points armour does the same; a small "×2" shows the layer. Absorption keeps its own row above the hearts. Armour toughness gets its own bar above the food bar when you have any. The layer colour can be blue (the default), purple, green, orange or white, all told apart with red-green colour blindness. Poisoned, withered and frozen hearts keep their own looks.
  - **Riding keeps your bars.** On a mount your food bar stays and the mount's hearts sit above it; the experience bar stays too and gives way to the jump bar only while you charge a jump. Not in creative, where there are no bars.
  - **Roomier stonecutter.** The recipe panel grows from four to as many as nine columns when the window is wide enough. Putting an item back in picks the recipe you last used for it, and vanilla's Repeat Recipe key (R by default) moves one more of the input from your inventory, or a whole stack with Shift.

## Every switch at a glance

Each feature can be switched off on its settings page. Everything is on by default except what is marked **off**.

| Settings page | Switches |
|---|---|
| Containers | Open shulker boxes in hand, Open ender chests in hand, Open boxes inside boxes, Show the hint to vanilla players, Mark the open box for vanilla players, Opening sounds, Pickups fill offhand box, Ender chests drop themselves, Hopper modules, Count as a real opening, Open crafting blocks in hand (**off**), Turtle Shell Box |
| Repairs and enchanting | Free repairs keep the cost, Diamonds repair netherite, Netherite scrap clears the cost, Anvils are never too expensive, Feather Falling saves crops, Armored elytra, Import from Armored Elytra, Amethyst lifts curses, Grind enchantments |
| Building and mining | Build beacon bases, Build conduit frames, Netherite instamine, More stonecutter recipes, Fast leaf decay, Tree felling |
| Mobs and pets | Endermen leave blocks alone, Channeling in any weather, Swift Flight, Give pets away, Call parrots, nautiluses, horses, happy ghasts, dogs and cats (one switch each), Unbreakable leads, Ride through leaves, Pet collars, Every tamed pet leaves a collar, Healthier pets |
| Graves | Graves |
| Villagers and trading | Villager inventories, Bulk trading |
| Spawning | Mob counts, Per-player spawning (**off**), Clearable outposts |
| Harder mobs | Armoured and armed mobs (**off**), Elite mobs (**off**), Difficulty that grows (**off**), Packs with a leader (**off**) |
| Chalk | Chalk |
| Protection and shops | Protection fields, Shops and chest locks |
| Time keeps passing | Time keeps passing (**off**, experimental; see [its section](#time-keeps-passing)) |
| Rule book | Rule book (**off**), A new book asks everyone again, Operators too (**off**), Copies to keep, Give items on accepting (**off**) |
| On this computer | The client extras above, each on; they only exist with the mod on your client |

## Features

### Opening containers from your inventory

**Shulker boxes** open without being placed. Ways to open one:
- Right-click in the air while holding it. Right-clicking a block still places it, as before.
- Right-click it in a slot with nothing on the cursor. This works in your inventory (in any screen), in your ender chest, and in other storage such as a chest, barrel, hopper or dispenser.
- `/shulker` opens the box in your main hand, or else in your offhand.

**Ender chest items** of your own work the same way and open your ender chest:
- Right-click one in your inventory or ender chest, or hold one and right-click in the air.
- Ender chests still stack. Right-clicking a stack of them opens your ender chest instead of picking up half the stack; that is the accepted trade-off.
- An ender chest item lying in someone else's chest keeps its normal right-click.

**Going back.** Closing a box returns you to the screen it was opened from:
- the chest, barrel or shulker box it sat in;
- your ender chest screen, for a box stored in your ender chest;
- another opened box, for an ender chest carried inside that box.

Server-opened screens can be reopened that way. The server can't open a player's own inventory screen, so closing a box opened from your inventory returns players without the mod to the game.

**Nested opening (for [Hotkey Wheel](docs/PROTOCOL.md)).** Hotkey Wheel can open:
- shulker boxes stored in your ender chest;
- ender chests carried inside bundles or shulker boxes.

Shulker boxes stay out of bundles, as in vanilla. Your ender chest's contents are reachable only while you carry an ender chest item somewhere in your inventory.

**Sounds.** Opening and closing a box or ender chest from an item plays the placed block's sounds, at its volume, where you stand, so nearby players hear it too. Moving from an opened box into an ender chest inside it, and back, stays quiet. Switchable ("Opening sounds").

**"Open now".** For players without the mod, the box or ender chest they have open says "Open now" in its slot, while it is open in its own screen. Like the hint line it is only added to the copy sent to their screen and is never saved. Players with the mod see the greyed-out item instead. Switchable.

**The pointer stays put.** Opening a box or ender chest from a chest, or from another box, keeps the mouse pointer where it was instead of moving it to the middle of the screen. With the mod on your client it also stays put on the way back ("Keep the mouse pointer in place", on the "On this computer" page).

**Openings count.** Opening a box or ender chest from an item adds to the game's own statistics and can be heard by sculk sensors, as a placed one would. Piglins don't mind. Going back to a box you came from doesn't count again. Switchable ("Count as a real opening").

**Crafting stations from the inventory ("Open crafting blocks in hand", off by default).** Right-click a crafting table, stonecutter, smithing table, loom, cartography table or grindstone in your inventory to use it without placing it.
- It works in your inventory, in your ender chest, inside a box of your own you have opened, and by right-clicking in the air while holding one. In a chest or other storage the right-click keeps its normal meaning.
- A stack opens without being used up or split.
- Anything left inside comes back to you when the screen closes, when you disconnect and when you die, or drops at your feet if there is no room.
- Anvils and enchanting tables are left out: an item can't wear down, and an enchanting table needs its bookshelves.
- Opening one from the creative inventory needs the mod on your client.
- Beside [Temper](https://github.com/THENATHE/temper), a grindstone, smithing table or stonecutter opened from its item does everything the placed one does: lifting curses, clearing costs, salvaging, pinnacle and gilded upgrades, at the same prices.
- To free armor held on by Curse of Binding beside Temper 0.4.0 or newer, hold a grindstone in one hand and an amethyst shard in the other and right-click in the air. Each shard frees one piece, from the head down. Sneak to open the grindstone instead.

**Ender chests drop themselves** when mined without Silk Touch, instead of eight obsidian. Switchable.

**Duplication protections** apply to every way of opening, including nested ones:
- **Locked slots.** The opened item's slot, and every slot holding an item it sits in, is locked. Clicks, number-key swaps, Q, the offhand key, double-click collecting and shift-clicking into it all do nothing.
- **Saved at once.** Every change is written into the real item immediately. Every item around it is rebuilt too, since bundle contents can't be edited in place.
- **Checked before every click.** Before each click the server checks that the opened item and each item around it are still the same stacks in the same places. If anything changed, the click is dropped, nothing is lost, and the screen closes.
- **Closing.** The screen also closes on death, a dimension change, disconnecting, switching to spectator, the feature being switched off, and the chest it sits in being broken, emptied by a hopper or changed by another player.
- **Never a box in a box.**
- **Locked and loot boxes.** Locked boxes need their key in either hand. A box with unopened chest loot fills itself the first time it is opened.
- **Limits.** Open requests are limited to five per second per player, and paths to four levels deep.

### Turtle Shell Box

A shulker box you can make before reaching the End: a chest or a barrel and two turtle scutes, anywhere in the crafting grid. Trapped and copper chests don't count.
- **It is a shulker box.** 27 slots, keeps its contents when broken, opens from your inventory, and works with hoppers, dispensers and everything else that takes shulker boxes. Underneath it is a green shulker box with a mark, so players without the mod can craft and use it too.
- **Dyeing and washing** don't work on it, so it can't be turned into an ordinary shulker box. An ordinary green box never becomes one either.
- **Looks.** With the resource pack the item is a turtle's shell. With the mod on your client, placed boxes are too. Without them it is a green shulker box called "Turtle Shell Box".
- **Switching it off** removes the recipe. Boxes already made keep working, with everything in them.
- It isn't in the creative menu; craft it, as with pet collars and hopper modules.
- Beside [Joinery](https://github.com/THENATHE/joinery), a Turtle Shell Box and scaffolding make a building frame like any shulker box does. The frame is an ordinary one and can't be turned back into a box.

### Hopper modules

Two craftable items that go in an ordinary hopper. Everything runs on the server, so players without the mod use them too.
- **Pull Module** (gold ingot, redstone dust and paper, shapeless, makes two). In slot 3 it picks up items lying on the block above the hopper, as a hopper minecart does, so a hopper under a solid block still collects what lands on it.
- **Filter Module** (two gold nuggets, redstone dust and string, shapeless). In slot 4 it lets in only items matching the one in slot 5, the filter item. Matching items go into slots 1 and 2, and slot 3 too when there is no Pull Module there.
  - **Matching** is by item and by the filter item's own data: enchantments, potion contents, a custom name, dye and armor trims. Damage is ignored, so a worn sword matches a new one.
  - **The filter item** is set by hand: only a player puts it in slot 5, it never stacks past one, and nothing automated takes it out. With a Filter Module in place and slot 5 empty, the hopper takes nothing in until a filter item is set.
- **Slots.** A module only goes in its own slot, whether placed, shift-clicked or moved by hoppers, droppers or other automation; the server refuses anything else and sends the screen again to players without the mod. Modules and the filter item never leave by automation: hoppers below, minecarts and droppers leave them alone, and players take them out by hand. A slot without its module is an ordinary slot.
- **Breaking a hopper** drops everything in it, modules and filter item included.
- **Comparators** reading a hopper with modules leave out the module slots and the filter item ("Comparators skip module slots", on by default), so a filter hopper with nothing passing reads 0. Off: every slot counts, as in vanilla.
- **Hopper minecarts** carry modules like any other item; modules do nothing in them.
- **Unaffected hoppers.** A hopper with no module in it runs vanilla's code, or Lithium's if Lithium is installed. The hooks are a few narrow checks on which slot may take or give an item, and a hopper holding modules pushes items with its own copy of vanilla's push that skips the locked slots. Redstone, update order and Alternate Current are untouched.
- **Other mods.** Tested beside Lithium 0.27.0 and Alternate Current 1.9.0, each alone and together: every hopper set-up gave the same item counts as without them.
- **Without the resource pack** the modules are a globe and a bordure indented banner pattern, with a glint, their own name and a description of what they do. The patterns are taken off them, so they can't be used in a loom. The resource pack draws them as modules.
- **Switching it off** turns modules into plain items: hoppers treat them and the filter item like anything else. Nothing is deleted, and switching it back on brings the modules back where they are. The module recipes are left out too; switching reloads the data packs.

### Repairs and enchanting

**Beside [Temper](https://github.com/THENATHE/temper) 0.3.0 or newer** netherite scrap, amethyst and repairs go by Temper's
settings, and enchantments can't be moved to books in the grindstone. From Temper 0.4.0 on, the anvil's price limit and
Feather Falling on farmland are Temper's too, which leaves the armored elytra parts below. See
[Compatibility](#compatibility-and-protocol).

**Anvil and grindstone order.** Each block checks its inputs in this order and uses the first match:

| Grindstone inputs | Result |
|---|---|
| An armored chestplate alone | The elytra comes off: you take the chestplate, and the elytra goes to your inventory (dropped if full), exactly as it went in. No disenchanting, no experience. |
| An item and netherite scrap (either slot) | The item's repair cost goes back to 0. Enchantments stay. Free, no experience. |
| A cursed item and an amethyst shard (either slot) | Curse of Binding and Curse of Vanishing are removed; you get one echo shard. No experience. |
| An enchanted item and a book | The enchantments move onto the book and the item comes back (Grind Enchantments). Costs levels. |
| An enchanted book and a book | One enchantment moves across (Grind Enchantments). Costs levels. |
| Anything else | Vanilla. Merging two items is refused when the lower one is an armored chestplate, since its elytra would be lost. |

| Anvil inputs | Result |
|---|---|
| A chestplate (left) and an elytra (right) | The elytra is attached. Default cost 1 level. |
| An item and netherite scrap | The repair cost goes back to 0. Default cost 1 level. |
| A netherite item and diamonds | Repairs like netherite ingots, the same amount per diamond. |
| Anything else | Vanilla, under the no-penalty rule below. An armored chestplate on the right is refused, since its elytra would be lost. |

**Armored elytra.** A chestplate on the left of an anvil and an elytra on the right become one chestplate you can fly with.
- **Flight.** Flight uses vanilla's `glider` component, so players without the mod can fly too.
- **Durability.** It works like an elytra's, but on the chestplate: 1 point per second of flight, Unbreaking and Mending of the chestplate apply, and gliding stops at the last point instead of breaking it.
- **Looks.** The chestplate shows elytra wings for leather (dyed or not), chainmail, copper, iron, gold, diamond and netherite. Armor trims still show.
  - Players without the resource pack see neither wings nor chestplate. An operator can turn the wings off; the chestplates then look plain to everyone.
  - Chestplates from other mods fly but keep their own look.
- **Icon.** In the inventory, in the hand, in item frames and on the ground, the chestplate shows the elytra's wings behind it, for the same seven materials, dyed leather and every vanilla trim material included.
  - An unknown icon draws as the magenta and black missing texture, so the icon is only used where every player has the assets: in singleplayer, on LAN worlds and on servers that require their resource pack (`require-resource-pack=true`). Elsewhere the chestplate keeps its plain icon.
  - "Icons with the elytra behind" switches it off, for servers whose required pack is a different one. Switching the wings off switches the icon off too.
  - A chestplate with an icon of its own (from a datapack, say) keeps that icon.
- **Taking it apart.** The chestplate alone in a grindstone gives both back, with the chestplate's original components restored.
- **Upgrading.** A diamond armored chestplate upgraded to netherite in a smithing table stays armored, shows the netherite wings and icon at once, and comes apart as a netherite chestplate.

**Repair rules.**
- **No penalty for repairs.** Repairing with material, or combining two of the same item without gaining or raising any enchantment, no longer raises the item's repair cost.
- **Diamonds for netherite.** Anything that repairs with netherite ingots also accepts diamonds, at the same amount per item.
- **Penalty reset.** An item and netherite scrap reset its repair cost to 0, keeping its enchantments.
  - In an anvil it costs levels (default 1).
  - In a grindstone it is free.

- **Anvils are never too expensive.** Vanilla gives nothing once the price reaches 40 levels and says "Too Expensive!".
  Here the price is whatever it comes to, and whoever has the levels pays it in full.
  - The price is worked out as in vanilla, so it still grows with every earlier anvil use.
  - Renaming alone still never costs more than 39 levels, and a whole stack still can't be enchanted at once.
  - With the mod on your client the price shows in the usual place, green or red. A long price takes the place of the word
    "Inventory".
  - Without the mod, or with a version of it before 1.3.3, the screen says "Too Expensive!" from 40 levels on, but the
    result is in its slot with "Enchantment Cost: N" in its description. Take it if you have the levels; exactly that
    price is charged. The line is only on screen, not on the item.
  - Above 32,767 levels a client without the mod shows nothing or a wrong number in the price's place. The description has
    the right one.
  - Switched off, vanilla's limit is back.
- **Feather Falling saves crops.** Landing on farmland in boots with Feather Falling, at any level, doesn't trample it.
  This goes for whoever wears them, mobs included. Farmland still dries out, and without such boots it tramples as before.

**Grind Enchantments costs.**
- **Gear onto a book** costs `ceil(sum of the moved enchantments' minimum power × 0.3 + 8)` levels.
- **Book onto a book** costs `ceil(level × (8 for treasure, 3 otherwise) × 0.5 + 0.5)` levels.
- Every factor can be changed, the price can be charged in points instead of levels, and curses, first-only extraction and using up the item are switches.
- The result slot shows the price in the item's lore. The book you take has no extra lore.

### Building and mining

- **Better beacon placement.** Use iron, gold, emerald, diamond or netherite blocks on a beacon to build its base.
  - Crouch to place as much of the held stack as fits.
  - Breaking the beacon can also break the base, and blocks the base replaces can drop. Both are switches.
  - Containers and protected blocks are never replaced.
- **Better conduit placement.**
  - Use a conduit underwater to place it in front of you.
  - Use prismarine blocks on a conduit to build its frame; crouch for a whole stack.
  - A finished frame can flood its inside with water, except where water would evaporate.
- **Netherite instamine.** A netherite pickaxe or axe with Efficiency V, while you have Haste II or more, gets a temporary mining-speed modifier so harder blocks break almost at once.
- **Drops into Shulker.** Items you pick up go into a shulker box in your offhand first. Not while that box is open on screen.

### More stonecutter recipes

The stonecutter makes the wood, copper and stone shapes vanilla only crafts, and takes them apart again. Every recipe is an ordinary data-pack recipe under `data/vanilla_plus_features/recipe/stonecutter/`, so data packs can override or remove any of them.
- **Wood.** Planks cut into everything their wood set crafts from planks: stairs one for one, two slabs, fences, gates, doors, trapdoors, signs, buttons, pressure plates and the rest, priced at the crafting price rounded down. Logs and stems cut into four planks (bamboo blocks into two, as crafting gives) and into the same items at that many planks' worth, and into wood one for one. No chests or barrels: they would come out cheaper than vanilla's recipe.
- **Copper.** Copper blocks of every weathering stage, waxed or not, cut into that stage's doors, trapdoors, bars, chains and lightning rods.
- **Stone.** The few shapes vanilla's stonecutter still leaves out: stone buttons from stone, and polished blackstone buttons from blackstone and polished blackstone. Stone pressure plates are left out, since they would halve vanilla's price.
- **Recycling.** Wooden items cut back into planks, or into sticks when they are worth less than a plank. Stone stairs, slabs, walls and the rest cut back into their base block. Recycling only happens in the stonecutter.
- **Putting slabs back together.** Two matching slabs side by side on a crafting table make the full block, for every slab vanilla doesn't already have a recipe for.
- **Nothing is gained.** The recipes are made at build time by `src/recipegen` from 26.4's own recipes and a small rules file (`src/recipegen/rules.json`), never copied from another pack. The build fails if any loop of cutting, crafting and smelting (vanilla's and ours together) could give back more than went in, or if recycling could turn cobblestone into stone without the furnace. The report of every recipe, the routes vanilla already has and the routes left out is written to `build/reports/stonecutter-recipes.txt`.
- **Not covered:** boats and rafts (they cost more than a log's planks), chest boats, hanging signs and a warped fungus on a stick (they need something other than wood), and bamboo fence gates, trapdoors and signs (more than a bamboo block's two planks).
- **Settings.** One switch for the feature and one for each group: wood, copper, stone, recycled stone, recycled wood, and slabs put back together. Changing one reloads the data packs, as `/reload` does.

### Fast leaf decay

Leaves cut off from every log decay within a second or so instead of over minutes.
- **Timing.** Each leaf waits a random 2 to 20 ticks (both ends are settings), so a canopy falls apart gradually rather than all at once. The game's own scheduled block ticks do it: nothing is stored in chunks, and decay carries on if a chunk unloads and loads again.
- **Looks and sounds.** Break particles, on by default; a break sound, off by default.
- **Same kind only** (off by default): leaves of another kind of tree no longer keep a leaf alive, so a canopy tangled with a neighbour's still clears when its own tree goes.
- Leaves players placed never decay, as in vanilla. Drops are vanilla's.

### Tree felling

Chopping a tree's log with an axe brings the whole tree down, log by log, through the game's normal block breaking.
- **Each player chooses** when it happens: "Unless crouching" (the default), "When crouching" or "Off". `/treefelling` shows the choice and `/treefelling unless_crouching`, `when_crouching` or `off` changes it; no permission is needed. Players with the mod also have it on the settings screen's "On this computer" page. The choice is saved on the server with the player and kept after death.
- **What counts as a tree.** Logs connected to the chopped one, at its height and above, with at least four natural leaves touching them (a setting) and at most 256 logs (a setting, 1 to 2,048). A bigger tree loses only the chopped log and says so. Huge crimson and warped fungi count too, with their wart blocks and shroomlights (a setting).
- **Builds are left alone.** Logs players placed are remembered (a small record in the chunk) and are never felled. A log that touches anything built, such as planks, glass or a placed log, isn't felled either, and nor are leaves players placed. So a log cabin, or a tree with a treehouse on it, loses only the log that was chopped.
- **The axe.** Each log costs the axe as much as chopping it by hand, Unbreaking included. An axe that would break before the tree is down breaks only the one log and says so. If the axe breaks during felling, felling stops.
- **Bigger trees take longer.** While you look at a tree, chopping it takes a tenth longer for every log past the first, up to four times as long (a setting).
- **Drops** all land at the stump (a setting; off, each log drops where it was). The leaves of a felled tree decay quickly whether or not fast leaf decay is on.
- **Protection.** Every log is checked through one place, `FellingProtection.mayBreak`, which honours spawn protection and adventure mode; a block the player may not break stops the felling before anything breaks. Creative and spectator players never fell.
- **Switching it off** stops felling at once. Placed logs stop being recorded while it is off, and the records made so far stay.

### Mobs and pets

- **No Enderman grief.** Endermen can't pick up blocks. The `mobGriefing` rule is not touched.
- **Trident All Weather Channeling.** A Channeling trident's hit calls lightning in any weather, even indoors.
- **Swift Flight.** A happy-ghast harness enchantment.
  - Its three levels add 40, 60 and 80 percent flying speed.
  - It is found as books in End City chests (8 percent), and on books and newly crafted harnesses in the enchanting table.
  - The ID is `swift_flight:swift_flight`.
  - Beside Temper 0.4.0 or newer, Temper's Swiftness replaces it: it isn't offered, found or listed in the creative
    inventory any more. Temper turns it into Swiftness of the same level on what you carry, on the screen you have open
    and on your animals. With Swiftness switched off in Temper, items keep Swift Flight and it does nothing.
- **Transfer Pet Owner.** Write a player's name on the first page of a book and quill, then crouch and look at your pet for a second.
- **Riding through leaves.** A horse, donkey, mule, camel, pig, strider, happy ghast, nautilus or other tagged mount (`vanilla_plus_features:rides_through_leaves`) steered by a player **with the mod on their client** walks straight through leaves, and the camera no longer catches on them. Leaves under its feet still hold it up. Players without the mod can always join; their mounts bump into leaves as in vanilla, with no rubber-banding. The client says it has the feature with a small hello message when it joins (see [docs/PROTOCOL.md](docs/PROTOCOL.md)). Switchable on the server, on by default.
- **Call your parrot, nautilus, horse, happy ghast, dog or cat.** Each kind can be switched on or off.
  - **Bind.** Name the animal, hold an ordinary goat horn, and crouch while looking at it for four seconds.
  - **Call.** Blow the horn to call it, even from unloaded chunks the mod tracks and, by default, from other dimensions.
  - **Reset.** Crouch and look straight up for two seconds.
  - **Ownership.** You can only bind animals you own, plus ownerless happy ghasts and certain mounts. Those horns can be shared. Riders who aren't you or your teammates block a call.

### Pet collars and healthier pets

- **Pet collars.** When a tamed pet dies, for any reason, it leaves a collar where it fell. Use the collar on a charged respawn anchor in the Nether: it spends one charge and the pet comes back beside the anchor at full health. A tamed pet is any animal with an owner: wolves, cats, parrots and nautiluses once tamed, and horses, donkeys, mules, llamas and camels, their undead kinds included, once tamed by a player. Wild and ownerless animals never leave collars; that includes happy ghasts and the skeleton horses of a skeleton trap, which come tame but belong to nobody.
  - **Every pet, or only collared ones.** "Every tamed pet leaves a collar" is on by default, so a pet needs nothing put on it. Switched off, only a pet wearing a crafted collar leaves one, as in 1.3.0: craft it from string over two leather and a metal nugget and use it on a tamed animal of yours. A worn collar works either way, so a pet wearing one stays covered if the setting is switched off later, and a pet that wore one leaves exactly one collar.
  - **What comes back.** The pet exactly as it was: its name, owner, armour, saddle, chest and what it carried, and the colour of a wolf's or cat's collar. Its death drops none of that, and no loot or experience, so nothing can be copied by bringing it back. A lead it wore drops as usual.
  - **The collar** remembers the pet's name, where it fell and its collar colour. It can't burn and never despawns where it lies. Anyone can carry and use it; the pet still belongs to its owner.
  - **Only in the Nether.** Respawn anchors work only there, so an anchor elsewhere refuses the collar and doesn't explode.
  - **Taking one off.** Crouch and use shears on your collared pet; the collar comes back to you. A pet that comes back is as it was: wearing a collar only if it wore one before.
  - **Owner away.** If the owner is offline, they are told where their pet fell when they next join. A pet that falls into the void leaves no collar on the ground: it goes to its owner's inventory, then or when they next join.
  - **Lost a collar?** `/collar list` shows your pets waiting to come back, with numbers; `/collar replace <number>` gives you a new collar, and the old one stops working.
  - **No pet lost or doubled.** The pet itself is kept in the server's saved data, with the game's data version, not in the item. Bringing it back removes that record before the pet appears, so a copied, duplicated or replaced collar can't bring a pet back twice. One death leaves one collar and one message. If a pet still waiting dies again (only possible if something copied it), the newer death replaces the older and only the newest collar works. A pet that can't be read is kept as it is and logged for an operator.
  - **Players without the mod** see the collar as a name tag called "Pet Collar" without the resource pack, and as a collar in its pet's colour with it. Switching pet collars off stops collars working and removes the recipe (the data packs reload); every pet then dies as usual, a collared one drops a plain collar, and pets already waiting keep waiting.
- **Healthier pets.** Tamed animals get half as much maximum health again, and heal half a heart every 5 seconds while nothing has hurt them for 5 seconds. One setting covers every pet; "Extra health by kind" sets single kinds apart (`wolf=100`, `parrot=200`). The extra health is a vanilla attribute modifier; switching the feature off takes it away again.

### Unbreakable leads

Leads no longer snap. Recreates Kim-Lan's [Strong Leads](https://modrinth.com/mod/strong-leads) natively, written from its description.

- **Brought along.** When an animal gets too far from whoever holds its lead (12 blocks, 16 for happy ghasts), it is moved to a safe spot beside them instead of the lead breaking: inside the world, out of lava and fire, and not stuck in blocks. It stands on something or swims; a flying animal, or one whose holder is in the air, may hang beside them, as long as there is ground below. If there is no safe spot yet, the lead holds and the next tick tries again.
- **Players, knots and boats.** It works for a player walking, gliding or flying, for a lead tied to a fence, for every animal on a lead at once, for happy ghasts, and for leashed boats, which vanilla 26.3 also snaps at 12 blocks.
- **Falling.** An animal on a lead takes no fall damage while it hangs above its holder or both are in the air, as one carried by a happy ghast, so one pulled off a ledge after its holder lands unhurt.
- **Boosting.** Using a firework rocket while gliding no longer cuts the leads you hold (vanilla has done that since 1.21.6).
- **Left to vanilla:** an animal or boat someone is riding (the rider is in control), the holder dying or leaving the dimension, shears, unleashing by hand, and the animal dying. The lead drops or stays exactly as in vanilla, so no lead is ever made or lost.
- **Pet calls.** A horn still calls a pet leashed to the caller, which arrives still on its lead. A pet tied to a fence is still refused ("Release its leash first").
- **Settings.** "Unbreakable leads" switches both parts off; "Bring to the holder" and "Keep leads when boosting" switch each one.

### Graves

When a player dies, their items and experience go into a grave where they died instead of onto the ground. It recreates lullaby6's [Graves](https://modrinth.com/datapack/ly-graves) datapack natively, with the same options and defaults, but it needs no gamerule: the mod takes the items as they are about to drop, so with `keepInventory` on there is nothing to keep and no grave is made.

- **What goes in.** Everything the player carried: the inventory, armor, the offhand, the item on the cursor and the crafting grid. Items with Curse of Vanishing vanish first, as in vanilla. Every item is saved exactly as it was, so armored chestplates, shulker boxes, bundles and anything else keep all their data.
- **Experience.** All of it, not vanilla's capped share, and the owner gets all of it back. With "Keep experience" off, experience drops as orbs as usual.
- **Death message.** Chat tells the player where the grave is: "Your items are in a grave at X Y Z in the Overworld."
- **The name** of the owner floats above the grave ("Here lies Steve"). It can be switched off, or made readable only from right next to the grave.
- **Taking it back.** Right-click the grave, or mine it. Only the owner and operators can; anyone else is told whose grave it is, and mining is refused before it starts. "Only the owner" off lets anyone open it.
  - Armor and the offhand item go straight back on where those slots are empty ("Put armor back on").
  - Other items go back to the slot they came from when it is empty, then into the inventory; anything that doesn't fit drops at the player's feet.
  - Crouching while opening drops the items on the grave's spot instead ("Crouch to drop at the grave"). Armor still goes back on.
  - Souls, a cloud and a sound mark the opening ("Sounds and particles").
- **Despawning.** After 100,000 ticks of server time (about 83 minutes, the datapack's default), a grave opens by itself and drops its items and experience on the spot. A grave nobody is near waits until its chunk is loaded again, so its items never drop into an unloaded chunk. The time can be set from 1 minute to 12 hours, and despawning can be switched off, which pauses every grave's timer.
- **Where graves go**, as the datapack does it:
  - a grave made in mid-air settles on the first block below, except in the End, where it stays put so it can't fall into the void ("Settle on the ground");
  - in water it sinks to the bottom and is waterlogged; in lava it rises to the surface;
  - dying below the world still makes a grave: a few blocks above the bottom in the Overworld and the Nether, and at Y=1 in the End ("Save from the void"). With that off, the items are lost, as in vanilla;
  - a grave is a block, so it can't share a spot with another block. Dying inside blocks puts it in the nearest free spot ("Stay close in solid blocks"), or straight up out of them with that setting off. If there is nowhere at all, the player's items drop as usual.
- **Glowing.** Optional outlines for graves and for the items a grave drops, both off by default.
- **Opting out.** `/grave optout` makes a player's items drop as usual; `/grave optin` undoes it. The datapack's `graves.player.no_grave` tag is honored too, so players who had it keep their choice.
- **Commands.** No permission needed:
  - `/grave` or `/grave help`: the list of commands;
  - `/grave last`: where your newest grave is;
  - `/grave nearest`: your nearest grave in this dimension;
  - `/grave list`: all your graves, by dimension.
  "Player commands" off refuses the last three, as the datapack's "Triggers" option does. Operators (level 2) also have:
  - `/grave admin list`: every grave, with its owner and contents;
  - `/grave admin loot nearest` (or `... nearest ground`): drop the nearest grave's contents where it is; `/grave admin loot nearest inventory`: put them in your own inventory;
  - `/grave admin loot all`: open every grave where it is;
  - `/grave admin clear nearest` and `/grave admin clear all`: delete graves **and what they hold**;
  - `/grave admin tp nearest`: teleport to the nearest grave;
  - `/grave admin reset`: every grave setting back to its default.
- **Switching Graves off** stops new graves. Graves already made stay, keep their protection and can still be opened.

**The grave block.** A grave is a mossy stone brick wall with one low arm and no post. Vanilla never makes that state: a wall's own shape logic always raises a post on a lone arm, and no 26.3 or 26.4 structure or worldgen feature uses mossy stone brick walls at all. So the resource pack can draw exactly those states as a gravestone, facing the way the player faced, without changing any wall a player built. The block is only a marker: the items and experience are kept in the server's saved data, keyed by dimension and position, never in the block.
- **Without the resource pack** a grave looks like one short arm of mossy stone brick wall. It has the arm's real hitbox, so it can be targeted, right-clicked and mined the same way, and the name above it still shows.
- **The name and outline** are display entities the server sends only in packets. They are never added to the world, so they are never saved, never match entity selectors and can't be left behind when a grave goes.
- **Protection.** Nothing but opening it changes a grave: not other players, explosions, pistons, flowing water or lava, buckets, withers, `/setblock` or `/fill`, or other mods' block changes. A block placed or broken next to it never reshapes it; the server sends the grave again to any client that predicted a change, and a client with the mod doesn't predict one at all.
- **No duplication.** Opening a grave removes its saved record first, in the same server tick, before anything is handed out. Clicking twice, mining and clicking at once, two players at once, a chunk unloading and a restart can't hand out the same contents twice.
- **Upgrades.** Grave items are saved with the game's data version and upgraded when a later Minecraft version opens them. A grave whose items can't be read stays exactly as it is, logged for an operator, instead of being lost.

### Villager inventories

Crouch and use a villager with a stick to see the eight slots of food and seeds it carries.
- **Without the mod** on your game, the inventory opens in vanilla's one-row chest screen. **With the mod**, it opens in this mod's own screen: the villager beside a status panel, and its eight slots in a row below. Both work on the same server menu.
- **The ninth slot** is a glass pane that says whether the villager has enough food to breed: green when it does (12 food points, counting what it has eaten and what it carries), orange when it needs more or is resting after breeding, grey for babies. Its lines give the food points and the trading experience. It can't be taken or covered.
- **Taking and giving.** Anything can be taken out. Only what the villager would pick up by itself can be put in: food, and what its profession asks for (a farmer's seeds and bone meal, for example). Wandering traders open too ("Wandering traders too"), but take nothing, as they never pick anything up. "Take and give items" off makes the screen look-only.
- **The opener.** "Opener items" lists the items that open it, `minecraft:stick` by default. With none listed, crouching with an empty hand opens it. An ID that names no item opens nothing.
- **Who.** Everyone, or only operators ("Operators only").
- **No duplication or loss.** The screen shows the villager's real slots, never a copy, so two players looking at once see the same items. When the villager dies, converts, unloads or moves away, the screen closes and any click in between is refused. Vanilla villagers don't drop what they carry when they die; that is unchanged.

### Bulk trading

Shift-click a trade's result to keep making that trade.
- **What vanilla already does.** Shift-clicking a result in vanilla repeats the trade while the payment slots still hold enough. The mod adds the rest: it refills the payment slots from your inventory between trades, the way selecting the trade does, and keeps going until you run out of payment, the villager runs out of stock, or the price rises.
- **Same as by hand.** Every trade is made by vanilla's own code, one after the other, so stock, prices, the villager's experience and level, experience orbs, statistics and advancements come out exactly as if you had clicked each one.
- **Never loses items.** It stops before a result that wouldn't fit whole into your inventory. (Vanilla takes the payment and drops the part that doesn't fit.)
- **Settings.** Tools and armor ("Not for tools and armor", on) and, optionally, every unstackable result keep vanilla's shift-click. "Exact payment only" (on) refills only with items identical to those already in the slot. "Stop if the price rises" is on, "Stop when the villager levels up" off.
- **The hint.** Players without the mod see a line on the result, "Shift-click to trade until it runs out" ("Hint on the result"). It is only on the copy shown in the trade screen, never on the item you get.

### Mob counts and per-player spawning

- **Counts.** How many mobs of each category may be around: monsters, animals, bats, axolotls, underground water creatures, water creatures and fish. Each goes from 0, which switches the category off (for animals, also the ones placed when new chunks generate), to three times vanilla's number. The defaults are vanilla's, so spawning is unchanged until you change something.
- **How vanilla counts.** Vanilla already keeps a count per player: a chunk spawns while any player within 128 blocks has fewer than the count of that category's mobs near them. On top of that it has one total per dimension, which counts every mob in loaded chunks, near players or not. Mobs piled up in a farm or in chunks that stay loaded far away use up everyone's share.
- **Per-player spawning** (off by default) replaces only that dimension total with a ceiling that counts mobs near players: the count times the players who get a share. So one player's farm no longer stops mobs spawning around everyone else, while the total near players stays bounded.
- **AFK players** ("No share for AFK players", after 5 minutes without input by default) add nothing to the ceiling. They still see mobs around them within the shares of the others, and a dimension with players in it always gets at least one share.
- **`/vpf mobcounts`** (operators, while mob counts are on) lists each category: the mobs near you against the count, and the dimension total against vanilla's cap or the ceiling.

### Clearable outposts

Pillager outposts stop gathering pillagers once players have defeated enough of them there (100 by default).
- **What counts.** Pillagers killed by a player within 64 blocks of an outpost's area. Raiders in a raid and pillagers on patrol are passing by and don't count. "Player kills only" off counts every death.
- **Cleared.** A cleared outpost's whole area spawns no monsters naturally at all, so no other mob takes over. Players nearby hear a sound and read a line in chat; progress shows above the hotbar ("Progress messages").
- **Coming back** only by an operator: `/vpf outposts reset nearest`. Also `/vpf outposts nearest`, `/vpf outposts list` and `/vpf outposts clear nearest`. The `/vpf outposts` commands exist only while the feature is on.
- **Not touched.** Patrols, raids, pillagers already alive and the outpost's blocks. Patrol captains still drop ominous bottles and banners, so clearing outposts doesn't use up the only source of either; only outposts' own captains stop. Trial chamber vaults keep their ominous bottles too.
- **Switching it off** lets cleared outposts spawn pillagers again. Their progress is kept and comes back when it is switched on.

### Harder mobs

Four features that make hostile mobs harder, each with its own switch and settings on the Harder mobs page. They act once, as a mob first appears; mobs already in the world never change, and with every switch off mobs spawn exactly as in vanilla. All four start off, so a server that updates gets no harder mobs until an operator switches them on. Everything they give a mob is ordinary vanilla data on it (equipment, attribute modifiers, effects, tags), so it stays with the mob through saving and needs nothing on the client.

- **Which mobs.** Mobs that spawn naturally, including those placed when a chunk is first made. Spawners and trial spawners, spawn eggs (by hand or dispenser), raids and patrols, and a structure's own mobs (fortress blazes and wither skeletons, witch huts, ocean monuments, pillager outposts and the like) each have a switch, all off. Commands, conversions (a drowned from a zombie), zombie reinforcements and jockey riders are never changed.
- **The game's difficulty.** Peaceful has no hostile mobs. On Easy every chance and bonus is halved, on Normal they are as set, and on Hard they are half again.
- **Armoured and armed mobs.** Zombies and skeletons of every kind more often wear armour (15%) and carry a better weapon (10%): a sword or axe for zombies and wither skeletons, an enchanted bow for skeletons. Plain skeletons sometimes carry arrows of Slowness, Weakness or Poison (10%). Armour starts at the same types vanilla uses and can step up to the best gear set (diamond by default, netherite at most); each piece may be enchanted, at up to level 20, from vanilla's own list of enchantments for mob gear. Pieces drop at vanilla's 8.5% when a player kills the mob, so players aren't flooded with armour; that can be raised. Anything vanilla already gave the mob stays.
- **Elite mobs.** Like vanilla's leader zombies, but for more kinds (zombies of every kind, skeletons of every kind, spiders, creepers, endermen, witches, blazes, hoglins; the list is a setting). 4% of mobs spawn as elites, with twice the health, half again the damage (an elite creeper's blast grows instead; an elite skeleton's arrows hit harder) and three times the experience. Players without the mod can tell them apart: they are 10% bigger, where there is room, and give off a faint swirl.
- **Difficulty that grows.** Mobs get harder further from the world spawn (20% for every 1,000 blocks beyond 500, up to 100%; a Nether block counts eight), deeper below sea level (4% for every 16 blocks, up to 30%, only where there is a sky) and as the world ages (10% for every 100 in-game days, up to 50%). That raises every chance above and the best gear's likelihood and, with "Tougher with it", the health and damage of every hostile mob, even one that gets nothing else. Operators can type `/vpf difficulty` to see the numbers where they stand.
- **Packs with a leader.** 3% of naturally spawned mobs come as an elite leader with up to three more of their kind. The followers count towards the usual limits on mobs around players and are never placed near a player. While the leader lives, followers within 16 blocks have Strength and Speed. When it dies they lose them, are weakened for 30 seconds and slowed for 10, and forget whom they were chasing. The aura is checked once a second; `/vpf difficulty` shows what it has cost on average.

### Chalk

Draw arrows and crosses on blocks in sixteen colors, with glow chalk for dark places. Formerly the Vanilla Chalk mod; the full guide is [docs/CHALK.md](docs/CHALK.md).

- **Crafting.** Two calcite make white chalk; add a dye for a color, a glow ink sac for glow chalk, or both. One chalk plus a dye or glow ink sac recolors it. 64 uses per stick.
- **Drawing.** Use chalk on a block face: near an edge for an arrow pointing that way, near a corner for a diagonal arrow, in the middle for a cross. Punch the mark to erase it. Glow marks stay bright and light their spot a little.
- **`/chalk give <targets> <color> [glow] [count]`** for operators (level 2), like `/give`.
- **For players without the mod**, chalk is a vanilla item and marks are display entities sent only in packets, so they need only the resource pack.
- **Worlds from the original Chalk mod** (3.2.0, alone or in Vanilla++) convert as they load: marks and items alike.
- **Settings** on the "Chalk" page: particles, whether water washes marks away, how far marks are seen, and the glow light and its level.
- **Switched off**, chalk can't draw or erase, its recipes are not loaded, `/chalk` is gone and the creative entries are hidden. Every mark stays saved with its chunk and is hidden from players; chalk items stay in inventories as inert items that look the same. Glow marks' light blocks stay where they are. Switched back on, the marks reappear for everyone at once and the items draw again. Players' recipe books may forget the chalk recipes while they are off; crafting them works regardless. Conversion of original Chalk worlds runs either way.

### Protection fields and shops

Claims, physical shops and chest locks that work with vanilla clients. Formerly the Vanilla Friendly Protection and Shop mod; the full guide, with every command, permission node and setting, is [docs/PROTECTION-AND-SHOPS.md](docs/PROTECTION-AND-SHOPS.md).

- **Protection fields.** Sneak-place a diamond block to claim the land around it. `/protect` (or `/protection`) lets the owner allow other players by level (build, use, doors, gates, containers, entities, PvP), toggle what is protected, rename, visualize the boundary and read the snitch log. More stones grow a claim. Field types are configurable.
- **Shops.** A sign on a chest with `[Shop]`, `[Vendor]`, `[Store]`, `[Barter]` or `[Donate]` on its first line trades items for items; `[Server]` shops are unlimited. `[All]` joins touching chests into one shared stock. Filled shulker boxes can be sold as kits.
- **Chest locks.** `[Lock]` or `[Locked]` on a chest sign limits it to the players named on the sign.
- **Permissions** use the `preciousstones.` nodes through Fabric's permission API, with vanilla operator fallbacks.
- **Data** is in the world's `data/protection-shop.sqlite`; settings are on the "Protection and shops" page and under `protectionSettings` in the server settings file.
- **Two switches.** "Protection fields" and "Shops and chest locks" switch independently. Switched off, that half keeps every record but stops acting: claims protect nothing and no new ones start, or shops and locks become plain signs and chests anyone can use and no new ones register; its command (`/protect` and `/protection`, or `/shop`) is hidden. Block changes made while a half is off are not tracked, so a claim stone or shop sign broken then stays registered after switching back on, until its owner or an operator removes it. With both off, a world that never used them gets no database file.

### Time keeps passing

Farms, furnaces and animals in places players have lived in catch up on the time they missed while nobody was near. Idea by Moono ([Unloaded Activity](https://modrinth.com/mod/unloaded-activity)); written from a description of the behavior and the game's own code, with no code from that mod. Server only: players without the mod see the grown farm like any other change.

**Experimental, off by default.** Its cost per tick isn't proven yet: on a busy test machine, single steps were seen to take far longer than the 0.5 ms budget, and the cause isn't settled. So in this release its switch starts off. Try it on a test world before switching it on for a busy server; the switches for each kind keep their defaults and apply once it is on.

- **What catches up.** Crops (wheat, carrots, potatoes, beetroot, torchflowers, pitcher plants), melon and pumpkin stems and their fruit, saplings into trees, sugar cane, cactus (with flowers), bamboo, cocoa, sweet berries and nether wart; furnaces, blast furnaces and smokers; baby animals and villagers growing up, grown animals' breeding cooldowns, and sheared sheep growing wool back by grazing.
- **Left alone on purpose.** Snow and ice (Almanac's job), vines, kelp, glow berries, grass, leaves, redstone, hoppers, mob spawning and item despawning. Kelp and vines are what made catch-up mods lag or break farms.
- **Lived-in places only.** The game already counts how long players have spent near each chunk. Only chunks with at least 2 hours of that catch up (settable, down to 0 for every chunk), so wilderness you fly through stays as it was. A chunk starts counting the first time it ticks with the feature on, so old chunks get no burst of growth from before.
- **How much time.** The time a chunk or animal didn't tick, on a clock that counts the nights players slept through and not the time the server was off, up to 3 in-game days (settable from 1 to 10). After a slept night, chunks that stayed loaded catch up on the night too.
- **Same as staying loaded.** Plants grow by vanilla's own chances, light and water, worked out from the conditions they have when they come back; the result is the same spread of growth they would have had, drawn in one go rather than tick by tick. Saplings count only the daylight hours. Weather isn't known for the past and is taken as clear.
- **Furnaces are exact.** A furnace smelts exactly what it would have, burning the same fuel and stopping when the input, the fuel or the room for the output runs out; the experience waits in it for whoever takes the items, as in vanilla. Hoppers are not run while away, so a furnace only works through what it holds.
- **Things it won't do.** Nothing is ever duplicated: new blocks only go into air, and a cactus only grows where its new block could stand, so cactus farms don't make items while away. With mob griefing off, sheep still regrow wool but leave the grass, as in vanilla. Animals keep their own time, so one that walked from a loaded chunk into an unloaded one isn't aged twice.
- **No lag spikes.** Catching up is queued and done a little each tick, within 0.5 ms a tick by default (settable). A chunk full of farms, or many chunks loading at once, takes a few seconds to finish instead. A furnace with a long run is carried on over several ticks; the one thing that can't be split, a tree growing from a sapling, happens at most once a tick. `/vpf catchup stats` (operators, while the feature is on) shows what is waiting and the time spent.
- **Almanac.** With Almanac installed, plants catch up at Almanac's seasonal growth rates when its API offers them, and are left to Almanac entirely if it says it catches them up itself. Neither mod needs the other.
- **Settings.** On their own page, "Time keeps passing". The main switch starts off (see above), and each kind has its own switch, all on. A world that used it loads unchanged with it off; the only data it keeps is a clock value on chunks and animals, which the game ignores without the mod.

### Rule book

Off by default. Write your server's rules in a book, hold it and press **Use the held book as the rule book** on the Rule book settings page, or run `/vpf rules set`. You keep your book.
- **Players who join** are shown the book, with a last page that asks "I accept" or "I decline". Until they answer they stay in place, can't do anything, can't be hurt by anything but the void and `/kill`, and aren't taken by a portal they stand in. Declining disconnects them, and closing the book brings it back after a few seconds. Chat stays open, so they can ask for help.
- **Answers are remembered.** A new book asks everyone again (switchable), and **Ask everyone again** does so without a new book. Operators aren't asked unless "Operators too" is on. In singleplayer and on LAN the host is never asked.
- **Welcome items.** Switch on **Give items on accepting** and put items in the storage behind **Open the welcome items** (27 slots). Each player gets a copy of every stack once, the first time they accept; what doesn't fit drops at their feet.
- **Reading again.** `/rules` shows the book at any time, and `/rules copy` gives a copy to keep (switchable).
- **Commands.** Players: `/rules`, `/rules accept`, `/rules decline`, `/rules copy`. The same four work as `/vpf-rules`, a name no other mod uses; the book's own answers run that one, so another mod's `/rules` can't lock anybody out. Operators: `/vpf rules` with `on`, `off`, `set`, `preview`, `ask`, `remove`, `items [on|off]`, `reset <player>` and `settings`.
- Nobody needs the mod on their side. The book opens in the game's lectern screen, so it has a "Take Book" button; that gives a copy once a player has accepted.
- **Known gaps:** a player who waits on a minecart, a boat or an unsaddled animal is carried along with it, the server's idle kick applies to someone who neither turns a page nor chats for that long. Beside another mod with a `/rules` command, typing `/rules` may reach that mod; `/vpf-rules` always reaches this one, and the log and `/vpf rules` say when it matters.

## Settings

There is one settings screen. Open it from Mod Menu, or bind a key under Options, Controls, Key Binds, "Vanilla+ Features"; the key is unbound by default.
- **Looks.** The screen has two looks, House (the default) and Minecraft, switched from its footer ("Look: House"), with a light/dark mode and an accent colour. They are saved in this mod's own client config.
- **Server settings** are every page before "On this computer".
  - They are stored in `config/vanilla_plus_features-server.json`.
  - Operators (permission level 2 and up) and the singleplayer host can change them from the screen. The server checks the permission, clamps every value, saves the file and sends the new settings to everyone.
  - Other players see a note saying the server owns them.
  - Operators can save settings from a client with an older version of the mod; settings it doesn't know stay as they are.
  - On the title screen the pages edit the file your next singleplayer world uses.
- **Client settings** are on the "On this computer" page, stored in `config/vanilla_plus_features-client.json`: return to inventory, creative opening, tooltip hint, the Close button and greyed-out box, the roomier advancements and their parts list, the roomier stonecutter with its remembered recipe and refill, the compact bars (layered hearts, layered armour, toughness bar, layer counters, layer colour) riding keeps your bars, and your tree felling choice when the server has tree felling on.
- **Protection settings that are lists** (field types, unbreakable blocks, disabled dimensions) are edited in the server settings file under `protectionSettings`; `/protect reload` reads the file again.
- **Old settings files.** On the first start, the settings of the standalone Vanilla Chalk (`config/vanilla_chalk.json`) and Vanilla Friendly Protection and Shop (`config/preciousstones.json`) are imported once; see [docs/UPGRADING.md](docs/UPGRADING.md).
- **When changes apply.** Almost everything applies as soon as the screen closes. Settings that decide which recipes or loot load (chalk, the stonecutter recipe switches, hopper modules, pet collars, Swift Flight End City books) also reload the data packs, as `/reload` does, once per change. One setting waits: switching the Swift Flight speed effect off or on applies the next time a harness is put on.

## Data from Vanilla++

The IDs and data formats that matter are unchanged from the Vanilla++ suite, so worlds carry over:
- The Swift Flight enchantment, `swift_flight:swift_flight`, keeps its data and tags, and the harness recipes give newly crafted harnesses `minecraft:enchantable` 10.
- Pet-horn bindings stay in the horn's custom data under `vpp_pet_call` (version 1).
- The pet location index stays in the saved data `vpp_mod_suite:called_pets`.

Server settings are new; Vanilla++'s `vpp_mod_suite` settings are not read.

## Switching from Armored Elytra

Elytras joined by the [Armored Elytra](https://modrinth.com/mod/elytra-armor) mod (by Dorkix, mod ID `armored-elytra`) become this mod's armored chestplates. To switch a server over:

1. Stop the server.
2. Add Vanilla+ Features (and its resource pack, if players should see the wings) and remove Armored Elytra.
3. Start the server again.

Each joined elytra is converted the moment it loads: worn or in an inventory, in an ender chest, a chest, a shulker box or a bundle at any depth, in an item frame, on an armor stand or on the ground, including chests nobody opens. A converted chest is saved again, so no Armored Elytra data is left behind. What carries over:

- **The chestplate** comes back as Armored Elytra stored it: its trim, dye, name, enchantments and anything else. The wear the joined item took after joining moves onto it, as the same share of its durability, since flight wears the chestplate here. It never goes below one point left.
- **The elytra** is stored exactly as it went into Armored Elytra's anvil, and detaching in a grindstone gives it back that way.
- **Enchantments raised or added after joining** go where Armored Elytra's own grindstone would have put them: onto the elytra if the elytra already had that enchantment at least as high as the chestplate, otherwise onto the chestplate.
- **A name given in the anvil** becomes the chestplate's name. If the chestplate had a name of its own, detaching restores it. Armored Elytra's default name, lore, armor attributes and custom model are dropped; they came from the chestplate anyway.
- **Anvil work** on the joined item (a higher repair cost) and custom data other mods added to it go onto the chestplate.

All Armored Elytra versions from 1.0.0 (Minecraft 1.21) to 1.16.0 (26.3) store the two parts the same way, so items from older worlds convert too. Items that can't be read are left exactly as they were, and the log says so.

- **Only after removing the mod.** While Armored Elytra is installed, its items are left alone and the log warns once.
- **The setting.** "Import from Armored Elytra" is on by default.
- **Vanilla Tweaks.** Armored elytras from the Vanilla Tweaks datapack, which Armored Elytra can also split, are a different format and are not converted.

## Compatibility and protocol

- [COMPATIBILITY.md](COMPATIBILITY.md) has the review against BuildPrint (with Toning and Blocktone) and Sorted.
- **Temper.** [Temper](https://github.com/THENATHE/temper) has its own rules for five things from 0.3.0 on, so beside such a version these do nothing here, also when they are off in Temper: "Amethyst lifts curses" (Temper's `curse_cleanser`), "Netherite scrap clears the cost" (`scrap_clears_cost`, `scrap_anvil_cost`), "Free repairs keep the cost" and "Diamonds repair netherite" (`material_repair`; with it off, repairs are vanilla's), and "Grind enchantments", which is simply off. From 0.4.0 on three more are left to it: "Anvils are never too expensive", "Feather Falling saves crops" and Swift Flight, where Temper's `too_expensive`, `feather_falling_spares_farmland` and `enchantment.swiftness` decide. What is off there, neither mod does, and prices stop at 32,767 levels there. The log and the settings screen say so, and the saved settings stay as they are. Beside an older Temper, or without it, nothing changes.
- **Tax Free Levels** takes the anvil's price limit away as well, so beside it there is no limit even with "Anvils are never too expensive" switched off. What is paid goes by its rules.
- [docs/PROTOCOL.md](docs/PROTOCOL.md) is the open protocol Hotkey Wheel uses.

## Credits and licenses

This mod's code and art are MIT licensed (see `LICENSE`), the chalk part included: Vanilla Chalk carried an All Rights Reserved placeholder, which the author withdrew on 2026-12-09. Several features re-create projects by other authors, and the credit for those ideas stays with them.
- **Idea only.** For features marked "idea only", no code or assets were copied or adapted. Most were written from the public descriptions of the behavior. Four had more read: Graves' public source was studied for its behavior and default options, Chalk's source and assets for how it behaves, Click Opener Continued through a written study of the mod, and Grind Enchantments for its default numbers.
- **Default numbers.** Where the point of a feature is to behave like the original, its default numbers are the original's: the six costs of Grind Enchantments, the two speeds of Netherite Instamine, Graves' options, and Depillage's kill count and distances. All of them are settings you can change.
- **Bundled library.** Protection fields and shops store their data with [SQLite JDBC](https://github.com/xerial/sqlite-jdbc) 3.53.1.0 (Apache-2.0, with parts under a BSD-style license), unmodified; its license texts are inside the bundled jar.
- **Data.** Swift Flight's enchantment definition, tag entry and harness recipes are adapted from Jodek's MIT-licensed data, with the notice in `licenses/swift-flight-LICENSE.txt`.

Authors and licenses were checked against Modrinth on 2026-10-12, and for Graves and Strong Leads on 2026-11-15. The machine-readable record is in [docs/provenance.json](docs/provenance.json).

| Feature | Original project and author | License | Version or date adopted | Relationship |
|---|---|---|---|---|
| Drops into Shulker | [Drops into Shulker](https://modrinth.com/mod/drops-into-shulker), 1bacon ([source](https://github.com/1bacon/drops-into-shulker)) | CC0-1.0 | behavior as audited 2026-10-12 | Idea only; own implementation |
| Better Beacon Placement | [Better Beacon Placement](https://modrinth.com/mod/better-beacon-placement), Serilum | All Rights Reserved | behavior as audited 2026-10-12 | Idea only; no code or assets |
| Better Conduit Placement | [Better Conduit Placement](https://modrinth.com/mod/better-conduit-placement), Serilum | All Rights Reserved | behavior as audited 2026-10-12 | Idea only; no code or assets |
| Grind Enchantments | [Grind enchantments](https://modrinth.com/mod/grind-enchantments), mschae23 ([source](https://code.mschae23.de/mschae23/grind-enchantments)) | GPL-3.0-or-later | behavior as audited 2026-10-12 | Idea only; no code; the cost formulas are reimplemented with fixed numeric settings |
| Netherite Instamine | [Netherite Instamine](https://modrinth.com/datapack/netherite-instamine), TheLokin ([source](https://github.com/TheLokin/mc-packs)) | MIT | behavior as audited 2026-10-12 | Native modifier instead of the datapack's commands |
| No Enderman Grief | [No Enderman Grief](https://modrinth.com/datapack/no-enderman-grief), Jodek | MIT | behavior as audited 2026-10-12 | Native mixin instead of commands |
| Swift Flight | [Swift Flight](https://modrinth.com/datapack/swift-flight), Jodek ([source](https://codeberg.org/jodeks-datapacks/Swift-Flight)) | MIT | 1.2.0 | Enchantment data and harness recipes adapted (MIT notice kept); speed switch, loot and the rest native |
| Transfer Pet Owner | [Transfer Pet](https://modrinth.com/datapack/transfer-pet-owner) (formerly Transfer Pet Owner), Jodek | MIT | behavior as audited 2026-10-12 | Native |
| Call Your Parrot / Nautilus / Horse / Happy Ghast / Dog / Cat | [Parrot](https://modrinth.com/datapack/call-your-parrot), [Nautilus](https://modrinth.com/datapack/call-your-nautilus), [Horse](https://modrinth.com/datapack/call-your-horse), [Happy Ghast](https://modrinth.com/datapack/call-your-happy-ghast), [Dog](https://modrinth.com/datapack/call-your-dog), [Cat](https://modrinth.com/datapack/call-your-cat), Jodek | MIT | behavior as audited 2026-10-12 | Native |
| Trident All Weather Channeling | [Trident All Weather Channeling](https://modrinth.com/datapack/trident-all-weather-channeling), Jodek | MIT | behavior as audited 2026-10-12 | Native |
| Graves | [Graves](https://modrinth.com/datapack/ly-graves), lullaby6 (Modrinth `lullaby`; [source](https://github.com/lullaby6/data-packs/tree/main/26.3/Graves)) | AGPL-3.0-or-later | datapack 3.0.1 for 26.3 (Modrinth, 2026-10-06), source studied at commit `ccea5be144` (2026-10-13) on 2026-11-15 | Idea only: behavior and default options; no code, functions, text or assets copied |
| Unbreakable Leads | [Strong Leads](https://modrinth.com/mod/strong-leads), Kim-Lan ([source](https://github.com/Kim-Lan/strong-leads)) | All Rights Reserved | 1.0.0+26.3, public description read 2026-11-15 | Idea only; no code or assets |
| Hopper modules | [Hopper Gadgetry](https://modrinth.com/mod/hopper-gadgetry), Fuzs | MPL-2.0 | public page, recorded 2026-12-08 | Idea by Fuzs, idea only: a hopper that collects only chosen items. Modules in ordinary hoppers are this mod's own design; no code or assets |
| More stonecutter recipes | [OmniCut](https://modrinth.com/datapack/omnicut-better-wood-stone-cutter), MeeniMC | CC-BY-NC-SA-4.0 | public page, recorded 2026-12-08 | Idea by MeeniMC, idea only. Every recipe comes from this mod's own generator and vanilla's data; none of OmniCut's recipe files or prices are copied |
| Fast leaf decay | [Leaves Be Gone](https://modrinth.com/mod/leaves-be-gone), Fuzs | MPL-2.0 | public page, recorded 2026-12-08 | Idea by Fuzs, idea only; no code |
| Roomier advancements | [Better Advancements](https://modrinth.com/mod/better-advancements), way2muchnoise | LicenseRef-Dont-Be-a-Jerk | public description read 2026-12-08 | Idea only; no code, textures or layout copied |
| Compact bars | [Overflowing Bars](https://modrinth.com/mod/overflowing-bars), Fuzs; its page credits LocusWay (Overpowered Armor Bar), Vazkii (Quark), cadaverous_queen (Rustic) and mDiyo (Mantle) | MPL-2.0 (page text says "All rights reserved") | public description read 2026-12-08 | Idea only; own layer heart and toughness sprites (`tools/hud_icons.py`) |
| Riding keeps your bars | [Leave My Bars Alone](https://modrinth.com/mod/leave-my-bars-alone), Fuzs, inspired by DouweKoopmans' Better Horse Hud | MPL-2.0 (page text says "All rights reserved") | public description read 2026-12-08 | Idea only |
| Roomier stonecutter | [Stonecutting Upgrade](https://modrinth.com/mod/stonecutting-upgrade), Fuzs, inspired by weirdbrackets' Portable Stonecutter | MPL-2.0 (page text says "All rights reserved") | public description read 2026-12-08 | Idea only; the widened background is cut from vanilla's own texture |
| Riding through leaves | [Leaf Me Alone](https://modrinth.com/mod/leaf-me-alone), Nord_Act | MIT | public description read 2026-12-08 | Idea only |
| Time keeps passing | [Unloaded Activity](https://modrinth.com/mod/unloaded-activity), Moono (GitHub KeMoonoDev, formerly InZan17) | LGPL-3.0-only | public description read 2026-12-08 | Idea only; no code or assets; written from the description and the game's own code |
| Amethyst Curse Cleanser | Amethyst Curse Cleanser, THENATHE ([source](https://github.com/THENATHE/amethyst-curse-cleanser)) | MIT | 1.0.1+26.3 | The author's own code, carried over with an on/off switch |
| Chalk | Vanilla Chalk, THENATHE, which reimplemented [Chalk](https://modrinth.com/mod/chalk) by mortuusars and DaFuqs (contributors MCLegoMan and Pintér Gábor; [source](https://github.com/DaFuqs/Chalk)) and the Chalk Colorful Addon by DaFuqs | Vanilla Chalk: MIT; Chalk and the addon: MIT | Vanilla Chalk 1.1.0+26.4; Chalk 3.2.0+26.3 | The author's own code, carried over with an on/off switch. Chalk's behavior was read from its source and assets; no code or artwork from Chalk or the addon is included. Their MIT notices are in `licenses/` |
| Protection fields and shops | Vanilla Friendly Protection and Shop, THENATHE, after the behavior documentation of the PreciousStones Bukkit plugin | MIT | 0.5.3+26.3 | The author's own code, ported to 26.4 and carried over with two switches. PreciousStones publishes no license, so none of its code, text, artwork or configuration was copied. Architecture was also compared with the MIT-licensed Get Off My Lawn ReServed (Draylar, Patbox and contributors) |
| Villager inventories | [Villager Inventory Viewer](https://modrinth.com/mod/villagerviewer) (formerly VillagerViewer), Quackster (Modrinth `PtolemaicQueen`) ([source](https://github.com/Quackster/VillagerViewer)) | AGPL-3.0-or-later on Modrinth; GPL v3 in its repository | public description, 2026-12 | Idea by Quackster. Idea only; no code, assets or layout |
| Bulk trading | [Fast Trading](https://modrinth.com/mod/fast-trading), bendy1234, and before it SpeedTrading, ModsByLeo | MIT | public description, 2026-12 | Idea by bendy1234 and ModsByLeo. Idea only; no code |
| Mob counts and per-player spawning | [Fabric per player spawns](https://modrinth.com/mod/fabric-per-player-spawns), vlad2305m (from LambdaCraft's version, a port of Paper's per-player mob spawning patch); the count settings from vlad2305m's Proper Mobcap Modifier | GPL-3.0-only; MIT | public descriptions, 2026-12 | Idea by vlad2305m. Idea only; no code |
| Clearable outposts | [Depillage](https://modrinth.com/mod/depillage), pajic | MIT | public description, 2026-12 | Idea by pajic. Idea only; no code, and no import of that mod's progress |
| Turtle Shell Box | [Turtle Totes](https://modrinth.com/datapack/turtle-totes), not-blue | CC-BY-NC-SA-4.0 | public description read 2026-12-29 | Idea only; own recipe, name, code and texture. The pack was not downloaded or opened |
| Rule book | [Rulebook](https://modrinth.com/mod/rulebook), Libreh, after LilydevMC's [Rules](https://modrinth.com/mod/rules) | LGPL-3.0-only | public description read 2026-12-29 | Idea only; no code. Writing the book in game and the welcome items are this mod's own |
| The pointer stays put, Openings count, Crafting stations from the inventory | [Click Opener Continued](https://modrinth.com/mod/click-opener-continued), Jong, forked from Hoid2's Click Opener | MIT | 1.0.6+26.3, studied 2026-12-29 | Idea only; written from a prose study, no code |

**Other credits.**
- **Armored elytra** was written from a description of the behavior wanted. No code or assets from any other armored-elytra mod are used. Its resource pack lists vanilla's own textures by name. Apart from the pack icon, its only images are fully transparent wing trims and the wings behind the item icons, drawn pixel by pixel for this mod (`tools/armored_icons.py`) rather than taken from the elytra texture.
- **Importing from Armored Elytra.** The storage format of Armored Elytra (Dorkix, MIT) was read from its released 1.11.0, 1.12.0 and 1.16.0 JARs and its public repository, to convert its items. None of its code or assets are used.
- **Tree felling** is this mod's own design. The behavior of FallingTree (Rakambda, LGPL-3.0-only), Tree Harvester (Serilum, All Rights Reserved), HT's TreeChop (hammertater, MIT), Timber (o-Peepo, All Rights Reserved) and Tree Capitator (SJAR, MIT) was surveyed from their public pages; no code from any of them.
- **Harder mobs, pet collars and healthier pets** are this mod's own design, from the author's own ideas. The pet collar icon was drawn for this mod (`tools/pet_collar.py`).
- **The Turtle Shell Box's textures** were drawn for this mod (`tools/turtle_shell_box.py`).
- **Hopper module icons** were drawn for this mod (`tools/hopper_modules.py`). The pack's `minecraft:items/globe_banner_pattern.json` and `bordure_indented_banner_pattern.json` pick them by custom model data and draw every other banner pattern as vanilla does.
- **Gravestone.** The model and its two textures were drawn for this mod (`tools/gravestone.py`); the blockstate is vanilla's own mossy stone brick wall blockstate with the grave states added.
- **Opening sounds, "Open now", the Close button and the greyed-out box** were the author's own ideas.
- **Settings screen.** It follows the menu styling of VoxelSprout UI, the library inside BuildPrint and Sorted, with written permission from its author, L4stIdi0t: the layout, colours, measurements and the way its widgets are drawn are closely modelled on that library. No files or assets from those mods are included.

## Building

Build with a full JDK 25:

```sh
./gradlew build
```

- **Outputs** go to `build/libs/`: the mod JAR, a sources JAR and the standalone resource pack ZIP.
- **Tests.** `./gradlew build` runs the unit tests for path checking, write-back, fingerprints, the request limiter, filter matching, module slots, the tree shape check, leaf decay timing and the stonecutter recipes' gain check, anvil prices, what is left to Temper, harder mobs' gear tiers and scaling, saved fallen pets, healthier pets' health settings, the advancement parts list and layout, the bar layers, the stonecutter layout, riding through leaves, Time keeps passing's growth against tick-by-tick simulation, chalk's mark geometry and Chalk-world conversion, and the protection and shop checks (claim geometry, debug settings, SQLite storage, trades and donations). They need no game launch.
- **Stonecutter recipes** are generated on every build by the `generateStonecutterRecipes` task (`src/recipegen`) into `build/generated/stonecutter`, from 26.4's recipes and `src/recipegen/rules.json`; its report is `build/reports/stonecutter-recipes.txt`.
- **Icons.** `python3 -I tools/armored_icons.py <26.3 client JAR>` draws the wing layer and writes the item definitions and models from vanilla's own chestplate definitions.
- **HUD icons.** `python3 -I tools/hud_icons.py` draws the layer heart and toughness sprites.
- **Chalk, pet collar and hopper modules.** `python3 -I tools/chalk_resources.py` writes chalk's recipes, models, names and textures; `python3 -I tools/pet_collar.py` draws the collar icon; `python3 -I tools/hopper_modules.py <26.4 client JAR>` draws the module icons and writes the two banner pattern item definitions.
- **Gravestone.** `python3 -I tools/gravestone.py <26.3 client JAR>` draws the gravestone, writes its model and the wall's blockstate, and checks that all 308 non-grave states of the wall draw exactly the parts vanilla's blockstate draws.
- Everything these scripts write is committed, so a build needs no Python.
