# Compatibility review: BuildPrint and Sorted

This is a **logical** review, done 2026-11-14 for Vanilla+ Features 1.0.0+26.3.
- **How:** the other mods' bytecode was decompiled and their mixins, key bindings, payloads, screen handling and container clicks were read, then checked against every hook this mod adds.
- **What was not done:** no game client or server was started, so nothing here is runtime-verified.

## What was read

| Mod | Version | SHA-256 |
|---|---|---|
| Sorted | 0.1.25 (compile-only JAR) | `44cc1f50724264a37319dcb4358d071cb8e20a6a324ac595e68ba887750e7a71` |
| Sorted | 0.1.42+26.3 | `596e85d04bdc0c5df6af833d82fdcd996c9619aabab6bc8468afe2455d81c43a` |
| Sorted | 0.1.44+26.3 (newest found) | `358df70d81fecacd87d4a47130a7e1936b07daf332f6b751ee3ba1fa4ca35d65` |
| BuildPrint | 0.1.39+26.3 | `debca39878adab6c8017b89ead5e1c196b609dfec1e925fc5ac957a09589901f` |
| BuildPrint | 0.1.41+26.3 (newest found) | `eb10aec040f2a6f0381dd960fd1025bdb153c1747a4db888c8fe48823cae56bb` |
| BuildPrint Toning | 0.1.39.1 | `75b40792c5d998995ebf17a6907e549c9d73971ba03af89d92ba890da7c919d0` |
| Blocktone (Path & Tunnel Tools) | 1.6.9+26.3 | `1c284ee1463b9f4c476ecd3190bb9a3a6b83ec8051e139893233e2f7c34b3c2d` |

- The shared UI library modules nested inside BuildPrint and Sorted were read too.
- Sorted and BuildPrint are client-only (`environment: client`). Neither has any server-side mixin, so on a dedicated server only this mod's server side is present.
- In singleplayer all of them share one game.

## Where this mod hooks in

| Hook | Kind | Sorted / BuildPrint on the same target? |
|---|---|---|
| `AbstractContainerMenu.clicked` | Inject HEAD, can cancel; server player only | No |
| `ServerGamePacketListenerImpl.handleContainerClick` / `handleContainerClose` | Inject RETURN / HEAD+RETURN | No |
| `ServerGamePacketListenerImpl.handleSetCreativeModeSlot` | ModifyVariable (removes the hint line) | No |
| `ServerPlayer.openMenu` RETURN, `initMenu` (ModifyArg on `setSynchronizer`) | Inject / ModifyArg | No |
| `PlayerEnderChestContainer.activeChest` | Accessor | No |
| `GrindstoneMenu` constructor, `computeResult`, `quickMoveStack` | Inject | No (neither mod touches the grindstone, anvil or smithing table) |
| `AnvilMenu.createResult` (HEAD + WrapOperation), `mayPickup` | Inject / WrapOperation | No |
| `AnvilMenu.createResult` (the second `hasInfiniteMaterials`), `AnvilMenu.setData` (client), `AnvilScreen.extractLabels` (client), since 1.3.3 | ModifyExpressionValue / added override / WrapOperation | Unchecked |
| `FarmlandBlock.fallOn` (the call to `turnToBaseBlock`), since 1.3.3 | WrapWithCondition | Unchecked |
| `TagLoader.load`, since 1.3.3 (only does something beside Temper 0.4.0 or newer) | Inject RETURN | Unchecked |
| `SmithingMenu` constructor, `createResult`, `onTake`, `canMoveIntoInputSlots` | Inject | No |
| `ItemStack.isValidRepairItem` | Inject RETURN | No |
| `Inventory.add(int, ItemStack)` | Inject HEAD (offhand box pickups) | No mixin; Blocktone calls it |
| `Item.use` | Inject HEAD (conduit) | No mixin; BuildPrint calls `useItem` |
| `EnchantmentHelper.forEachModifier`, `ThrownTrident.onHitEntity`, Enderman take-block goal, `ServerPlayer` shoulder invokers | as in Vanilla++ | No |
| `CreativeModeInventoryScreen.slotClicked` (client) | Inject HEAD, can cancel | No (Sorted hooks `AbstractContainerScreen.slotClicked`; the creative screen overrides it, and Sorted skips the creative screen) |
| Fabric `UseItemCallback`, `UseBlockCallback`, `PlayerBlockBreakEvents`, `ItemTooltipCallback`, `LootTableEvents` | events | Events, not mixins; BuildPrint appends a tooltip line through its own mixin, which doesn't clash |

