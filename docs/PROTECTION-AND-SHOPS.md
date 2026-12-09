# Protection fields and shops

Protection fields (claims), physical item-currency shops and sign-based chest locks. They run entirely on the server with unmodified vanilla clients, as part of Vanilla+ Features since 1.3.0+26.4. Until then they were the standalone mod Vanilla Friendly Protection and Shop (mod ID `preciousstones`, last release 0.5.3+26.3), earlier named Precious Stones: Fabric; that mod is retired.

- **Switches.** "Protection fields" (`protection`) and "Shops and chest locks" (`shops`) are separate switches on the settings screen's "Protection and shops" page; both start on. What switching one off does is described in the main [README](../README.md#protection-fields-and-shops).
- **Settings.** The plain settings are on that page too. All of them, including field types, `disabledDimensions` and `unbreakableBlocks`, are under `protectionSettings` in `config/vanilla_plus_features-server.json`, in the same layout as the standalone mod's `config/preciousstones.json`. After editing the file, run `/protect reload`.
- **Data.** Claims, shop definitions, lock permissions and cluster membership are stored in `<world>/data/protection-shop.sqlite`, as before. SQLite is bundled with the mod; no database server or extra mod is needed. Back up the world with the server stopped.
- **Upgrading** from the standalone mod is covered in [UPGRADING.md](UPGRADING.md).

## Protection features

- One default diamond-block protection claim
- Sneak-to-activate placement, per-player `/protect on|off`, and optionally issued-stone-only field types
- UUID ownership, scoped per-player access, ownership transfer, and admin bypass
- Persistent world data across all dimensions
- Chunk-bucket spatial index for fast point and overlap lookups
- Absolute no-overlap placement and expansion checks, with automatic conflict visualization
- Mixed configured field stones that expand the same claim horizontally or vertically
- Expansion-stone persistence, shrinking on removal, and protection against removals that would split a cluster
- Every structural field stone remains protected even when a field is disabled
- Configurable individually owned unbreakable blocks
- Block break/place, shared-container, control-use, entity, crop, bucket, fire, fluid, explosion, piston, PvP, mob-damage, and mob-spawn protection
- Independent public-access controls for redstone use, doors/trapdoors, fence gates, and shared containers
- Ender chests and non-storage interfaces remain usable by everyone
- Toggleable, capped snitch logs on the regular protection claim
- Per-field toggleable protection flags, full status inspection, and player-specific access inspection
- Named field entry announcements with a saved, customizable introduction
- Player-private vanilla-particle boundary visualization with configurable long-distance delivery
- Fabric Permission API v1 support with vanilla operator fallbacks
- Dedicated-server and integrated-server lifecycle cleanup

## Physical shops

Attach a sign to an ordinary or trapped chest, or place a sign directly above the chest. Save these four lines:

```text
[Shop]
64 oak_fence
1 emerald

```

Leave line four blank to own the shop yourself, or type your own name. To create a shop for another player, put their name on line four on **first creation**. A unique beginning of their name, at least three characters, also works when it will not fit. The player must be online or known in the server's vanilla player cache. Ambiguous or unknown names produce a private error. The resolved UUID becomes the owner, the full name is filled in, and the person placing the sign does not retain access unless they are that owner. Later sign edits cannot transfer ownership.

- **Right-click (default mode):** buy the line-two quantity for the line-three currency.
- **Left-click (default mode):** sell the line-two quantity for the line-three currency.
- **Owner sneak-right-click:** edit the registered side of the sign.
- **Owner sneak-left-click:** break the shop sign to remove it.
- The owner opens and breaks the attached chest normally. Operators do not automatically bypass chest ownership; `/shop admin` explicitly enables their temporary override. Operators can sneak-right-click shop signs to update prices or the `[Server]` marker. With shop admin enabled, they can also manage locked signs.

When reverse trading is enabled, the same ratio applies in both directions. An ordinary shop uses its chest for both stock and currency. If either side lacks the required items, or the chest cannot fit the incoming payment after the outgoing stock is removed, the entire trade is rejected without changing inventories. Hoppers can insert and extract as usual. Both halves of double chests are protected; other players cannot attach an extra chest half to gain access.

