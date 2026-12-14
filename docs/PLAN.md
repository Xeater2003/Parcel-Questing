# Parcels Questing — build plan

A plan for building **Parcels Questing**, the questing mod for the **Parcels & Co.** modpack (Minecraft 1.21.1, NeoForge), from scratch.

Read this whole file before writing any code.

## 0. Ground rules for whoever builds this

- **Clean room.** This is a new mod written from this description only.
  - Do **not** open, copy, port or paraphrase code from `Delivery-Questing-2`, `delivery-questing` or `delivery-inc` (all by other authors, All Rights Reserved).
  - Do not copy their textures, models, sounds, text or names either.
  - The behaviour below is a description of game mechanics; the code, art, wording and names must be our own.
- **Our own names.** Don't reuse the old mod's brand names ("Delivery", "Minazon", "Minternet"). Section 9 has placeholders.
- **Mod ID:** `parcels_questing`. Every item and block ID starts with it.
- **The modpack must keep working.** The existing quests (about 80, in the old `tasks.json` format) are converted with a script (section 8), not rewritten by hand.
- **Version 1 = parity + voice lines.** Everything marked **[v1]** must exist before the pack switches over. **[later]** items are ideas for after that; leave room for them, but don't build them yet.

---

## 1. Core idea

Players play as a **team**. Characters (**traders**) send the team **contracts**: "send me 64 bricks". The team ships the items or fluids by mail, drone or other means. Each finished contract gives **XP** (team level), **money** and sometimes **reward items**. A higher level unlocks new contracts, a computer, shop items and so on. When every contract is done, the team gets endless random contracts that scale with level.

---

## 2. Teams and progression [v1]

### Teams
- Progress belongs to a **team**, never to a single player. Use **FTB Teams** party teams (already in the pack); the team's ID is the progress ID.
- A player with no party team has no progress. On first join, show a **welcome screen** explaining this, with **Create a team** and **Join a team** buttons.
- When a team is created, give it its starter kit (see Mailbox) and a short chat message telling them to place the mailbox and bulletin board.
- Blocks that belong to a team (mailbox, bulletin board, computer, drone pad) remember which team placed them. Other players get "This belongs to another team".

### Saved data per team
- XP (a long)
- money balance (a long)
- active contracts with their progress
- completed contract IDs
- mailbox inbox
- items waiting for inbox space
- deliveries waiting for the next morning
- e-mails (read/unread)
- whether the team is in endgame

Save it with the world (saved data on the overworld), not in player files.

### Levels
- The level comes from total XP: `level = sqrt(0.2 * xp + 0.25) - 0.5` (a float; the whole number is the level).
  - Level 1 needs 10 XP in total, level 2 needs 30, and level *n* needs `5n(n+1)`.
  - Keep this exact curve: the pack's XP rewards were balanced around it.
- The quest editor and the pack's balancing assume this curve too.

### When the level goes up
1. Fire an advancement trigger (level reached).
2. Hand out every **challenge contract** (see 3.4) that unlocks between the old and new level.
3. If the team just reached the **computer level** (config, default 10), mail them a sealed parcel containing a **Computer** from "Unknown".
4. For every **shop offer** that unlocks in that level range, send an e-mail: "Now available: X".

---

## 3. Contracts (quests) [v1]

### 3.1 Contract fields

Loaded from `config/parcels_questing/quests.json` (section 8). Each contract has:

| Field | Meaning |
|---|---|
| `id` | UUID, stable forever |
| `name` | Title shown on the contract |
| `description` | Letter text from the trader |
| `trader` | ID of a trader in `traders.json` (3.6). Converted quests may instead give name/profession/skin inline. |
| `minLevel` | Team level needed before it can be offered |
| `requires` | List of contract IDs that must be completed first |
| `challenge` | true = handed out automatically when the level is reached (old name "forced") |
| `xp`, `money` | Payment |
| `wants` | List of **requirements** (3.2) |
| `rewards` | List of item stacks (with optional data components), sent in a sealed parcel from the trader |
| `rewardLetter` | Optional thank-you text from the trader, sent inside the reward parcel as a readable letter (3.5) |
| `hideBody` | Show the trader as a black silhouette with only the face visible |
| `voice` | Optional voice lines (section 5) |

### 3.2 Requirements (what the trader wants)