| `Player.dropEquipment` (before `Inventory.dropAll`) | Inject (Graves) | No |
| `LevelChunk.setBlockState` | Inject HEAD, can cancel, only at a grave's position on the server (Graves) | VoxelSprout Hooks, nested in both BuildPrint and Sorted, injects at RETURN to observe block changes. A refused change returns at HEAD, so it simply sees no change. Client-side only, so it meets this hook only in singleplayer |
| `WallBlock.updateShape`; `canPlaceLiquid`, `placeLiquid`, `pickupBlock` added to `WallBlock` | Inject HEAD / added overrides (Graves) | No |
| `BlockStateBase.onExplosionHit`, `PistonBaseBlock.isPushable`, `Level.destroyBlock` | Inject HEAD, can cancel, only at a grave's position (Graves) | No |
| `Entity.baseTick` (around `Leashable.tickLeash`), `FireworkRocketItem.use` (around `dropAllLeashConnections`) | WrapOperation (Unbreakable Leads) | No |
| Fabric `AttackBlockCallback`, `PlayerBlockBreakEvents.BEFORE`, `ServerPlayerEvents.AFTER_RESPAWN` | events (Graves) | Events, not mixins |
| `LeavesBlock.getCollisionShape` (added override), `Entity` (one added field) | Override returning an empty shape only for a mount steered by a player with the mod, or that player (Riding through leaves) | Not reviewed against these mods |
| `Hud.extractHearts`, `Hud.extractArmor` (HEAD, can cancel), `Hud.extractPlayerHealth` and `Hud.nextContextualInfoState` (ModifyExpressionValue); Fabric `HudElementRegistry` and `HudStatusBarHeightRegistry` | Client: compact bars and riding keeps your bars | Not reviewed against these mods |
| `AdvancementsScreen`, `AdvancementTab`, `AdvancementTabType`, `AdvancementWidget` (constant changes, WrapOperation on the window blit, TAIL of `extractTooltips`) | Client: roomier advancements | Not reviewed against these mods |
| `StonecutterScreen` (init, slot layout, background WrapOperation, ModifyArg on its recipe grid, added `keyPressed`/`mouseClicked`), `StonecutterMenu.clickMenuButton` (RETURN, client side only) | Client: roomier stonecutter | Not reviewed against these mods |
| `SlotWidget` (Inject at the slot highlight) and Fabric `ScreenEvents.AFTER_INIT` | Client: greyed-out open item and Close button | Not reviewed against these mods |

There are no conflicting injectors: no shared Redirect or Overwrite, and no two mods cancelling the same call.

**Graves and Unbreakable Leads (1.1.0).** Rechecked on 2026-11-15 by listing every mixin target in BuildPrint 0.1.41+26.3, Sorted 0.1.44+26.3 (with their nested libraries), BuildPrint Toning 0.1.39.1 and Blocktone 1.6.9+26.3 (the JARs in the table above). Only the `LevelChunk` hook above shares a target. Both new features are server-side and add no key bindings or payloads. Blocktone breaks and places blocks through the normal level calls, so it can't change a grave either; this was not run in game.

**Client features and riding through leaves (Unreleased).** The rows above marked "Not reviewed" were added without opening BuildPrint, Sorted or any other mod's JAR. Sorted's R key matches vanilla's Repeat Recipe key default, which the roomier stonecutter now also uses inside the stonecutter screen; whether Sorted acts in that screen was not checked. Status-effect bar mods, HUD mods such as AppleSkin, and Lithium (for the leaves collision) were not tested.

## Key bindings and payloads

- **Key bindings.** This mod has one key binding, "Open Vanilla+ Features settings", and it is **unbound by default**.
  - Sorted uses the grave key and R.
  - BuildPrint uses B, N, G, H, K, J, period and comma, and many more inside its editor.
  - Nothing overlaps.
- **Payloads.** All of this mod's payload IDs are under `vanilla_plus_features:`. They don't match any ID that BuildPrint or Sorted register, including the IDs BuildPrint registers on behalf of other mods (`quickshulker:…`, `shulkerpickblock:…`, `takeitout:…`, `builders-shulkers:…`).

## Behavior checks

1. **The right-click gesture.** A box opens on a server-side PICKUP click with button 1 (right-click), when the server's own cursor is empty.
   - Sorted 0.1.25 and 0.1.42 never send button 1.
   - Sorted 0.1.44 sends button 1 only while it expects a non-empty cursor, to put one item down.
   - BuildPrint sends an empty-cursor button 1 only on bundle slots, and bundles aren't openable here.
   - Because the check uses the server's cursor, a sort can't trigger an open unless the client's prediction is already wrong. In that rare case a box screen opens and the sort stops, since Sorted aborts when the container ID changes. No items move.
