# Open protocol (version 1)

_1.1.0 adds no payloads: Graves and Unbreakable Leads are server-side only, so the protocol is unchanged._

Vanilla+ Features lets a client mod such as Hotkey Wheel list the shulker boxes and ender chests a player carries and open one of them, including ones nested inside other items. This document is the contract; the server side is in `com.thenathe.vanillaplus.network.WheelPayloads` and `com.thenathe.vanillaplus.portable.PortableOpening`.

## Transport

- Fabric API play-phase custom payloads (`CustomPacketPayload`), namespace `vanilla_plus_features`.
- Payloads are registered with `PayloadTypeRegistry.clientboundPlay()` / `serverboundPlay()` on `RegistryFriendlyByteBuf`.
- Field types below:
  - **VarInt**: `FriendlyByteBuf.writeVarInt`.
  - **byte**: one unsigned byte (`writeByte`, read with `readUnsignedByte`).
  - **long**: 8 bytes, big-endian (`writeLong`).
  - **ItemStack**: `ItemStack.OPTIONAL_STREAM_CODEC`.
  - **Component**: `ComponentSerialization.STREAM_CODEC`.

## Payloads

| ID | Direction | Fields |
|---|---|---|
| `vanilla_plus_features:hello` | S2C | VarInt `protocolVersion` (= 1); byte `flags` |
| `vanilla_plus_features:list_request` | C2S | VarInt `requestId` |
| `vanilla_plus_features:list` | S2C | VarInt `requestId`; VarInt `count` (0 to 128); then `count` entries |
| `vanilla_plus_features:open` | C2S | byte `kind`; path; long `fingerprint` |
| `vanilla_plus_features:open_result` | S2C | byte `status`; Component `message` |

### hello

- **flags**
  - bit 0: opening shulker boxes is enabled
  - bit 1: opening ender chests is enabled
  - bit 2: nested opening is enabled
  - Other bits are 0.
- **When it is sent**
  - On join.
  - Again whenever one of those three server settings changes.
  - Only when `ServerPlayNetworking.canSend(player, hello)` is true, so clients that never registered the channel get nothing.
- **Client rules**
  - Treat the server as supporting the protocol only after receiving `hello` with `protocolVersion == 1`.
  - Forget it on disconnect.

### list entry

| Field | Type | Meaning |
|---|---|---|
| `kind` | byte | 0 = shulker box, 1 = ender chest |
| path | see below | where the item is |
| `display` | ItemStack | a copy of the item, for drawing only (see below) |
| `fingerprint` | long | echo this back in `open` |

`requestId` in `list` is the one from the `list_request` it answers.

`display` is a drawing copy, not the item itself. Since 1.1.1 a shulker box's contents are emptied in it: the `minecraft:container` component is present but holds no items, so a box full of written books or enchanted gear costs only its icon and name. Ender chest items have no contents to empty. Use `fingerprint` and the path to open the real item; the opened screen shows its real contents.

### path

| Field | Type |
|---|---|
| `stepCount` | VarInt, 1 to 4 |
| then per step: `container` | byte |
| then per step: `index` | VarInt |

| `container` | Meaning | `index` |
|---|---|---|
| 0 | player inventory | `Inventory` slot index: 0 to 35 (main inventory, hotbar 0 to 8) or 40 (offhand) |
| 1 | ender chest contents | ender chest slot, 0 to 26 |
| 2 | bundle contents | position in the bundle's `bundle_contents` list |
| 3 | shulker box contents | shulker box slot, 0 to 26 |

- The first step must be container 0 or 1. Container 1 is valid only as the first step.
- Each later step indexes into the item the previous step addressed: 2 for a bundle, 3 for a shulker box.
- The path ends at the shulker box or ender chest item itself.
- A path starting in the ender chest (container 1) is only accepted while the player carries an ender chest item reachable from their inventory: in the main inventory or offhand, directly or inside carried bundles or shulker boxes. Ender chests stored inside the ender chest do not count.
- Shulker boxes never sit inside bundles or other shulker boxes in vanilla, so a shulker box target always has exactly one step (in the inventory or the ender chest). Ender chest targets can be deeper.

### open_result

| `status` | Meaning |
|---|---|
| 0 | opened |
| 1 | unsupported or disabled (the kind is switched off, or the path needs nested opening and it is off) |
| 2 | stale: the item moved or changed since the list (fingerprint mismatch, item gone, wrong kind) |
| 3 | not allowed: no permission (for example a locked box), spectator, dead, rate limited, or no ender chest carried for a path into the ender chest |
| 4 | invalid request: unknown `kind` or a path that breaks the shape rules above |

- **message** is a short line the client may show, for example in the action bar.
- The server sends exactly one `open_result` per `open` it receives, rate-limited ones included.
- On status 0 the server also opens the screen through vanilla's normal open-screen packet. A screen the player had open is replaced without a close packet for it, so the mouse pointer stays where it is:
  - a shulker box opens vanilla's shulker box menu;
  - an ender chest opens vanilla's 3-row chest menu, titled `container.enderchest`.

## Fingerprint

- Opaque to the client. Don't compute or compare it; only echo it back.
- The server derives it from the target item and every item above it on the path, comparing item and components.
- It is only meaningful within one server run.
- `open` is refused with status 2 when the fingerprint no longer matches what the server finds at the path.

