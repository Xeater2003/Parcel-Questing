# Developing and testing Parcels Questing

Team contracts for the Parcels & Co. modpack (Minecraft 1.21.1, NeoForge). The design is in [docs/PLAN.md](PLAN.md). Phases 1 (core), 2 (mail loop), 3 (computer), 4 (boxes, machines, drone), 5 (voice lines), 6 (integrations) and 7 (art) of 8 are built.

## Build and run

Needs Java 21 (set `JAVA_HOME` to it). On Windows use `gradlew.bat`.

- `./gradlew build` makes `build/libs/parcels_questing-<version>.jar`
- `python3 tools/convert_tasks.py` converts the pack's old quests into `run/config/parcels_questing`
  (it looks for `../Delivery-Reincorporated`; use `--in <folder>` otherwise)
- `./gradlew runClient` starts the game
- `./gradlew runGameTestServer` runs the tests: a fake player creates a party and plays through the features

The mod needs NeoForge 21.1 and FTB Teams (with FTB Library and Architectury). JEI and Jade are optional.

## Try it in game

Create a world with **cheats on**, then `/ftbteams party create Testers`. You get a mailbox, its post and a bulletin board,
and a starter parcel (envelopes and parcels) is waiting in the mailbox.

1. Place the post, put the mailbox on top, and place the board.
2. Wait a minute, or run `/parcels tick offer`, and take the envelope from the inbox. Right-click it, then right-click the board with the contract.
3. Put the wanted items in the outbox, loose or in a parcel. They go in the morning, or now with `/parcels tick mail`.
4. The reward arrives in the inbox.

Testing commands (`[team]` is optional; `/pq` works too):

| Command | Does |
|---|---|
| `/parcels quest give, offer, complete, fill, reset, info, tree <quest>` | one contract |
| `/parcels quest complete-until <quest>`, `complete-level <n>`, `complete-all` | jump ahead (no reward parcels) |
| `/parcels xp add/set <n>`, `level set <n>`, `balance add/set <n>` | team numbers |
| `/parcels tick offer/mail`, `letter <quest>` | mail |
| `/parcels tick daily`, `rush expire <quest>` | daily contract, rush orders |
| `/parcels friendship list`, `friendship add <trader> <amount>` | trader friendship |
| `/parcels reply <quest> [1-3]` | answer a trader |
| `/parcels teams`, `backup`, `load <name>`, `reload` | admin |

### The computer (level 10)

1. `/parcels level set 10`: a parcel with a computer arrives in the mailbox.
2. Place it. It needs FE power; in the dev game, look at it and run `/parcels charge`.
3. Right-click it for Mail, Shop, Notes and Log. `/parcels tick offer` sends a contract e-mail now.
4. Shop orders arrive next morning, or now with `/parcels tick shop`.

The pack's shop offers are all items from other mods, so the shop is empty in the dev game.

Also: `/parcels mail send quest|offer|text|congratulations`, `mail clear`, `shop unlock-all`, `endgame on|off`.

### Boxes, machines and the drone

Everything is in the "Parcels & Co." creative tab, and craftable.

- **Cardboard boxes and barrels** hold items or one fluid and keep them when broken. Handing one in (mailbox or drone) hands in what's inside.
- **Packager:** fills the box or barrel in its middle slot from its item slot or its tank.
- **Energy Liquifier:** turns FE into Liquid Energy, or back with the `<->` button.
- **Drone pad:** needs open sky and power. Put in a single item, or a box or parcel full of them; what no contract needs comes back in "Returned".
- **Upgrades** make all three faster.

Testing: `/parcels charge` (the machine you look at), `drone finish`, `box fill <item> <count>` and `barrel fill <fluid> <mB>` (held one).

### Voice lines

Record mono `.ogg` files (lower case names) and put them in `config/parcels_questing/voices/`, for example
`voices/gug/dirt_snack.ogg` (in the dev game: `run/config/...`). No rebuild is needed; press F3+T if the game is running.

Then pick them in the quest editor (the **Voice** section of a quest), which saves to `voices/voice.json`, and run
`python3 tools/convert_tasks.py` to merge that into the mod's quest files. `/parcels voice play <quest or trader id>` tests a line.

Contracts with a voice show a Play button. Auto-play and volume are in `parcels_questing-client.toml`.

### Integrations and polish

- **Welcome screen:** shown on a player's first join without a party. `/parcels welcome` opens it again.
- **JEI:** a Computer Shop category, a Liquifying category, box and barrel notes. On a contract, hover a wanted item or
  reward and press **R** (how to make it) or **U** (what uses it).
- **Jade:** machine energy and fluid, and which team owns a block.
- **Advancements:** levels, the computer age, accepting a contract on the computer.
- **Sounds:** our own sound events, built from vanilla sounds in `assets/parcels_questing/sounds.json` for now.
- **Config:** `parcels_questing-server.toml` (computer level, timers, energy costs, speeds, hand-in time).

Trader skins go in `config/parcels_questing/skins/<skin>.png` (in the dev game: `run/config/...`). Without one, Steve is shown. Anyone can drop in their own (slim model); contracts show it as a 3D figure that watches the mouse.
Textures and models are our own: run `python3 tools/make_art.py` to redraw them (tier 1 barrel keeps the vanilla look).

The computer wallpaper and icons are drawn by `python3 tools/make_gui_art.py`.

Barrel textures and models for tiers 2-6 are drawn by `python3 tools/make_block_art.py`.

## Layout

| Folder | What's in it |
|---|---|
| `src/main/java` | the mod |
| `src/main/resources` | models, textures, recipes, advancements, translations |
| `src/gametest` | in-game tests, not part of the jar |
| `tools` | quest conversion and the scripts that draw our art |
| `docs/PLAN.md` | the design |

## License

All Rights Reserved.