2. **Left clicks are untouched.** Both mods routinely left-click shulker boxes and ender chests with an empty cursor to pick them up while sorting. This mod never treats button 0 as "open".
3. **Sorting while a box is open.**
   - Sorted's buttons and R key work inside the shulker box screen and move player-inventory slots. The opened box's own slot, and the slots around it, are locked on the server, so Sorted's clicks on them are refused and the server resends the true slot contents.
   - Nothing is lost or duplicated. A sort may need a second press if it planned to move the opened box.
   - Sorted's Alt gestures (keep rules) use Alt; opening uses a plain right-click, so they don't collide.
4. **Ender chest screens.** An ender chest opened from an item uses vanilla's 3-row chest menu titled `container.enderchest`, so Sorted recognizes it as an ender chest.
   - Sorted's nearby quick-stack in singleplayer writes straight into the ender chest's container. That is the same container this screen shows, so both stay consistent.
   - **Timing edge case:** Sorted's nearby-transfer run treats a 3-row chest screen opened within about 3.5 seconds of its own container opens as its target. Opening your ender chest from an item during that window could let Sorted quick-stack into your ender chest. The items stay yours.
5. **BuildPrint's "take from carried box"** is opt-in and off by default.
   - On a modded server it may use this mod's right-click-in-air opening: it puts the box in hand, uses it, takes items with left clicks, closes the screen and swaps the box back. The swap back happens after the screen is closed, when nothing is locked any more, so it works.
   - In singleplayer, BuildPrint's local take writes the box item directly, but only while no screen is open. An opened box is always on screen, so the two can't overlap.
6. **BuildPrint's Build Assist and editor** can swallow right-clicks. When they do, right-click-in-air opening doesn't fire; `/shulker` and slot right-clicks still work.
7. **Blocktone** (by the same author) takes materials out of carried shulker boxes on the server without checking for an open box.
   - If that box is the one open on screen, this mod sees that the item changed and closes the screen at the next click or tick, without writing over Blocktone's change. Nothing is duplicated or lost, since every earlier change was already saved into the item.
   - A future Blocktone could skip a box that is open on screen for a smoother feel. That is optional.
8. **Closing screens.**
   - Sorted's background close sends the close packet and resets the client menu directly. The return-to-parent logic hooks the server's close handler, so it behaves the same either way.
   - Sorted only closes containers it opened itself, never a box opened here.
9. **Creative-mode slot packets** from BuildPrint's creative printing and Sorted's `/sortedtest` pass through the hint-stripping hook. It only removes this mod's exact "Right-click to open" line, so their items are unchanged.
10. **Grindstone, anvil and smithing table.** Neither mod nor any nested library touches them.
11. **Shulker box previews.** Sorted reads `container` and `bundle_contents` components for search and lid previews. This mod writes those components in vanilla's format, so previews stay correct.

## Chalk, protection and shops (1.3.0)

1.3.0 merged two of the author's own mods into this one, with their hooks unchanged apart from the on/off switches. The
BuildPrint and Sorted review above was **not** redone for them: this merge was done without opening other mods'
JARs. What is known from the 1.1.0 recheck is noted; everything else in this table is unchecked.

| Hook | Kind | Feature | Known overlap |
|---|---|---|---|
| `LevelChunk.setBlockState` | Inject (notes block changes beside marks) | Chalk | Graves hooks it too, in this mod. VoxelSprout Hooks (in BuildPrint and Sorted) injects at RETURN to observe changes, client side only |
| `SerializableChunkData.parse` | Inject (converts original Chalk mark blocks) | Chalk | Unchecked |
| `PlayerChunkSender.sendChunk` / `dropChunk` | Inject (sends and removes mark displays) | Chalk | Unchecked |
| `ItemStack.useOn` | WrapOperation (drawing with chalk) | Chalk | Unchecked |
| `RepairItemRecipe.canCombine` / `assemble` | Inject (worn chalk combines like tools) | Chalk | Unchecked |
| `Display`, `Display.ItemDisplay`, `GiveCommand` | Accessors and an invoker | Chalk | None possible |
| `BlockItem.place` | Inject HEAD and RETURN (claim stones, owned blocks, chests joining clusters) | Protection, shops | Unchecked |
| `Level.setBlock` HEAD and RETURN, `Level.destroyBlock` HEAD | Inject, can cancel (shop and lock bookkeeping) | Shops | Graves hooks `Level.destroyBlock` too, in this mod; the 1.1.0 recheck found no other mod on it |
| `PistonBaseBlock.isPushable` | Inject, can cancel | Protection | Graves hooks it too, in this mod; the 1.1.0 recheck found no other mod on it |
| `SignBlockEntity.updateSignText`, `ChestMenu.stillValid`, `ServerPlayerGameMode.destroyBlock` | Inject | Shops | Unchecked |
| `BucketItem`, `FarmlandBlock`, `FireBlock`, `FlowingFluid`, `ServerExplosion`, `ServerLevel.addFreshEntity`, the three pressure plates | Inject, can cancel | Protection | Unchecked |
| `ServerGamePacketListenerImpl.handlePlayerCommand`, `ServerCommonPacketListenerImpl.handleCustomClickAction` | Inject | Protection, help dialogs | Unchecked |
| Fabric `UseBlockCallback`, `AttackBlockCallback`, `PlayerBlockBreakEvents`, `UseEntityCallback`, `AttackEntityCallback`, `ServerLivingEntityEvents.ALLOW_DAMAGE`, `BlockEvents` | events | Chalk, protection, shops | Events, not mixins. Graves registers first, so a click on a grave is never seen as a chalk mark or a shop |

