![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-3c8527) ![NeoForge](https://img.shields.io/badge/NeoForge-21.1-d7742f)

# Parcels Questing

Parcels Questing is a mod that gives modpack creators a new way of questing: your players run a delivery business.

Traders send their team contracts, the team makes what is asked for and ships it off, and the pay is experience, money and rewards that open up the next contracts.

It is not intended for standalone use. The mod comes without quests of its own: the pack decides who the traders are, what they ask for and what they pay.

![The blocks of Parcels Questing](images/blocks.jpg)

## Features

### Contracts from characters
Every contract comes from a trader with a name, a job, a skin and a letter. They appear as a figure that watches your mouse, can speak their lines with subtitles, and can send a thank-you note with the reward.

![A contract](images/contract.jpg)

- Progress belongs to a team (FTB Teams), and teams level up together
- Contracts can ask for items, item tags, fluids, or any one of several options
- Contracts can depend on each other, and challenge contracts start by themselves
- When every contract is done, endless random ones take over and grow with the team

### Mail
Contracts arrive in the mailbox, are accepted at the bulletin board, and are shipped from the outbox, which is emptied every morning. Rewards come back the same way.

### The computer
Later in the game the business goes online: contract e-mails, a shop with next-morning delivery, notes on active contracts and a log of everything the team has delivered. For the quiet moments there are games too: Minesweeper in three difficulties, Pong and Snake.

![The computer](images/computer.jpg)

### Logistics
- Cardboard boxes and barrels in six tiers, for shipping in bulk
- A packager to fill them
- An energy liquifier, so power can be shipped as a fluid
- A drone pad whose drone flies deliveries off without waiting for morning
- Upgrades to make the machines and drone faster

![A drone lifting off with a box](images/drone.jpg)

## Bigger deliveries

- **Delivery Van:** carries four things at once. Its garage needs a road in front (paths, gravel, stone or concrete), and the van drives along it, bends included.
- **Cargo Rocket:** carries nine, straight up from its launch pad.

Both take up a 3 × 3 space (the garage is 3 blocks high), and pipes and cables work on any part of them.

The garage needs **Van Keys** and the launch pad a **Rocket Engine**. Neither can be crafted, so you decide which quest (or shop offer) unlocks them.

## Optional extras

All of them can be switched off or changed in the web editor.

- **Rush orders:** a contract can have a deadline, with bonus XP and money for delivering in time. A late one either loses the bonus or is cancelled.
- **Daily contract:** every in-game day each team gets one small random order from a list you write. It runs out at the next morning delivery.
- **Trader friendship:** finishing a trader's contracts raises your friendship with them. Each tier can send a gift, take something off shop prices and unlock special contracts.
- **Replies and choices:** after a contract the trader can ask something. The team picks one of up to three answers, and each can open its own quests while the others stay closed.

## For modpack creators

Quests, traders, endgame contracts, shop offers, skins and voice recordings are all files in the pack's `config/parcels_questing` folder, with no Java needed. Admin commands cover testing every stage without playing for hours.

Needs FTB Teams (with FTB Library and Architectury). JEI and Jade are supported but optional.

## Quest editor

A visual editor that runs in the web browser is being built to go with the mod: the quest tree laid out by level, item search, traders and their skins on a 3D model, voice lines with preview, and checks for mistakes. It does not yet write all of this mod's files.

## License

All Rights Reserved.
