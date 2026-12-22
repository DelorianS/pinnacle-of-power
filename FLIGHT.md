# Tern shuttle and starship flight

The Tern seats a pilot and four passengers. Find it in Creative under Tools & Utilities or use `/give @s pinnacleofpower:tern_shuttle`. Deploy it on an open pad with space for the nose, fins and engines. Right-click to board. The first player aboard pilots.

In survival, upgrade a Wayfarer at a crafting table. The recipe consumes the Wayfarer.

| Left | Centre | Right |
| --- | --- | --- |
| Cyan concrete | Tinted glass | Cyan concrete |
| Iron block | Wayfarer Starship | Iron block |
| Blast furnace | Sea lantern | Blast furnace |

## Star Wars Expansion fighters

Install [Star Wars Expansion](https://www.curseforge.com/minecraft/mc-mods/star-wars-expansion) on client and server for three optional single-pilot craft. The integration targets Forge 1.20.1 and Expansion 4.3.0. The ships use the installed mod’s items, rigs and textures.

| Craft | Port market | Base credits | Expansion item |
| --- | --- | ---: | --- |
| X-wing | Coruscant • Skyport Exchange | 3,800 | `star_wars_expansion:x_wing_item` |
| TIE fighter | Bespin • Cloud City Outfitters | 3,200 | `star_wars_expansion:tie_fighter_item` |
| Snowspeeder | Ilum • Glacier Outpost | 2,100 | `star_wars_expansion:snowspeeder_item` |

Place the item on a clear pad, then right-click the ship to pilot it. Use the flight controls below, including boost, manual flight, aerobatics and galaxy travel. The X-wing opens its foils under thrust. All three appear in **Vault + Hangar → Fleet**. Dock them there to keep the ship’s finish, name, damage and capacitor state.

Sneak while placing to use Expansion’s own vehicle and controls instead. Existing Expansion entities and spawn eggs keep their original behavior. Only ships placed in Pinnacle mode use the Pinnacle hangar.

## Vault and hangar

Open **Vault + Hangar** above your survival inventory or press **U → 7** on the datapad. The vault follows you between planets and survives death. It holds up to 540 distinct entries and 9,999 copies per entry. Unusually large item data can reach the save limit sooner. Only matching items with identical data share an entry.

| Control | Result |
| --- | --- |
| Click a pack slot | Store the stack |
| Right-click a pack slot | Pin or unpin the slot to protect it from deposits |
| Click a vault entry | Take up to a stack, limited by free space |
| Right-click a vault entry | Take one |
| Tidy | Store plain stackable supplies and ships, leaving food, tagged non-ship items and unstackable equipment in place |
| Quick stack | Store items matching existing entries |
| Restock | Refill partial stacks in place, including the hotbar and pinned slots |
| Overflow | Route ground pickups into storage when the pack has no room |

Tidy and Quick stack skip your hotbar and pinned slots. Keep supplies needed for quests, crafting and trading in your field pack. Use the search box, quantity sort and scroll wheel to browse.

**Fleet** shows deployed ships. Select one to track its last known position. A ship in another dimension shows its destination world first. Tracking ends on arrival or when you select **Stop tracking**. Reopen Fleet to refresh signals. Older ships acquire coordinates once loaded with the owner online.

Use **Dock** within 32 blocks of your own empty, stationary ship. Its name, hull damage and drive charge stay with it. Capital ship deck craft and Falcons with linked private cabins stay deployed. Choose **Hangar → Take**, then use the ship item on an open pad to redeploy.

## Flying

The Wayfarer, Tern, Fillennium Falcon and compatible Expansion fighters share these controls. Change the keys under Controls → Key Binds → Pinnacle of Power.

| Default | Action |
| --- | --- |
| F6 | Switch between assisted and manual flight |
| Mouse | Steer toward your view in assisted flight, or pitch and yaw in manual flight |
| W / S | Thrust / brake, then reverse |
| W + S | Brake to a hover |
| A / D | Strafe |
| Space | Lift |
| W + Sprint | Boost while the capacitor has charge |
| ← / → | Tap for a full roll in assisted flight. Hold to roll left or right in manual flight. |
| ↑ / ↓ | Tap for a full loop in assisted flight. Hold to pitch up or down in manual flight. |
| Hold grave accent (backtick) | Look around without steering. Release to face forward. |
| Scroll while holding free look | Move the Tern pilot's first-person camera along the aisle |
| F5 | Cycle cockpit and exterior views |
| M | Galaxy map |
| Sneak | Dismount |

### Manual flight

Press **F6** to take direct control, including partway through an assisted maneuver. Hold ↑ to pull through vertical and release it when the nose points where you want. Hold ← or → to bank. Release the controls to hold the angle, even upside down. The HUD shows pitch and bank relative to the horizon.

The mouse steers relative to the cockpit. Bank 90° and pull up to carve a turn toward the raised canopy. A/D move along the wings and Space thrusts toward the canopy. Hold **W + S** to brake and use the arrows for fine adjustments of one degree per tick.

Press **F6** again to level the wings and return to assisted steering. Docking, hyperspace, and changing pilots end manual mode.

### Assisted flight

Fly clear of the pad before tapping an arrow. Hold W at cruising speed for a round loop. Leave extra room below for a downward loop, especially when boosting. A roll turns the lateral and lift thrusters with the ship. Try holding Space through a roll to curve around the flight path. The Falcon takes longer to complete each maneuver. Automatic docking and hyperspace charging take priority.

In the Tern, the centre display shows speed, altitude and drive charge. F1 hides the game HUD while the instruments stay live. The aisle camera keeps the pilot seated and the ship flying. Passengers can look around freely from their seats.

## Planet arrivals

Plotting a jump starts loading the destination while the drive charges. Climbing toward orbit or descending toward the surface also gives the server a head start. Traffic control still checks the bays at arrival. The cockpit view blends into the new scene as your ship and the terrain arrive. Open menus, login and unrelated teleports keep their usual screens.

New saves prepare the Mos Eisley story entrance first when Tatooine is installed. The server then works through landing areas, city gates and expedition orbits. Completed locations are recorded per save. Existing worlds can catch up on first load, and an interrupted pass resumes with unfinished locations next time. This uses ordinary terrain generation, so installed structures and player edits stay in place.

Adjust the following settings in the `[flight]` section of `config/pinnacleofpower-common.toml`.

| Setting | Default | Effect |
| --- | --- | --- |
| `landingRadius` | 3 | The server prepares a 7×7 chunk square at each fixed surface destination. Expedition orbits use at most 5×5. Set to 0 to skip this pass. |
| `startupBudgetMs` | 2000 | Spend up to about two seconds of startup on pending locations. Background work slows down when ticks run long. Set to 0 for background work only. |
| `seamlessFlight` | true | Set to false on the client to use Minecraft’s usual screens for starship and story transfers. |
| `planetLodRadius` | 384 | Minimum Distant Horizons radius in chunks on supported planets and in orbit. Set to 0 to keep your own radius. |

Distant Horizons is optional. The client uses its version 7 API and respects higher distances and existing API overrides. The extra range applies only to distant terrain. It takes time to populate and can increase CPU, graphics memory and disk use. Vanilla view and simulation distances stay unchanged. On macOS with DH 3.4.1, the mod skips the unsupported distant cloud and beacon pass to keep terrain rendering active.

## Development

Set `POP_FLIGHT_TEST=1` with `-PinstinctTests runClient` in a disposable client profile to exercise Coruscant, orbit, reentry, Bespin and the return home. Check the `APPROACH` log messages and `screenshots/flight-*.png`. Client and server must use matching builds for the transition packet.

Set `POP_SHIP_PREVIEW=manual` for manual controls or `POP_SHIP_PREVIEW=tern` for the opt-in `-PinstinctTests runClient` flight. Use a separate test profile with initial Minecraft setup complete. The flight creates a fresh world and saves screenshots under `screenshots/ship-*.png`. Run `python tools/gen_tern.py` to regenerate both models and the material maps.