Each requirement is one of:
- **Item:** item ID, amount (amounts can exceed a stack, up to billions), optional data components that must match.
- **Item tag:** `#namespace:tag` plus amount. Tags added by KubeJS must work, as they're loaded at runtime.
- **Fluid:** fluid ID or fluid tag, amount in mB, optional components.
- **Any of [NEW, v1]:** a list of item, tag or fluid options with one amount. Any mix of them counts.
  - Example: "a 4k disk from Refined Storage **or** AE2".
  - The pack currently fakes this with a KubeJS tag; native support is cleaner and shows each option in the UI.

Progress is stored per requirement. Overflow beyond what is needed stays with the sender: it isn't eaten.

### 3.3 How contracts reach the team

A contract is **eligible** when all of these hold:
- the team level ≥ `minLevel`;
- every `requires` contract is completed;
- it isn't completed, active, waiting in the mailbox, or waiting in an e-mail.

Delivery depends on the stage:

| Stage | Channel | Timing | Limits |
|---|---|---|---|
| **Before computer level** | One random eligible contract arrives in the **mailbox** as a sealed envelope | every 60 s | only if no contract envelope is already in the mailbox and the team has < 3 active |
| **From computer level** | One random eligible contract arrives as an **e-mail** with an Accept button | every 180 s | < 3 unaccepted contract e-mails and < 5 active |
| **Endgame** | One random **endgame contract** (3.5) arrives by e-mail | every 180 s | < 1 unaccepted and < 3 active |

- **Accepting:** opening a sealed envelope gives a **contract** item. Right-clicking the **bulletin board** with it accepts it ("You already accepted this contract" if active). Accepting an e-mail does the same directly.
- Make the timings and limits **config options** (the old mod hard-coded them).

### 3.4 Challenge contracts
- A contract with `challenge: true` skips the random pick. The moment the team reaches its `minLevel` (and any `requires` are done), it becomes **active immediately**.
- Online members get a toast ("New Challenge Contract") and a chat message with a clickable **[View Contract]** that opens it.

### 3.5 Completing contracts
- Items or fluids handed in (by mailbox, drone or command) are split across active contracts that need them, first come first served.
- A contract is complete when every requirement is met. Then:
  1. Mark it completed (except endgame contracts, which can repeat).
  2. Add XP (may level up, see 2) and money.
  3. If it has rewards or a `rewardLetter`, put a **sealed parcel** in the mailbox inbox, from the trader's name.
     - With a `rewardLetter`, the parcel also holds a **Letter** item: a readable note signed by the trader. It opens in a letter screen that shows the trader's face, and plays the trader's voice line for it if one is set.
     - A letter with no item rewards arrives as a sealed envelope instead.
  4. Show a "Contract completed" toast to online members, with the trader's face.
- When **every** normal contract is completed, send a "Congratulations" e-mail ("you finished the pack, from now on you get random contracts") and switch the team to endgame.

### 3.6 Endgame contracts
Loaded from `endgame.json`. Each has:
- trader name, profession, skin, XP, money;
- requirements;
- scaling: `base`, `offset`, `multiplier`.

**Scaling formula:** amount = `max(amount, amount × multiplier^floor(max(level − base, 0) / offset))`.

- The contract's title is the name of its first requested item or fluid.
- The level used is the team level **when the contract was received**, so it doesn't grow while it waits.

### 3.7 Traders [NEW, v1]
`traders.json` defines each character once, and contracts point to them by ID:
- `id`
- `name`, e.g. "Mark Rover"
- `profession`, e.g. "Space Enthusiast"
- `skin`: a path under `config/parcels_questing/skins/` (subfolders allowed, e.g. `new/bebus_1`), slim model
- `hideBody`: the default for this trader
- `voice`: the default voice settings (section 5)

Inline trader fields on a contract override the trader's defaults. This removes the copy-pasted names (and typos like "the 2st" vs "the 2nd") from today's data.

---

## 4. Blocks, items, fluid and entity [v1]

All art, models and sounds are new. Names marked † are placeholders (section 9).

### Mail
- **Mailbox** (sits on a **Mailbox Post**). It has two parts:
  - **Outbox:** put contract items or packages here. Once a day, at **morning** (world time 20 of each day), the outbox is emptied and everything is handed in. The GUI shows "Next emptying in mm:ss".
  - **Inbox:** rewards, contracts and shop parcels arrive here. When it's full, extra items wait in a queue and move in as slots free up.

  A flag (block state) shows when there's mail waiting. The **starter kit** is a sealed parcel in the inbox with 8 envelopes and 4 parcels.
