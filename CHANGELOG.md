# Changelog

## Unreleased

- **Games on the computer:** Minesweeper (Easy, Medium and Hard), Pong against the computer, and Snake.

## 0.2.0

### Bigger deliveries
- **Delivery Van:** carries four things at once and drives along a road from its 3 × 3 Delivery Garage.
- **Cargo Rocket:** carries nine, straight up from a 3 × 3 Rocket Launch Pad.
- The garage needs **Van Keys** and the launch pad a **Rocket Engine**. Neither can be crafted: pack makers give them out as quest rewards or sell them in the shop.

### Optional extras
All of these can be switched off in `config/parcels_questing/features.json`.
- **Rush orders:** contracts with a deadline and a bonus for delivering in time.
- **Daily contracts:** one a day, from a pool in `daily.json`.
- **Trader friendship:** finishing a trader's contracts earns gifts, money, shop discounts and special contracts.
- **Replies:** a trader can ask a question, and your answer decides which contracts open next.

### Other
- New commands for testing the above: `/parcels tick daily`, `/parcels rush expire`, `/parcels friendship`, `/parcels reply`.
- The upgrade slot in machines now shows an arrow icon instead of a label.