Use vanilla names such as `oak_fence` or `minecraft:oak_fence`. If a name is too long, enter its beginning. Exact matches take priority, then the shortest matching complete item name; equally good matches are rejected with suggestions. The setup message confirms the full resolved item and currency, which remain stored independently of the visible abbreviation. Quantities may exceed a stack: up to 65,536 items and at most 1,024 stacks per trade. Extra items fill the customer's hotbar/main inventory first and then drop at their feet. Armor and offhand slots are left alone. Named, enchanted, damaged, filled, or otherwise customized ordinary stacks are excluded from trades. Shulker boxes are the exception: a shulker offer transfers its actual contents, name, and other components intact.

Successful trades send one `[Shop]` message to the customer and one `[Shop]` entry to the server console. Stock, currency, and other trade failures go only to that customer. A short four-tick debounce prevents duplicate hand/click packets from executing the same trade twice.

### Trade controls and sign titles

Two independent settings control default shop behavior. They are on the settings screen's "Protection and shops" page, and under `protectionSettings` in `config/vanilla_plus_features-server.json`:

```json
"shopTradeByHeldItem": false,
"shopBuyOnly": false
```

With `shopTradeByHeldItem: true`, hold the item you are offering in your **main hand** and click the sign. Either mouse button performs the same exchange: holding the bottom item buys the top item; holding the top item sells it for the bottom item. The required quantity comes from your main inventory/hotbar, so you only need one matching item in your hand to choose a direction. Empty hands, unrelated items and customized ordinary variants do not trade; filled/named shulkers match a shulker offer of their exact type/color. Offhand interactions cannot execute a second trade. Owner sneak-edit and sneak-break shortcuts remain available.

With `shopBuyOnly: true`, shops using the server default only allow buying the top item with the bottom item. Reverse selling is rejected before either inventory changes. This applies to ordinary and unlimited server shops, in either interaction mode. Explicit two-way `[Store]` and `[Barter]` titles override this default.

Change the sign's first line to override a particular setting for that shop:

| First line | Behavior |
| --- | --- |
| `[Shop]` | Follow both server config defaults. |
| `[Shop - Held]` | Require the offered item in the main hand, regardless of the configured interaction mode. |
| `[Shop - Click]` | Use right-click to buy and left-click to sell, regardless of the configured interaction mode. |
| `[Shop - 1 Way]` | Only allow buying the top item with the bottom item, regardless of the configured reverse-trade setting. |
| `[Vendor]` | Alias for `[Shop - 1 Way]`; use the configured interaction mode. |
| `[Store]` | Right-click buys, left-click sells; explicitly two-way even if the config is buy-only. |
| `[Barter]` | Require the offered main-hand item; explicitly two-way even if the config is buy-only. |
| `[All]` | Separate cluster marker: share storage across face-connected chests (see below). |
| `[Donate]` | Right-click gives the main-hand stack to the attached protected chest, with no payout. |

The long `[Shop - ...]` titles override only the setting they name: Held/Click still obey the configured buy-only restriction, and 1 Way still uses the configured interaction mode. Store and Barter explicitly choose both the interaction method and two-way trading. For trading titles, the two trade lines and owner/[Server] line stay the same. Existing shops can be updated by editing their title; ownership is preserved and the choice survives restart. Changing a title back to `[Shop]` restores server defaults. Signs are case-insensitive.

Change them on the settings screen, or edit the JSON and use `/protect reload`. Upgrading from 0.4.0 backs up the old configuration and adds the two new options as `false`, preserving previous click-based two-way trading.

### Donations

Place a sign attached to a chest, or directly above it, with `[Donate]` on the first line. Line 2 optionally specifies the accepted item, such as `oak_fence` or a uniquely/best-matched shortened name. Leave line 2 blank to accept anything. Line 3 automatically shows the right-click instruction. Leave the last line blank for your own ownership, or use a known player's name on first creation as with shops.