- **Envelope / Parcel:** small item containers. An envelope holds 1 slot (a contract or a note), a parcel a few slots. Sealing turns them into **Sealed Envelope / Sealed Parcel**, which remember their contents and a sender name. Right-click a sealed one to open it ("Click to open").
- **Contract** item: holds a contract ID. The tooltip shows the contract, plus "Click on a Bulletin Board to accept".

### Bulking items for delivery
These count as packages: handing one in hands in everything inside.
- **Cardboard Box** tiers 1–6: holds 1, 4, 9, 18, 27 and 54 stacks.
- **Barrel** tiers 1–6: holds 1,000 / 4,000 / 16,000 / 64,000 / 256,000 / 1,024,000 mB of one fluid.

Both keep their contents when broken. The tooltip shows the count (stacks, items, or mB and fluid type). Each tier has a JEI description.

### Machines
These use FE power and have 16,000 FE buffers.
- **Packager:** fills a box or barrel automatically.
  - Inputs: an item slot, a fluid tank (16,000 mB), the package slot and an **upgrade** slot.
  - It moves items every 4 ticks and fluids every tick; the amount moved depends on the upgrade tier.
  - Items cost about 250 FE and fluids about 1,000 FE per operation (tune in config).
- **Drone Pad + Drone:**
  - The pad spawns its own drone if it has **sky access** ("The drone pad has no access to the sky").
  - Put a package or item in the pad and the drone takes it, charging from the pad's power.
  - The drone rises; above **build height + pad height** it hands the payload in and flies back to land.
  - Climb speed = `0.1 × (pad tier + 1) / payload tier`, so heavier packages are slower and the upgrade makes it faster.
  - If its pad is gone or replaced, the drone **explodes** with a crash sound.
  - Propeller and flying sounds loop. Fire visuals while delivering.
- **Energy Liquifier:**
  - Turns FE into **Liquid Energy** (1 FE = 1 mB) or back again, using a ↔ toggle button.
  - Slots for charging or draining an energy item and for filling or emptying a fluid container.
  - The rate depends on the upgrade.
  - Lets teams ship power as a fluid.
- **Computer:**
  - Needs power: it uses **10 FE/s** and turns off when empty ("This computer has no power"). It shows an ON state.
  - Usable from the computer level ("You need to be level X to use the computer").
  - Opens the computer screen (section 6).

### Upgrades
- **Upgrade Base**, then **Upgrade Tier 1–6**.
- They go in the packager, drone pad and liquifier slots and speed them up per tier.

### Fluid
- **Liquid Energy:** a source and flowing fluid, plus a bucket.
- Touching it **electrocutes**: damage, with the death message "%s was electrocuted".

### Creative tab
- One tab containing everything.

---

## 5. Voice lines [NEW, v1 — the first big feature]

Characters can speak their contract text. It's optional per contract and per trader; a contract with no voice works exactly as before.

**Every voice line is an audio file that we record and add ourselves.** The `voice` fields only point to those files. The mod never generates speech: no text-to-speech, no AI voices.

### Data
- Sound files go in a resource pack or datapack folder, e.g. `assets/parcels_questing/sounds/voices/<trader>/<line>.ogg`.
  - Use **OGG** format, mono.
  - Ship them with the pack (in KubeJS assets, or a built-in resource pack the mod loads from `config/parcels_questing/voices/`) so pack makers need no Java.
  - Register them as normal sound events. Pick the method that lets the pack add sounds without rebuilding the mod: most likely a resource pack generated from the config folder at client start.
- Per contract (`voice` field):
  - `line`: the sound for the contract text;
  - `completeLine` (optional): played on completion;
  - `subtitles` (optional): a list of timed lines, e.g. `[{"at":0,"text":"..."}]`;
  - `volume` (optional).
- Per trader (`voice` field):
  - `greeting` (optional): played when any of their contracts is opened, if the contract has no line of its own;
  - `pitch` / `volume` defaults;
  - **`blip` [later, optional]:** a short sound file (also ours) repeated per letter, Animal-Crossing style, for traders we haven't recorded yet. It's not speech, and it's off unless set.

