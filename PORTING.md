# Porting notes: JJ Coin 1.0.5 (1.12.2) to 1.20.1

Source: the JJ Coin 1.12-1.12.2-v1.0.5 jar, decompiled with Vineflower 1.12.0 (`..\src`, outside this project).

## Map of the code
| 1.12.2 | 1.20.1 |
|---|---|
| `items/ItemCopperCoin` ... `ItemDiamondCoin`, `ModItems` | `item/CoinItem` (value + tooltip colour), `ModRegistry` |
| `blocks/BlockCoffer`, `ModBlocks` | `block/CofferBlock` |
| `tileentity/TileEntityCoffer` | `block/CofferBlockEntity` (lid, open/close sounds) |
| `container/ExtendedItemStack`, `ExtendedItemStackHandler` (10 ItemStacks per slot) | `coffer/CofferStorage` (one coin kind + a count per pile) |
| `container/ContainerCoffer`, `SlotExtended` | `menu/CofferMenu`, `menu/CofferSlot` |
| `gui/GuiCofferContainer`, `GuiContainerExtended` (a copy of GuiContainer), `renders/RenderItemExtended` | `client/CofferScreen` |
| `renders/RenderCoffer` | `client/CofferRenderer` |
| `capabilities/CofferCapability` (player capability holding the coffer position) | `coffer/CofferRegistry` (world saved data) |
| `handler/EventsHandler` | `CommonEvents`, `CoinItem` tooltip |
| `handler/GuiHandler`, proxies | `NetworkHooks.openScreen`, `client/ClientSetup` |
| `commands/CommandCoin` | `command/CoinCommand` (Brigadier) |
| `commands/CommandOwn`, `/coin test` | removed: they only kicked the player with the message "ciao" (debug leftovers) |
| `util/VersionChecker`, `network/PacketSettingAlClient`, `util/ModConfig` | removed (update and announcement chat messages from JdiJack's GitHub) |
| `util/Utils` (Mojang API lookups), `handler/DataStorageHandler` (reading player .dat files) | removed: the coffer table and the server's profile cache replace them |
| `assets/jjcoin/lang/lang/*.lang` | removed: JJ Meteor translations left in the jar by mistake |

## Coffer screen
A pile can hold more than a stack, which vanilla slots can't sync (counts travel as a byte). The server reports
each pile as up to one stack, which tells the client the coin kind, and sends the real count through a data slot.
Clicks on piles are handled by `CofferMenu` (same rules as 1.12.2 `ContainerCoffer.slotClick`); vanilla slot code
never moves items in or out of a pile. The 1.12.2 client got every coffer's contents in its block update; now only
the owner's open screen receives them.

The coffer texture uses the pre-1.15 chest layout, so `CofferRenderer` rebuilds the 1.12.2 `ModelChest` boxes
with its upside-down transform instead of using the modern chest model. **Check the lid in game.**

## Behaviour changes
- **One coffer per player, in any dimension.** 1.12.2 only linked coffers placed in the Overworld; one placed
  elsewhere could not be opened by anyone. A coffer with no owner (placed by `/setblock`, or unlinked) belongs to
  the next player without a coffer who opens it.
- **Stale links fixed.** 1.12.2 kept the link after a coffer vanished without being broken by its owner (e.g.
  `/setblock`), so the player could never place another. The table now drops links whose coffer is gone.
- **`/coin coffer remove`** was limited to two hard-coded UUIDs (JdiJack's accounts) and only cleared the link;
  it now needs operator permission, and the coffer becomes ownerless.
- **`/coin balance <player>`** works for offline players through the server's profile cache, instead of the
  Mojang web API or player .dat files.
- **Breaking:** non-owners can't start mining it at all (1.12.2 only cancelled the break at the end); operators may.
- **Hoppers and pipes:** insert only. 1.12.2 also let other mods take coins out of the sides.
- **Shift-click from a pile** moves as much as fits in the inventory, not one stack.
- **Q / middle click** on a pile drop one coin or a stack / give a creative stack (1.12.2 behaviour was undefined).
- **Recipes** are now shapeless (same result: one coin into ten of the next one down).
- The coffer drops itself with its custom name (1.12.2 lost the name).

## Additions
- **Coin purse** (`item/CoinPurseItem`): opens the user's own coffer remotely. A remote screen skips the distance
  check and the lid/sound, closes if the purse leaves the inventory or the coffer is removed, and holds a short
  chunk ticket (refreshed every tick) so the coffer stays loaded. Original texture (not derived from vanilla's).
- **Raiding config** (`JJCoinConfig`, server config, all off by default): non-owners may break coffers (slower,
  configurable), optionally open them, and optionally blow them up; a raided coffer drops `loot_percent` of its value
  as the fewest coins; the owner gets a chat alert (at most every 10 seconds per coffer). While a raider mines or
  loots a coffer (and `purse_lock_seconds` after), the owner's coin purse can't open it, so it can't be emptied remotely.
- **Mob coin drops** (`loot/AddTableModifier`, a global loot modifier): hostile mobs killed by a player roll
  `jjcoin:coin_drops/<tier>` loot tables; mobs are picked by entity type tags. All data-driven.
- **More server config:** hopper/pipe insertion toggle; coin purse on/off, cross-dimension, maximum distance and
  cooldown; permission levels for `/coin balance <player>` (now operators by default; 1.12.2 allowed everyone) and
  `/coin coffer remove`.
- **Teams** (`team/Teams`): owners' teammates can open their coffers and are never raiders, and get raid alerts.
  FTB Teams and Open Parties and Claims are reached by reflection (no compile or runtime dependency; an API mismatch
  only disables that integration with a warning); vanilla scoreboard teams are optional; other mods can register more.
