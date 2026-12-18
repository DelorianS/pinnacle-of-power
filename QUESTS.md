# Quests

Press **U** for your Player ID, then choose **Quests**. `/quests` opens the same menu. A gold diamond on the button means a reward is waiting.

Quests need no accepting. Every open quest watches what you already do, and progress made before this update counts where the save recorded it. Finish a quest, select it and choose **Claim Rewards**.

| Control | Action |
| --- | --- |
| Q / E | Previous or next tab: in progress, Jedi, world, contracts, completed |
| ↑ / ↓ or click | Choose a quest |
| F | Navigate, cancel navigation or claim |
| Quest Overview | Also list locked and completed quests |

Navigating pins a quest to the left of the screen with its progress. When its marker is in your world you also get a distance and an arrow. Straight up means dead ahead. In another world it names the planet to travel to.

## Rewards

Every quest pays at least one **Jedi Holocron**. Use one to study it and gain a skill point. Harder quests pay more, or add credits and faction reputation. Claiming every quest in a series pays a bonus. Holocrons that don't fit in your inventory drop at your feet.

| Series | Where | Order | Bonus |
| --- | --- | --- | ---: |
| Echoes of the Order | Ilum and Kamino | In order | 3 |
| The Living Force | Any world | Any | 2 |
| A Name in the Stars | The Core and Mid Rim | Any | 2 |
| Under Twin Suns | Tatooine | Any | 2 |
| The Iron Hive | Geonosis | Any | 2 |
| The Guild Ledger | Tatooine | In order | 2 |
| The Quiet Trade | Naboo and Coruscant | In order | 2 |

Open [Story](CHRONICLE.md) from Player ID or use `/story` for the branching campaign. Star Wars Planets supplies Tatooine when installed. Standalone servers get a fallback desert with the same towns.

## Operators

`/quests complete <player> <quest>` finishes an open quest and leaves the reward to claim. `/quests reset <player>` clears the journal, including claims, so its rewards can be earned again.

## Adding a quest

Add a constant to `Quest.java` and it appears in the menu. It pays one holocron unless you chain `.holocrons(n)`, `.credits(n)` or `.rep(faction, n)`.

- `state(need, reader)` reads something the save already knows, such as bounties completed. Progress never falls.
- `deed(Deed.X, need)` counts an event. Add the value to `Deed.java` and call `Quests.record(player, Deed.X)` where it happens.
- `reach(place, radius)` completes on arrival.

Saves use the constant names, so renaming one resets it. Bump the version in `Network.java` whenever the list changes, because packets index quests by position.