## Server limits

- At most 5 `list_request` and 5 `open` per second per player, in a sliding one-second window.
- An extra `list_request` is ignored (no reply).
- An extra `open` is answered with status 3.
- A `list` holds at most 128 entries. Inventory slots are listed in index order, then the offhand, then the ender chest contents, depth first.
- Paths are at most 4 steps deep.

## What the server guarantees while a box is open

These apply to every way of opening, not only this protocol:

- **Locked slots.** The opened item's own slot, and the slot holding any item it sits in, are locked: clicks, number-key swaps, offhand swap (F), drop (Q), double-click collect and shift-click into it are all refused.
- **Saved at once.** Every change to a shulker box's contents is written into the real item immediately, and every item above it is rebuilt.
- **Checked before every click.** Before each click the server checks that the target and every item above it are still the same stacks in the same places. If anything changed, the click is dropped without losing items and the screen closes.
- **Closing.** The screen closes on:
  - death
  - a dimension change
  - disconnect
  - switching to spectator mode
  - the feature being switched off
  - the holding container being broken or changed by hoppers or other players
- **Contents rules.**
  - A shulker box never goes into a shulker box.
  - A shulker box with a `lock` component needs its key in the main hand or offhand.
  - A box with unopened `container_loot` fills from its loot table when it is first opened.

## Extensions used only by Vanilla+ Features' own client

These are not part of the wheel protocol. Wheel clients can ignore them.

Crafting stations, which open from the inventory when the server has `openStations` on, are not part of the wheel protocol either: `hello` has no flag for them, `list` leaves them out, and `open` answers status 4 for any `kind` but 0 and 1.

| ID | Direction | Fields | Purpose |
|---|---|---|---|
| `vanilla_plus_features:return_to_inventory` | S2C | none | The player closed a box opened from the inventory screen; reopen the inventory. The server also uses "can send this" to detect the mod on the client. |
| `vanilla_plus_features:return_hint` | C2S | none | Sent just before an `open` made from the creative inventory, so the box returns there on close. |
| `vanilla_plus_features:open_station` | C2S | VarInt `inventoryIndex` (0 to 35, or 40) | Open the crafting table, stonecutter, smithing table, loom, cartography table or grindstone in that inventory slot. Sent for a right-click in the creative inventory, after `return_hint` when the inventory should come back on close. It counts towards the 5 `open` requests per second; a refusal comes back as an action bar line. The client knows whether stations open from `openStations` in `server_settings`. |
| `vanilla_plus_features:server_settings` | S2C | boolean `canEdit`; UTF-8 string (max 65536) JSON | The server settings and whether this player may edit them. Since 1.3.2 the JSON also has `temperInCharge` (true) while the server leaves to Temper what both mods do (`curseCleanser`, `penaltyReset`, `noRepairPenalty`, `diamondNetheriteRepair`, `grindEnchantments`); it isn't a setting. Since 1.3.3 `leftToTemper` comes with it, a list of what is left: `LIFT_CURSES`, `CLEAR_COST`, `KEEP_REPAIR_COST`, `DIAMOND_REPAIR` and `GRIND_ENCHANTMENTS` from Temper 0.3.0 on, and also `NO_ANVIL_LIMIT`, `SAVE_CROPS` and `SWIFT_FLIGHT` (`noAnvilLimit`, `featherFallingSavesCrops`, `swiftFlight` and `swiftFlightBookLoot`) from 0.4.0 on. |
| `vanilla_plus_features:update_server_settings` | C2S | UTF-8 string (max 65536) JSON | An operator's edited settings. The server checks the permission (operator level 2, or the singleplayer host) and clamps every value. Since 1.3.3 a setting that isn't in the JSON stays as it is on the server; before, it went back to its default. |
| `vanilla_plus_features:anvil_prices` | S2C | none | Since 1.3.3. Never sent. The server uses "can send this" to tell that the client's anvil screen shows prices from 40 levels on, and puts the price in the result's description for clients that can't receive it. |
| `vanilla_plus_features:villager_screen` | S2C | VarInt `containerId`; VarInt `entityId` | Sent just before the one-row chest screen that shows a villager's inventory opens: the client may draw that menu with the villager (entity `entityId`) beside it. The menu itself is vanilla's. |
| `vanilla_plus_features:opened_item` | S2C | VarInt `containerId`; VarInt `count` (0 to 64); then `count` VarInt slot indexes | Sent right after a box or ender chest opens from an item: the screen's container ID and the slots of that screen holding the opened item (empty when it isn't in that screen). The client adds its Close button and greys out those slots. The server also uses "can send this" to leave out the "Open now" line for this client. |
| `vanilla_plus_features:ride_leaves_hello` | C2S | VarInt `protocolVersion` (= 1) | Sent on join by a client that has riding through leaves. Until the server has it, that player's mounts collide with leaves as in vanilla, so a client without the mod is never pulled back. Unknown versions are ignored. |
| `vanilla_plus_features:ride_leaves` | S2C | boolean `enabled` | The server's "Ride through leaves" setting, sent on the hello and whenever it changes. The client only lets its own mount through leaves while this is true. |

## Versioning

A change to any field above means a new `protocolVersion`. Clients must not assume support for any version they don't know.