For example:

```text
[Donate]
oak_fence


```

This chest accepts oak fences only. The full resolved item ID is saved and confirmed at setup; the typed abbreviation stays on the sign. Matching item types can still carry custom names, enchantments, damage or contents. A different item is rejected without moving it. Edit or clear line 2 to change/remove the filter; shop admin mode does not bypass it. Existing donation signs without a filter continue accepting anything.

Right-click while holding an item in the **main hand** to donate that entire stack. There is no payout, reverse trade, or currency requirement. The full stack must fit: otherwise nothing moves and the donor gets a private error. Named, enchanted, damaged, and filled items keep their components. Left-click and offhand interactions do not transfer items. Successful donations produce one private `[Shop]` receipt and a console log entry.

A Donate sign protects its own chest and can share it with `[Lock]`/`[Locked]` signs. Trading and donation signs on one chest keep the same shop owner; lock signs may name other owners and add trusted players. All attached owners and lock lists combine; donating never grants opening, withdrawal, or destruction access. Owner sneak-edit and sneak-break still work. Donation chests must physically exist, have finite space, and never use server-shop item deletion.

### Server shops

An operator can put `[Server]` on the fourth line when creating or editing a shop:

```text
[Shop]
128 oak_fence
2 emerald
[Server]
```

Server shops buy and sell unlimited stock. They consume the customer's offered items and create the payout. Incoming currency/items are stored in the attached chest when there is room; excess is discarded to keep the shop unlimited. Without an attached chest, incoming items are discarded. Removing an attached chest removes its registration when no protected half remains; a chestless shop can be connected by placing a chest and resaving the sign. Non-operators cannot turn a normal shop into a server shop. The underlying owner UUID remains unchanged when an operator adds `[Server]`.

## Shared chest clusters

Put a **separate** sign on any chest in the group:

```text
[All]



```

The marker works like a lock: line four defaults to your name, or assigns another known player on first creation. Optional trusted names can go on the middle lines. Owners and attached lock lists combine across the cluster; shop owners always retain access. Its validated title is aqua and player names are green.

Every face-touching chest joins, including vertical connections and paths that turn. Edge/corner contact alone does not join. Normal and trapped chests, empty chests, and mixed contents work. The limit is **256 physical chest blocks**, equivalent to **128 double chests**, with each half counted once. A 3×3×4 solid arrangement contains 36 chest blocks and can hold 18 double chests.

Several shop signs can share the inventory. For example, one can offer `64 oak_log` for `1 diamond`, while another offers `64 oak_log` for `8 iron_ingot`. Both withdraw from the combined stock and deposit payment into available chest slots throughout the group. Items need no dedicated chest or sorting. Existing stacks fill before empty slots. Donation signs can use the shared capacity too. Opening a chest still opens its normal vanilla inventory.

You must have permission for every chest being connected. Shops sharing storage retain the same shop owner; adding a chest cannot bypass another owner's locks or claim protections. Hoppers continue to work. All connected chests, shop/lock signs and their supports have explosion protection.

Connections update when chests are added or removed. Each separated component with an `[All]` marker continues sharing; a component without one returns to the protection and inventory of its individual shop/lock signs. Removing the last `[All]` marker ends shared storage. Remaining local signs still protect their attached chests, and attached online players receive removal notifications. To change an `[All]` marker into another kind of sign, break and replace it.

The complete cluster and its boundary chunks must be loaded to set it up or trade. Unloaded chests retain their saved protection, and trades wait for the inventory to be available. Oversized creation and growth are rejected rather than silently counting only part of a cluster.

## Shulker storage and kits

Shulkers **inside regular shop chests** can supply ordinary stock and currency. This works for individual shops and `[All]` clusters. The mod does not use placed shulker boxes as shop containers and does not unpack boxes carried by customers.

Loose chest items are used first, then matching plain items inside stored shulkers. The source box stays in the chest with its remaining contents and other components preserved. Incoming payments go into physical chest slots, not into shulkers; a chest full of boxes still needs room for payment. Failed trades leave inventories and box contents unchanged.

