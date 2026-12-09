# Chalk

Chalk marks for players with unmodded clients: arrows and crosses drawn on block faces in sixteen colors, with
glow chalk for dark places. Part of Vanilla+ Features since 1.3.0+26.4; until then it was the standalone mod
Vanilla Chalk (mod ID `vanilla_chalk`, last release 1.0.1+26.3), which is retired. Worlds, items and settings
from it carry over; see [UPGRADING.md](UPGRADING.md).

The switch and settings are on the settings screen's "Chalk" page, and in `config/vanilla_plus_features-server.json`:

| Setting | File name | Default | Meaning |
| --- | --- | --- | --- |
| Chalk | `chalk` | on | The whole feature. Off: see the main [README](../README.md#chalk). |
| Particles | `chalkParticles` | on | A puff when drawing and a colored dust cloud when erasing (Chalk's EmitParticles). |
| Water washes marks away | `chalkWaterRemovesMarks` | off | Whether water flowing into a mark's space removes the mark. |
| Seen from | `chalkViewDistance` | 48 | How far away, in blocks (8 to 512), players see marks. Clients scale it by their Entity Distance setting. |
| Glow marks give light | `chalkGlowLight` | on | Glow marks place an invisible light block in their own space. |
| Light level | `chalkGlowLightLevel` | 7 | Level of that light, 1 to 15. |

A light block is only placed in empty air and only removed by the mark that placed it, so other blocks are never
replaced. Like any light block, it stops flowing water at its edge (water doesn't flow into waterloggable blocks);
a water source placed into it waterlogs it and the mark stays. Changing the level affects new glow marks; existing
lights keep theirs.

## Playing

- **Craft chalk** from two calcite. Add a dye for colored chalk, a glow ink sac for glow chalk, or both.
- **Draw** by using chalk on a block face. Click near an edge for an arrow pointing that way, near a corner
  for a diagonal arrow, or in the middle for a cross. Drawing on a face that already has a mark replaces it.
  Each drawing uses one of the stick's 64 uses (none in creative).
- **Glow chalk** marks stay bright in the dark, and also light their spot a little (a vanilla light block,
  level 7 by default).
- **Erase** a mark by punching the face it's on. The block isn't mined; punch again to mine it. Sneaking
  and using an empty hand on the face also erases it, which is the easy way in creative.
- **Recolor or make glow** in any crafting grid: one chalk plus a dye, a glow ink sac, or both. The dye
  replaces the color, glowing chalk stays glowing, and the stick keeps its wear, name and anything else
  on it. Converting doesn't repair it. Two worn sticks of the same chalk combine like tools.

| Ingredients | Result |
| --- | --- |
| Two calcite | White chalk |
| Two calcite + red dye | Red chalk |
| Two calcite + glow ink sac | White glow chalk |
| Two calcite + red dye + glow ink sac | Red glow chalk |
| White chalk + red dye | Red chalk |
| Red chalk + blue dye | Blue chalk |
| White chalk + red dye + glow ink sac | Red glow chalk |
| Red chalk + blue dye + glow ink sac | Blue glow chalk |
| Any ordinary chalk + glow ink sac | Glow chalk of the same color |

The same rules apply to every dye color.

**Glow chalk** shows three aqua bands across the stick in the inventory, so it's easy to tell from plain
chalk of the same color.

Marks need a full face to sit on and an empty space in front of it (air, or a light block). They go away
when the block behind them is mined, blown up, pushed by a piston or replaced by something without a
full face, and when a block is placed or pushed into their space. Water flowing over a mark leaves it
alone unless the server says otherwise. Marks never drop anything. Spawn protection, adventure mode and
other build restrictions apply to drawing and erasing just as they do to placing and mining.

## Commands

`/chalk give <targets> <color> [glow] [count]` gives chalk, for operators of level 2 or higher (the same
as `/give`):

- `color` is one of the sixteen dye names (`white`, `light_blue`, `black` and so on); tab completion
  lists them.
- `glow` is `true` or `false`, `false` if left out.
- `count` is 1 if left out. Chalk doesn't stack, so this gives that many separate sticks, at most 100
  per player in one command (vanilla's `/give` limit of 100 stacks).

Examples: `/chalk give @s red`, `/chalk give @a light_blue true`, `/chalk give Steve white false 5`.

The chalk is the same as crafted chalk, item for item. It goes into the inventory, and whatever doesn't
fit drops at the player's feet, with the same messages as `/give`. The command runs on the server, so it
works for players without the mod, tab completion included.

## Creative menu

Players who also have Vanilla+ Features on their own client find all 32 chalks (16 colors, plain and glow)
in the **Tools & Utilities** creative tab, after the brush. Searching the creative inventory for "chalk"
finds them too. Taking one gives a normal chalk, the same as a crafted one.

Players without the mod see the creative menu unchanged. Minecraft builds that menu on the player's
own computer, so a server can't add to it. They can use `/chalk give` instead.

## Coming from Chalk

Worlds that used the original Chalk 3.2.0, on its own or inside Vanilla++, convert as they load, with
nothing to run by hand:

- Every `chalk:<color>_chalk_mark` and `chalk:<color>_glow_chalk_mark` block becomes a chalk mark on
  the same face, with the same color and the same arrow or cross. The block itself becomes air, or a
  light block for glow marks when lights are on. The server log says how many marks each chunk had.
- Every `chalk:<color>_chalk` and `chalk:<color>_glow_chalk` item becomes chalk of the same color
  and glow, keeping its wear, name, enchantments and other data: in inventories, ender chests,
  containers, shulker boxes and bundles (at any depth), item frames, dropped items and anywhere else
  items are saved.

Make a backup first, as for any mod change. Each chunk and player is converted when it is loaded and
saved in the new form the next time the game saves it; until then the old data stays on disk and is
converted again on the next load, with the same result. Remove Chalk, the Colorful Addon and Vanilla++
from the server before adding Vanilla+ Features; Fabric refuses to start with them together. This
conversion runs even while the chalk switch is off, so no original Chalk data is ever left unreadable.

## How it works

Vanilla clients disconnect when the server names a block or item they don't know, so chalk registers
none:

- **Chalk** is a flower banner pattern carrying data components: its own model and name, 64 durability,
  and a `vanilla_chalk` entry in custom data recording its color and glow. The banner-pattern component is
  removed, so it can't be used in a loom, and the base item is no crafting ingredient.
- **Marks** are stored with the chunk they're in (Fabric data attachments), keyed by block and face. Players
  see them as item display entities that exist only in packets, sent with each chunk and removed when the
  chunk is dropped; the server keeps no real entity and does no per-tick work for them. Glow marks render at
  full brightness.
- **Recoloring** uses a recipe serializer, which Minecraft doesn't send to clients.
- **`/chalk give`** uses only argument types vanilla clients know, with the color suggestions supplied
  by the server, and hands the chalk to vanilla's own `/give` code for the inventory, drops and messages.
- **The creative entries** come from the client entrypoint (Fabric API's creative tab events). A
  dedicated server never loads it.
- **The switch.** Recipes carry a data pack condition, `vanilla_plus_features:feature_enabled`, so they load
  only while chalk is on; switching it reloads the data packs. Mark displays are sent or removed for every
  player at once. A player who joins while chalk is off has the chalk recipes taken out of their recipe book
  by Minecraft, which logs `Tried to load unrecognized recipe: ... vanilla_chalk:... removed now` for each one.
  Crafting chalk works again as soon as the switch is back on.
- **Cleanup** notes block changes next to marks and checks just those marks at the end of the tick.