### Behaviour
- Opening a contract (contract item, bulletin board, notes program or e-mail) shows a **▶ Play** button **only if** the contract or trader has a voice. Auto-play is a **client config** option (off / on first open / always).
- While playing: the button becomes **■ Stop**, the trader's face on the contract does a simple talking animation (mouth frames or a bob), and the letter text can **highlight along with the timed subtitles** if present.
- Closing the screen stops the line. Lines don't stack: a new line stops the old one.
- Play **client-side only**, in the **Voice/Speech** sound category so players can turn the volume down.
- Optional: the completion toast plays `completeLine` if set.
- Respect Minecraft's **subtitles** setting by also showing the line in subtitles.

### Tools
- Add a voice section to the quest editor. You pick a file from `voices/`, preview it in the browser, and set the subtitles; no Java needed.

---

## 6. Computer screen [v1]

A fake desktop with "apps", drawn in the computer GUI.

- **Desktop:** icons for **Mail**, **Shop**† and **Notes**, plus balance and level.
- **Mail:** a list with unread markers and a "New E-Mail" toast when one arrives. Mail types:
  - **Contract mail:** the trader's face and the contract, with an **Accept** button.
  - **Offer mail:** "Now available: X", with a **View** button that opens the shop on that item.
  - **Congratulations mail:** the end of the pack.

  Marking a mail read syncs to the server. Mails for contracts that become invalid are removed.
- **Shop**† (old "Minazon"):
  - A web-shop-style page (fake address bar) listing the **offers** the team's level allows. Each shows the item, amount, price and "Requires level X".
  - Buying asks to **Confirm** ("Do you want to buy X for $Y?").
  - It checks balance and level ("Insufficient Balance" / "Insufficient Level"), subtracts the money and plays a cash register sound.
  - The goods arrive as a sealed parcel from the shop **the next morning** (the pending deliveries list).
  - `forEveryMember` offers give one copy per team member.
- **Notes:** pages through active contracts ("Task 2 of 4"), with requirements, progress and rewards ("No active tasks" when empty).
- **Contract log [v1]:** every contract the team has finished, newest first, searchable by trader. Opening one shows the full contract again (text, what was delivered, rewards, reward letter) with its ▶ Play button, so players can re-read the story and replay voice lines. It needs the completion time saved with each completed contract.
- Mouse-click sound on buttons.

### Shop offers (`offers.json`)
Each offer has: `id`, `item` (with optional components), `amount`, `price`, `levelRequirement`, `forEveryMember`.

---

## 7. Commands, integrations, advancements, config [v1]

### Commands
**Player commands** (`/parcels` †):
- `active` lists active contracts with clickable IDs;
- `show <id>` opens a contract (used by chat links);
- `complete` (admin) completes an active contract.

**Admin commands** (permission 2):
- `teams` lists teams with progress;
- `members <team>`;
- `create`;
- `remove <team>` wipes progress, not the FTB team;
- `xp <team> <n>`, `balance <team> <n>`;
- `backup` / `load <name>` saves or restores all progress to a file.

**Testing commands [v1, required]** (permission 2). Every feature must be quick to test without playing for hours. `[team]` is optional everywhere and defaults to the player's own team. Quest arguments accept an ID or a name, with tab completion.

- **XP, levels and money:**
  - `xp add|set <n>`, `level set <n>` (sets the XP for that level), `balance add|set <n>`.
  - Level changes run the normal level-up logic (challenge contracts, computer parcel, offer e-mails), unless `--silent` is given.
- **Getting a contract:**
  - `quest give <quest>` makes it active right now, ignoring level and requirements;
  - `quest offer <quest>` sends it the normal way (mailbox envelope or e-mail) to test the delivery.
- **Finishing contracts:**
  - `quest complete <quest>` finishes it with rewards, letter, toast and XP. `--no-rewards` skips the payment.
  - `quest fill <quest> [percent]` fills its requirements without completing it, to test partial progress and the UI.
  - `quest complete-all`.
- **Jumping forward:**
  - `quest complete-until <quest>` completes, in dependency order, every contract that `<quest>` needs (directly or indirectly), and gives the XP for its level. The next offer can then be `<quest>`. With `--include` it also makes `<quest>` active.
  - `quest complete-level <n>` completes every contract up to that level.