To sell a kit, use the shulker type as the trade item:

```text
[Shop]
1 blue_shulker_box
4 diamond

```

Stock the chest with filled blue shulkers. The customer receives an actual stocked box with its contents and name intact; overflow drops the intact box. Selling back accepts the same shulker color/type with its contents preserved. Different kits of the same type are selected in inventory order, so keep a shop's stocked kits consistent or use different colors for different offers.

A box whose type appears as either side of the trade is handled whole; its contents are never also consumed for that trade. Other stored shulker types may supply stock. Unlimited `[Server]` shops copy a matching stocked shulker template without consuming it; without a matching template, the payout is an empty shulker.

## Chest locks

Attach a sign to a chest or place it directly above one:

```text
[Locked]
TrustedPlayer
AnotherPlayer

```

`[Lock]` is an alias for `[Locked]`. Either middle line may be blank. Leave the bottom line blank to own the lock yourself, or name another known player on first creation, with the same unique-prefix matching as shops. Assigning someone else does **not** add the creator. Later edits preserve the assigned owner. Middle-line names use full, case-insensitive Minecraft usernames.

Owners and listed players can open or break the chest, sneak-right-click a lock sign to edit its middle lines, and remove lock signs. Attach multiple lock signs to list more people; access combines every attached lock owner and listed name across both halves of a double chest. Existing attached players may add signs; strangers cannot grant themselves access. A lock can also share a shop/donation chest, and that shop’s owner always retains access even when absent from every lock sign. Shop offer signs remain editable/removable only under their shop-owner/operator/admin rules. Hoppers remain enabled.

Right-click a lock sign to see the full combined player list. Creating or editing a lock sends a private confirmation and a console audit with all names. Breaking a sign, chest, or support sends a console audit and notifies every attached online player, including those in other dimensions. Messages distinguish a fully unlocked chest from one still protected by remaining signs. Authorized block removal and command replacement clean up registrations; removing one double-chest half preserves locks on the surviving half. Explosions cannot destroy registered shop/lock signs, their chests, or supporting blocks.

Validated shop/alias titles turn **gold**, lock titles turn **aqua**, and owner/trusted-player names turn **green**. `[Server]` is **light purple**. Existing registered signs receive these colors when loaded; item/price text and the unregistered sign face are preserved. Invalid new signs do not receive validation colors from the mod.

Locks work outside claims. Inside a claim, existing claim protections still apply. The claim owner can target the claim and run:

```text
/protect toggle chestlocks
```

This toggles the claim's saved `containerAccessOpensLocks` setting, default **false**. When enabled, anyone permitted to open normal containers in that claim may also open shop and locked chests there. This includes public container access if `/protect toggle containers` has made containers public. Both halves of a double chest must satisfy the inheritance rule; for an `[All]` cluster, every connected chest must satisfy it. This never grants destruction, chest extension, sign editing, or shop ownership. Turn it off to restore owner/lock-list-only opening; existing chest menus are rechecked and closed when access is revoked.

## Messages and diagnostics

Two independent settings, both off by default, are on the settings screen and under `protectionSettings` in `config/vanilla_plus_features-server.json`:

```json
"debug": false,
"debugForOps": false
```

`debug` enables technical console diagnostics. `debugForOps` enables technical inspection details for vanilla operators without showing them to ordinary players. Useful feedback, command results, actionable errors, and successful shop audit entries remain available. Protection messages use `[Protection]`; shop and chest-lock messages use `[Shop]`. The old default `[PreciousStones]` prefix migrates automatically; deliberately customized prefixes are preserved.

Operators/administrators can override debug temporarily without editing or saving the config:

```text
/protect debug
/protect debug on
/protect debug off
/protect debug reset
/protect debug console on
/protect debug ops on
```

The bare command shows effective settings. `on`/`off` override both channels; `reset` returns them to the saved config. Add `console` or `ops` to control just that channel (`on`, `off` and `reset` all work). Overrides survive `/protect reload` and clear when the server stops. Operator chat diagnostics remain restricted to vanilla operators. Successful shop audit entries and actionable errors remain enabled even when technical debug is off.

