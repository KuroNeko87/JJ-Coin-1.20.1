# JJ Coin: 1.20.1 port (unofficial)

Unofficial port of [JJ Coin](https://github.com/JdiJack/JJ-Coin) by **JdiJack** to **Minecraft 1.20.1 / Forge 47.3+**.
This port is not affiliated with JdiJack, so please report bugs in [this repo's issues](https://github.com/KuroNeko87/JJ-Coin-1.20.1/issues), not to them.

**Status:** alpha (`2.0.0-alpha.1`). Not yet tested in game.

Four coins, each worth ten of the one below: **copper** (1), **silver** (10), **gold** (100) and **diamond** (1000).
They stack to 50, and a coin can be crafted into ten of the next one down.

The **coffer** is a personal bank. Each player can place one; only its owner and their teammates can open it, and
only the owner can break it (operators can too), explosions and the Wither can't, and hoppers can put coins in but never take them out. Its 27 slots
hold 500 coins each, and the screen shows the total value at the top right. Breaking it drops the coins.

The **coin purse** (new in this port) opens your coffer from anywhere, even from another dimension. It is not
linked to a coffer: whoever uses it opens their own, so a lost or stolen purse gives nothing away. The screen stays
open while the purse is in your inventory, and the coffer's chunk stays loaded meanwhile. Crafted from a string
over leather in a cup shape:
```
 S       S = string
L L      L = leather
 L
```

Neither the coins nor the coffer have a crafting recipe, as in the original. Coins drop from hostile mobs killed by a
player (see below), and can also come from a shop/quest mod or commands. The coins are tagged `jjcoin:coins`.

## Mob coin drops (datapack)
Only mobs killed by a player drop coins; Looting helps. Defaults:

| Tier | Mobs (entity type tag) | Drops (loot table) |
|---|---|---|
| common | zombies, skeletons, spiders, creepers, phantoms, pillagers, guardians... (`#jjcoin:coin_drops/common`) | 33% chance of 1-3 copper |
| elite | witches, illagers, endermen, blazes, wither skeletons, ghasts, piglin brutes, ravagers, shulkers (`#jjcoin:coin_drops/elite`) | 3-8 copper, 25% chance of 1-2 silver |
| boss | Wither, elder guardian, Warden (`#jjcoin:coin_drops/boss`) | 5-10 silver, 2-5 gold, 5% chance of a diamond coin |

To change them with a datapack:
- **Which mobs:** add mobs (modded too) to `data/jjcoin/tags/entity_types/coin_drops/<tier>.json`, or replace
  the list with `"replace": true`.
- **How many:** override `data/jjcoin/loot_tables/coin_drops/<tier>.json` (an ordinary `minecraft:entity` loot table).
- **New tiers or conditions:** add a `data/<ns>/loot_modifiers/*.json` of type `jjcoin:add_loot_table`
  (`conditions` + `table`) and list it in `data/forge/loot_modifiers/global_loot_modifiers.json`.
- **Off:** override the three tags with `{"replace": true, "values": []}`.

The Ender Dragon has no death loot in vanilla, so it can't drop coins this way.

## Server config
`world/serverconfig/jjcoin-server.toml` (copy it to `defaultconfigs/` to apply to new worlds):
```toml
[coffer]
automation_insert = true          # hoppers/pipes may put coins in (never take them out)

[coin_purse]
enabled = true
cross_dimension = true            # open a coffer in another dimension
max_distance = 0                  # blocks, same dimension; 0 = unlimited
cooldown_seconds = 0

[teams]                           # teammates can open each other's coffers (not break them)
enabled = true
ftb_teams = true                  # each only used if that mod is installed
open_parties_and_claims = true
vanilla_teams = false             # /team scoreboard teams

[commands]                        # 0 = everyone, 2 = operators, 4 = server owner
balance_others_permission = 2     # /coin balance <player> (1.12.2 allowed everyone)
coffer_remove_permission = 2      # /coin coffer remove <player>
```

## Teams
With FTB Teams or Open Parties and Claims installed (or vanilla `/team` teams, if turned on), players in the owner's
team can open the owner's coffer and move coins in and out. They can't break it, their coin purse still opens only
their own coffer, they never count as raiders, and they get the raid alerts too. Neither team mod is required.

## Raiding (PvP servers)
Off by default. In the same file:
```toml
[raiding]
enabled = false              # other players may break coffers; the coins drop
break_time_multiplier = 5.0  # raiders take this many times longer to break one
loot_percent = 100           # % of the coffer's value that drops when raided; the rest is lost
raiders_can_open = false     # also let them open it and take coins directly
explosions = false           # TNT and creepers can destroy coffers (the Wither still can't)
notify_owner = true          # tell the owner (if online) who is raiding which coffer
purse_lock_seconds = 30      # while a raid is going on, and this long after, the owner's purse can't reach the coffer
```
A raided coffer's owner can place a new one. The coin purse always opens only your own coffer, and while someone is
mining or looting it the owner has to defend it in person: the purse is locked and an open purse screen closes.

## Commands
| Command | Who | What |
|---|---|---|
| `/coin` | everyone | help |
| `/coin balance` | everyone | total value in your coffer |
| `/coin balance <player>` | `balance_others_permission` (operators) | another player's (online or not) |
| `/coin coffer` | everyone | where your coffer is |
| `/coin coffer remove <player>` | `coffer_remove_permission` (operators) | unlink a player's coffer so they can place a new one |

## For other mods
`Teams.register(provider)` adds another team system. `CofferRegistry.get(server).find(server, playerUuid)` gives a player's coffer; `CofferBlockEntity.deposit(value)`
and `withdraw(value)` add or take coins by value (in copper) and give change.

## Building
Requires a Java 17 JDK (`gradle.properties` points at the one bundled with the Metallurgy port).
```
gradlew build        # jar in build/libs/
gradlew runClient
gradlew runServer
```

## Credits
Original mod, models and textures by JdiJack. Port by KuroNeko87, with the code written with AI assistance
(Claude by Anthropic) under KuroNeko87's direction. The coin purse texture is new.

## Licence
GPL-3.0, the same as the original (see [`LICENSE`](LICENSE) and [`NOTICE.txt`](NOTICE.txt)).
See [`PORTING.md`](PORTING.md) for what changed from 1.12.2.