- **Undoing:**
  - `quest reset <quest>` marks it not completed and removes it from active, mail and mailbox;
  - `quest reset-all` wipes progress but keeps the team.
- **Inspecting:**
  - `quest info <quest>` shows its state for the team (locked and why, eligible, offered, active with progress, completed);
  - `quest eligible` lists what could be offered right now;
  - `quest tree <quest>` lists what it needs and what it unlocks.
- **Triggering timers:**
  - `tick mail` runs the morning mailbox hand-in now;
  - `tick offer` sends the next contract now (ignoring the 60 s/180 s timers);
  - `tick shop` delivers pending shop parcels now;
  - `endgame on|off`.
- **Mail and shop:**
  - `mail send <quest|offer|text>` creates any e-mail type;
  - `mail clear`;
  - `shop unlock-all`;
  - `letter <quest>` gives that contract's reward letter.
- **Voice:** `voice play <quest|trader>` plays the line for the running player, to check files and subtitles.
- **Later features** (deadlines, friendship, daily contracts, replies) each add their own `set` / `trigger` commands when they're built.
- **Data:** `reload` re-reads all config files and prints the validation warnings.

All of them give clear success and failure messages ("No team 'x' with progress found", "Not in a team, create or join one with /ftbteams party", …).

### Integrations
All optional; the mod must load without them.
- **JEI:**
  - a **Shop** category: item, price, level;
  - a **Liquifying** category;
  - box and barrel descriptions;
  - JEI lookups from contract and notes screens (hover a requirement, press R/U).