All of them act on the server only, and none adds a key binding or a payload; the only client additions are chalk's
creative-menu entries (a Fabric creative tab event) and the two settings pages.

**Mods this one replaces or refuses.** Fabric refuses to start with any of these beside Vanilla+ Features 1.3.0:

| Mod ID | Mod | Why |
|---|---|---|
| `vanilla_chalk` | Vanilla Chalk | Its chalk is built in now, under the same IDs |
| `preciousstones` | Vanilla Friendly Protection and Shop | Its protection and shops are built in now, with the same database and commands |
| `chalk` | Chalk (mortuusars, DaFuqs) | Uses the item and block IDs that chalk converts from |
| `vpp_mod_suite` | Vanilla++ | Holds the features this mod rebuilt, as before |

Fabric's message names the conflict ("is incompatible with any version of mod 'Vanilla Chalk'") but suggests
replacing Vanilla+ Features; the right fix is to remove the standalone mod. Fabric's `breaks` field has no room for a
custom message.

## Temper (1.3.2 to 1.4.0)

Temper is by the same author. From 0.3.0 on it has its own rules for five things this mod also does, so beside it this mod
does none of them, whatever is set here or there. From 0.4.0 on three more are left to it in the same way. Alone or beside an
older Temper, everything works here as before.

| Setting here | Beside Temper 0.3.0 or newer, or as noted |
|---|---|
| Amethyst lifts curses | Temper does it, by its `curse_cleanser`: at the grindstone, and before Temper 0.5.0 also at the smithing table. From 0.5.0 on nothing lifts curses at a smithing table |
| Netherite scrap clears the cost | Temper does it, at the grindstone and the anvil, by its `scrap_clears_cost` and `scrap_anvil_cost` |
| Free repairs keep the cost | Temper's `material_repair` decides. With it off, and when combining two items, the cost rises as in vanilla |
| Diamonds repair netherite | Temper's `material_repair` decides. With it off, only netherite ingots repair netherite |
| Grind enchantments | Off |
| Anvils are never too expensive | From Temper 0.4.0 on, its `too_expensive` decides (off there means no limit), and prices stop at 32,767 levels. Beside 0.3.x it works here |
| Feather Falling saves crops | From Temper 0.4.0 on, its `feather_falling_spares_farmland` decides. Beside 0.3.x it works here |
| Swift Flight, and its books in End Cities | From Temper 0.4.0 on, Temper's Swiftness replaces it: not offered at the enchanting table, by villagers, in loot or in the creative inventory, and without effect. `swift_flight:swift_flight` stays registered. Temper turns it into Swiftness of the same level on what players carry, on the screen they have open and on animals. With its `enchantment.swiftness` or `swiftness_on_animal_armor` off, items keep it and it does nothing. Beside 0.3.x it works here |

- The version is read through Fabric Loader once at start-up. There is no dependency entry and no upper limit.
- The saved settings aren't changed, so they apply again once Temper is removed.
- The settings screen goes by what the server says, not by whether the client has Temper.
- This mod's grindstone hooks run first and hand what they don't use to the slots and results that were there before.
- Anything above an armored chestplate in a grindstone is refused, since its elytra would be lost. Beside such a Temper there
  are two exceptions, which keep the elytra: an amethyst shard, and netherite scrap if the chestplate has a repair cost.