Claim lists show readable field and dimension names. Internal type identifiers, UUID details, and namespaced dimension identifiers appear only when technical debug is enabled for that output: `debugForOps` for operator chat, or `debug` for console output. Command titles and message prefixes use vanilla text colors.

Shop and lock changes are saved immediately in SQLite transactions; dirty claim metadata is saved periodically and on shutdown. Actual chest contents remain in vanilla world files, and settings are in `config/vanilla_plus_features-server.json`. Database errors do not silently discard ownership. Back up the entire world with the server stopped, including `data/protection-shop.sqlite`. Moving signs with external editing tools does not transfer registrations. SQLite transactions cover metadata, not Minecraft’s separately saved item inventories.

## Basic use

The default config requires sneaking while placing a configured block to create a field. Placing it normally remains ordinary vanilla block placement.

Default field:

| Field | Vanilla block | Default size/purpose |
| --- | --- | --- |
| Protection Field | Diamond Block | Radius 10, height 15, general protection and toggleable snitching |

Sneak-place a configured field stone against a face of any structural stone in your claim to expand it. A horizontal attachment increases the horizontal radius by the **added stone variant's** `radiusIncreasePerAdditionalStone`. For default diamond blocks this is `5`, so the horizontal radius progresses `10 → 15 → 20` with successive horizontal additions.

Stacking a configured stone directly above or below a structural stone extends the claim's **top and bottom** by the **added stone variant's configured radius**, without increasing its horizontal radius. For example, adding a stone with radius `10` vertically raises the top by 10 blocks and lowers the bottom by 10 blocks. These are field stones, separate from `[All]` chest storage clusters.

Different configured stone variants can join one claim. The original anchor retains the claim's type, rules, and ownership; each added variant supplies its own horizontal or vertical growth amount. Face contact is required; diagonal contact alone does not count. An addition touching existing stones both vertically and horizontally counts as vertical. Expansion is cancelled if the larger boundary would overlap another claim, and the blocking claim is automatically visualized. Full-height fields already span the world's build height.

Breaking an added field stone removes its saved expansion bonus. A stone cannot be removed if doing so would split the remaining cluster or leave another stone outside the smaller claim. If the original stone is removed, the oldest remaining stone becomes the base and stops contributing its expansion bonus; the original claim rules and center remain. Expansion does not increase the number of claims counted against `maxPerPlayer`.

Operators can issue marked vanilla stones:

```text
/protect give city_protection 1
/protect give city_protection 4 PlayerName
```

Set `requireIssuedStone` to `true` on a field type if ordinary copies of its vanilla block must never activate it. Issued stones use only built-in item components (`CUSTOM_NAME`, `LORE`, glint, and `CUSTOM_DATA`), so vanilla clients understand them.

## Commands

Use `/protect`, `/protection`, or either root followed by `help` to open the protection help dialog. Both roots accept the same subcommands, including `helptext`, `debug` and `reload`. Only these roots are registered; update saved shortcuts that use the former names.

Protection help lists the server's currently configured field stones, sorted by display name. Each entry shows its display name, vanilla block, starting radius and height (or full-height behavior), horizontal growth per added stone, vertical growth amount, and activation requirements. Administrators also see each type's issuance command. The dialog and text help both use the live configuration, so `/protect reload` also refreshes this reference after settings change. The dialog scrolls when the list exceeds the screen height.

Use `/shop` or `/shop help` to open the shop help dialog. `/shop help 1` covers creation/trading, page `2` covers sign variations, page `3` covers ownership/server shops/locks, page `4` covers settings/diagnostics, and page `5` covers clusters/shulker kits. Topic buttons replace the current dialog. You can switch between shop/protection help, choose **Chat version**, or use **Close**/Escape. Dialogs use vanilla components and retain Minecraft’s standard custom-screen indicator.