- **The One Probe** (or Jade): machine energy and fluid, and the team owner.
- **Patchouli** (if there's a guide book): a config processor so pages can show config values.
- **FTB Teams:** required (team source). React to team created, deleted, joined and left.
- **KubeJS:** nothing special needed; tags just work. **[later]** JS events for "contract completed" and "level up".

### Advancements
Triggers for: level reached, computer age reached, contract accepted from the computer.

### Config
- **Server:**
  - computer level (10);
  - contract timers and limits (3.3);
  - machine energy costs and rates;
  - start-of-day hand-in time.
- **Client:** voice auto-play, voice volume multiplier.

### Networking (server ↔ client)
- sync contracts (active plus definitions for display) and offers;
- show a contract;
- accept a contract;
- buy an offer;
- mark mail read;
- toasts (completed, challenge, new mail);
- liquifier direction toggle;
- voice play (client only, triggered by opening screens; no packet needed unless the server starts it).

### Quality of life the port already has (keep them)
- Overstacked amounts in progress (more than 99 per stack) save correctly.
- Requirement and reward data components use the standard component-NBT format (e.g. `{"minecraft:custom_name":...}`).
- Skins load from subfolders.
- `hideBody` silhouettes.

---

## 8. Data files and migration

### Folder `config/parcels_questing/`
- `quests.json`: contracts (section 3)
- `traders.json`: characters (3.7)
- `endgame.json`: endgame contracts (3.6)
- `offers.json`: shop (6)
- `skins/`: trader skins (PNG, slim)
- `voices/`: voice lines (5)

Read the files on server start. **[v1 nice-to-have]** an admin `/parcels reload` command.

Validate on load: log a clear warning naming the contract for an unknown item, tag, fluid or trader, a missing dependency, or a dependency loop. Don't crash.

### Converting from the old format
`tools/convert_tasks.py` reads the old `tasks.json` and `offers.json` from the pack. It:
- keeps every task UUID, so team progress could even be migrated;
- extracts unique `contractorName` + `profession` + `skin` combinations into `traders.json`;
- renames fields (`dependencies` → `requires`, `forced` → `challenge`, `experience` → `xp`, `items`/`fluids` → `wants`);
- swaps old item IDs (`delivery_questing_2:*` → `parcels_questing:*`) in requirements, rewards and offers;
- replaces the KubeJS "either disk" tag on "A Picture of the Cube" with a native **any of**.

### Tools to update afterwards
- **Quest editor → "Manager"** (`tools/parcels-questing-tools/quest-editor`): grows into a browser manager for **everything the mod lets you customise**, so no one edits JSON by hand. It covers:
  - quests: the any-of requirements, reward letters, voice fields with audio preview;
  - traders;
  - endgame contracts;
  - shop offers;
  - skins and voice files;
  - config values;
  - each later feature's settings as it lands (deadlines, friendship tiers, daily contract pool, replies and choices, vehicles).
- **Pack:** swap the jar and move the config folder. Grep KubeJS scripts and quests for `delivery_questing_2:` and replace with the new IDs.

---

## 9. Names to decide (placeholders)

| Old concept | Placeholder | Ideas |
|---|---|---|
| Mod | Parcels Questing | — |
| Web shop (old "Minazon") | Shop † | Parcelzon, BoxBay, Cardboard Market |
| Internet / browser | — | "the Postnet" |
| Command | `/parcels` | `/pq` alias |
| Item group | Parcels & Co. | — |

---

## 10. Build phases (one fresh session each)

1. **Project setup + core data:**
   - empty NeoForge 1.21.1 project;
   - team progress, levels, the JSON loaders with validation, the conversion script;
   - the commands, including the testing commands in section 7. Each later phase adds the testing commands for what it builds, and is only done when its features can be tested by command.

   Test: load the converted quests, give XP, complete via command.
2. **Mail loop:**
   - mailbox, post, envelopes, parcels, sealed versions, contract item, bulletin board;
   - the starter kit, morning hand-in, rewards in the inbox, the contract screen with the trader skin;
   - challenge contracts and toasts.

   Test: play levels 0–10 with real quests.
3. **Computer:** power, the e-mail contracts, shop plus offers, notes, the offer e-mails, endgame.
4. **Logistics:** boxes, barrels, packager, upgrades, liquid energy, liquifier, drone pad and drone.
5. **Voice lines** (section 5) plus the quest editor voice fields.
6. **Integrations and polish:** JEI, TOP/Jade, advancements, backup/load, config, the welcome screen, sounds.
7. **Art pass:** textures, models, GUI sprites (all original).
8. **Pack switch-over:** convert, update the editor, playtest, remove the old mod.

---

## 11. Later content [later — don't build in v1, but keep room]

From the pack's design board and the team's notes:
- **Custom quest items:**
  - "Heart of Delivery";
  - "Heart of Antimatter Stabilised Delivery" (the "Patching the Hole" and "Free at Last" quests);
  - a readable **Developer Note** item (a book-like letter, the "Free at Last" reward);
  - generic "letter from a trader" items with custom text, for joke notes like the Fool's basket note.
- **Non-item rewards:** a reward type that runs a command or grants something special, e.g. the Iron's Spells "Hollow Purple" spell for "The Honoured One". Plan for a `rewards` entry like `{"command": "..."}` run as the server.
- **Questlines per trader**, e.g. a Goop Goblin questline. These are content only, with no new code if traders and `requires` work.
- **Gating ideas** from the board are pack balancing, done through recipes or KubeJS:
  - Mekanism uses Just Dire Things;
  - AE2 and Refined Storage gated behind Industrial Foregoing.
- **More voice-acted characters** once section 5 exists.

### Planned features (after v1)
Each also gets its own page or fields in the Manager (section 8) and testing commands (section 7).
- **Rush contracts:** optional deadline per contract (`deadline` in minutes of world time). Delivering in time pays a bonus (`rushBonus` XP/money); missing it either just drops the bonus or cancels the contract, set per contract. Show a timer on the contract and in Notes.
- **Trader friendship:**
  - each trader counts the team's completed contracts;
  - `traders.json` defines friendship tiers (e.g. 3 / 6 / 10 contracts) that unlock things: bonus rewards, a shop discount, special contracts (`requiresFriendship: {trader, tier}`), a final "best friends" contract;
  - show friendship on the contract and in the log.
- **Replies and choices:**
  - a contract or letter can offer 2–3 replies;
  - picking one completes or unlocks a different branch (`choices: [{text, unlocks: [ids]}]`), and the other branch is locked out for that team;
  - replies can have their own voice lines.
- **Daily contract:** one small random contract per in-game day from a configurable pool (`daily.json`) for a bit of money and XP. It expires at the end of the day.
- **Delivery vehicles:** late-game upgrades to the drone that are faster and carry more:
  - a **Delivery Van** that drives off along a road or path from a garage block;
  - a **Cargo Rocket** with a launch pad, for the very late space-themed quests;
  - unlocked by quests, with their own animations and sounds.