- Run in server game tests (`-PotherMods=<Temper JAR>`): beside Temper 0.3.0 with its settings on and off, beside 0.2.0, and alone (1.3.2).
  1.3.3's again beside 0.3.0 with its settings on and off, and beside 0.4.0 with its default settings, with its switches for
  the shared things on, and with them off: each is done once, by Temper's settings, and by neither mod when it is off there. A
  happy ghast in a harness with Swift Flight III ends up with Swiftness III and one flying bonus.
- An existing book of Swift Flight isn't lost in an anvil beside 0.4.0. Temper keeps books out of anvils by default, and turns
  this one into Swiftness within a second. With books allowed there and Swiftness on, whoever is quicker than that pays the
  usual price and the harness gets Swiftness. With Swiftness off in Temper, the harness gets Swift Flight, which does nothing.
- Temper 0.3.0 counts every enchantment as its top level, Swift Flight included.

**Crafting stations opened from the inventory (1.4.0, `openStations`).** A grindstone, smithing table or stonecutter opened
from its item is the game's own menu, so Temper's changes to those menus are in it, and so are this mod's stand-down rules.

- Checked by doing each job at a placed station and at one opened from its item and comparing everything: the result shown and
  taken, what is left, levels, experience, sounds, and what a close gives back. Each with a click, a shift-click, a number key
  and the drop key, and once with a full inventory. The jobs: lifting curses and clearing the cost in either order, taking
  enchantments off (resting ones too), joining worn items, an item with Refusal, an armored chestplate, pinnacle upgrades with
  and without the levels, gilded and netherite upgrades, salvaging, and the game's own cutting.
- With all of these laid out and the result showing, closing, disconnecting and dying give back exactly what went in.
- Temper's swap key works on an item lying in an opened station.
- Temper lets a player use an amethyst shard on a placed grindstone to free armour with Curse of Binding while wearing it. A
  grindstone item has no block to use it on, so with the grindstone in one hand and the shard in the other, a right-click in
  the air does it. One shard frees one piece, from the head down, by Temper's `curse_cleanser`. Sneak to open the grindstone
  instead. This needs Temper 0.4.0 or newer and `openStations`, and nothing on the client.
- An item with Curse of Vanishing that lies in a station, or is on the cursor, vanishes when the player dies, like the rest of
  what they carry.
- Run in server game tests alone, beside Temper 0.3.0, 0.4.0, 0.4.1, 0.5.1 and 0.5.3 with its default settings, and beside
  0.5.1 and 0.5.3 with its switches for the shared things on and off. What only Temper's own items can show was run beside
  0.5.1 and 0.5.3.

## Joinery (1.4.0)

Joinery is by the same author. Its building frame (Joinery 0.9.0) is a shulker box of its own kind that builds with the
blocks inside it. This mod knows a shulker box by its block, so a frame is one here as well.

- A frame opens from the inventory like a box, under its own name, and counts as a box in the statistics. What is put in
  stays in it, and the frame goes on building afterwards.
- A Turtle Shell Box and scaffolding make a frame, as any shulker box does, with the same contents. The frame is an
  ordinary one: nothing marks it as a Turtle Shell Box any more. A frame can't be dyed, washed or crafted into a box again,
  so this is no way to an ordinary shulker box without shulker shells; the frame itself, which stores 27 stacks when it
  is put down, costs none this way.
- If a changed client builds with a frame while its screen is open, the screen closes with the next click and nothing is
  written back, so no block is had twice.
- "Pickups fill offhand box" fills a frame carried in the offhand.
- Run in server game tests beside Joinery 0.9.0 (`-PotherMods=<Joinery JAR>`), also with Temper 0.5.3. Not tried with a
  client since the title was put right; Joinery's own test client opened a frame beside 1.3.3.

## Tax Free Levels (1.3.3)

Tax Free Levels 1.5.5 also takes the anvil's limit away, so beside it "Anvils are never too expensive" makes no difference to
what can be bought: with the setting off, there is still no limit. The two don't get in each other's way. The price is taken
once, by Tax Free Levels' own rule: of a player with 101 levels a price of 101 takes them all, of one with 1000 it took 4.
Renaming costs 1 level.
Players without this mod still see the price in the item's description.

- Run in server game tests with Cloth Config, which it needs: this mod and Tax Free Levels, and both with Temper 0.4.0.
- Its own settings were left at their defaults. It wasn't tried with a client.

## Not verified

These remain open:
- The order in which Sorted's priority-900 screen callbacks and this mod's creative-screen callback run. They are on different methods, but nothing was run to confirm.
- How often a client's predicted cursor disagrees with the server's (check 1).
- Anything at runtime: loading order, mixin application, screens, sounds.