For chat help, use `/shop helptext [1-5]`, `/protect helptext`, or `/protection helptext`. Chat and dialogs share the same topic groups, with blank space before each yellow heading, aqua command names, and gray explanations. Only the main heading carries the colored message prefix; a dashed divider separates the help from navigation, and dialog buttons are colored too. Help is private. Console commands automatically use text, since the console cannot display dialogs. Ordinary shop/protection feedback keeps its existing prefixes and colors.

Operators/administrators can run `/shop admin` to toggle shop administration for their player session. When enabled, they can open/break shop, donation, and locked chests and manage their signs; sneak-left-click removes a sign and sneak-right-click edits it. Run `/shop admin` again to restore normal permissions. It clears on disconnect/restart and does not modify ownership or grant another player access.

Targeting commands operate on the field stone being looked at, then fall back to the smallest field containing the player.

```text
/protect
/protect help
/protect helptext
/protect info [player]
/protect info field <field-id>
/protect fields [page]
/protect on|off
/protect allow <online-player> [level]
/protect remove <online-player> [level]
/protect allowall <online-player> [level]
/protect removeall <online-player> [level]
/protect allowed
/protect visualize [field-id]
/protect enable|disable
/protect toggle <flag>
/protect toggle announce [on|off] [prefix...]
/protect setname <name>
/protect changeowner <online-player>
/protect snitch [clear]
/protect delete [field-id]
/protect give <type> [count] [online-player]
/protect list
/protect reload
/protect debug [console|ops] [on|off|reset]
/shop help [1-5]
/shop helptext [1-5]
/shop admin
```

Field IDs can be abbreviated to their first eight UUID characters. Enable operator debug to see internal IDs in claim listings; `/protect info field <field-id>` explicitly selects a field by ID.

### Inspecting a claim

Use `/protect info` while looking at a field stone or standing in the claim. It shows the field's current settings and every protection flag with its effective on/off status. For action protections, **on** means untrusted players are restricted; **off** makes that action public. Other settings, such as announcements and snitch logging, describe their own enabled behavior.

Use `/protect info thenathe` with a full player name to inspect that player's effective permissions in the same claim. This accounts for owner access, explicit grants, public actions, and applicable bypass permissions. Offline players show saved claim access; checking live permission overrides requires that player to be online. Chest-lock inheritance is shown separately: claim access can permit opening when enabled, while shop ownership and attached lock signs still control chest destruction and sign editing.

### Field entry announcements

Name the claim, then turn on its announcement with the text to place before the name:

```text
/protect setname Oakvale
/protect toggle announce on Welcome to
```

A player entering this field privately sees **[Protection] Welcome to Oakvale**. The message uses the current field name, so renaming the field updates future announcements. The toggle and introduction are saved per field. Remaining inside the same field does not repeat the message.

```text
/protect toggle announce
/protect toggle announce off
/protect toggle announce on
/protect toggle announce Welcome to
```

The bare command swaps on/off. An explicit `on` or `off` sets that state; leaving out the introduction keeps the saved text. With no saved introduction, the message contains only the field name. Supplying only an introduction also swaps the current state, so use `on Welcome to` when you want to guarantee announcements are enabled. Manage announcements as the claim owner or an administrator.

### Boundary visualization

`/protect visualize` shows a temporary outline only to you. Long-distance particle delivery is enabled by default so larger claims do not disappear around 32 blocks. On the settings screen it is "Long-distance outlines"; in `protectionSettings` in `config/vanilla_plus_features-server.json`, use:

```json
"visualizationLongDistance": true
```

Set it to `false` to restore normal-distance delivery, then run `/protect reload`; rebuilding the mod is unnecessary. The server's particle sending limit is 512 blocks when enabled and 32 blocks when disabled. This is a delivery limit, not a guarantee of visibility through terrain or at every client rendering setting. Larger outlines use spaced particles to bound the work, and the existing `visualizationSeconds` setting controls their duration.

### Per-player allow levels

Omitting the level keeps the original full-trust behavior: `/protect allow PlayerName` is the same as `/protect allow PlayerName all`. Levels accumulate, so the same player can be granted several separately. `/protect remove PlayerName <level>` removes only that level; omitting the level removes all access. `allowall` and `removeall` apply the selected level to every claim you own.

| Level | Grants |
| --- | --- |
| `all` | Every level below |
| `build` | Place/break blocks, use buckets, and trample farmland |
| `use` | Buttons, levers, pressure plates, and other redstone controls |
| `doors` | Doors and trapdoors |
| `gates` | Fence gates |
| `containers` | Shared block storage, container vehicles, and sneak-opened mount storage |
| `entities` | Interact with or attack protected non-player entities, including normal vehicle boarding |
| `pvp` | Attack players where the claim's PvP protection is enabled |

Examples:

```text
/protect allow Alex doors
/protect allow Alex containers
/protect remove Alex containers
/protect allowall Alex build
```

Access never grants ownership. Only the owner or an administrator can alter structural field stones, rename/toggle/delete a claim, manage its allow list, transfer it, or read/clear its snitch log. Ender chests remain available to everyone.

## Permissions

Fabric API supplies the permission interface. LuckPerms for Fabric can override these nodes when installed, but it is optional.

- `preciousstones.create` — create configured fields; default `true`
- `preciousstones.command.use` — reserved normal-command permission; default `true`
- `preciousstones.bypass` — bypass protections; defaults to vanilla admin permission
- `preciousstones.admin` — use give/list/reload and manage other players' fields; defaults to vanilla admin permission
- A field's `requiredPermission` may name an arbitrary permission such as `preciousstones.claims.vip`

## Configuration notes

Each entry in `fieldTypes` selects one existing vanilla block and its geometry, growth amount, protection flags, and toggleable flags. One block cannot represent two field types, and a field block cannot also appear in `unbreakableBlocks`.

The default claim supports these convenient toggle aliases:

```text
/protect toggle use
/protect toggle doors
/protect toggle gates
/protect toggle containers
/protect toggle snitch
```

An enabled protection toggle denies that action to players without the matching allow level. Turning a toggle off makes that action public. Owners and players with the bypass permission retain full access. `use` covers buttons, levers, pressure plates, redstone wire configuration, repeaters, comparators, daylight detectors, note blocks, and bells. `doors` covers doors and trapdoors. `gates` covers fence gates. `containers` covers shared block storage, container boats and minecarts, and sneak-opened mount storage. Ender chests and player-local or non-storage interfaces are always available.

Important global settings include:

- `preventPlaceEverywhere` and `preventBreakEverywhere` for land-claim mode
- `disabledDimensions`
- `inspectionItem`
- `publicFieldInfo`
- `autoVisualizeOnCreate` and `autoVisualizeOnConflict`
- `visualizationLongDistance` (default `true`; reloadable)
- `visualizationSeconds` and `maxSnitchEntries`

Configuration is JSON and should use namespaced identifiers such as `minecraft:diamond_block`.

The standalone mod started fresh metadata in SQLite with its 0.5 release. Earlier `preciousstones-fields.json` and `preciousstones-shops.json` test files are still left untouched and not imported. Recreate test claims and resave shop/lock signs as needed. Vanilla blocks, chest contents, and the existing JSON configuration are preserved.

## Current compatibility boundary

The original Bukkit plugin grew into a very large platform. These legacy subsystems remain outside this protection and physical-shop release:

- Virtual-money economies, rental signs, and Vault compatibility
- Grief rollback journals
- Forester/fencing generation
- Field teleport networks and structure translocation
- Client-specific hidden/masked stones
- Legacy database import, MySQL, Dynmap, clans, and old Bukkit integrations
- Every historical flag modifier and event edge case

Those can be added on top of the field engine without Polymer.

## Attribution and clean-room status

Protection and shops were independently implemented for Fabric using public behavior documentation. The original PreciousStones repository does not publish a detected software license, so its Java source, language files, artwork, and configuration were not copied into this project.

Architectural comparison also used the MIT-licensed [Get Off My Lawn ReServed](https://github.com/Patbox/get-off-my-lawn-reserved) project by Draylar, Patbox, and contributors. No Polymer code or dependency is included.
