# Starship flight

## Starfighters

Find all six ships under **Creative → Tools & Utilities**. In survival, buy them from the local exchange on the listed planet. Port reputation can change the price.

| Fighter | Seats | Port market | Base credits | Item ID |
| --- | ---: | --- | ---: | --- |
| BTL Y-wing | 1 | Tatooine • Twin Suns Bazaar | 3,400 | `pinnacleofpower:y_wing` |
| Naboo N-1 | 1 | Naboo • Theed Greenmarket | 4,100 | `pinnacleofpower:n1_starfighter` |
| Umbaran Starfighter | 1 | Kessel • Shift Market | 4,600 | `pinnacleofpower:umbaran_starfighter` |
| ARC-170 | 3 | Coruscant • Skyport Exchange | 5,200 | `pinnacleofpower:arc_170` |
| Delta-7B Jedi Starfighter | 1 | Ilum • Glacier Outpost | 4,800 | `pinnacleofpower:delta_7b` |
| Clone Z-95 Headhunter | 1 | Geonosis • Arena Salvage | 2,900 | `pinnacleofpower:z95_headhunter` |

For a quick flight, use `/give @s pinnacleofpower:arc_170`. Stand on an open pad, face the launch direction and use the item at the centre. A clear 23 × 23 area with 10 blocks of headroom fits all six at any heading. Right-click the hull to board. The first rider pilots. The ARC-170 has two more seats behind the pilot.

Hold **Space** to lift, then press **W** to accelerate. Switch to the rear view with **F5** to watch the ARC-170 spread its foils. The Y-wing, N-1, ARC-170 and Z-95 retract their landing gear under thrust. The Delta-7B carries its ring throughout flight. Plot a jump with **M** and watch the ring light up from the bottom to the top. The cannons are decorative.

These ships use Pinnacle’s flight controls and **Vault + Hangar**. They work independently of Star Wars Expansion. Install matching Pinnacle builds on the client and server.

## Tern shuttle

The Tern seats a pilot and four passengers. Find it in Creative under Tools & Utilities or use `/give @s pinnacleofpower:tern_shuttle`. Deploy it on an open pad with space for the nose, fins and engines. Right-click to board. The first player aboard pilots.

In survival, buy the Tern for 4,250 credits at the Galactic Exchange or upgrade a Wayfarer at a crafting table. The recipe consumes the Wayfarer.

| Left | Centre | Right |
| --- | --- | --- |
| Cyan concrete | Tinted glass | Cyan concrete |
| Iron block | Wayfarer Starship | Iron block |
| Blast furnace | Sea lantern | Blast furnace |

## Galactic Exchange

Use the Trade Datapad, talk to a broker or open the Exchange from a ship. **Galactic** carries blasters, flight gear, cloaks and planetary stock. **Supplies** lists standard Minecraft goods. Night Line vendors keep their specialist menus.

Click a listing to trade one item. Hold Shift to preview and trade the largest affordable stack. The gold readout shows your balance and briefly displays the change after a trade. Brokers pay for unmodified Carbon-Cotton, Plastoid and Acklay Scales. Named items stay in your inventory.

Servers can adjust the extra listings in the common config under `credits.imports` and `credits.salvage`. Empty lists disable the additions. Existing `stock` and `goods` entries take precedence.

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

The Wayfarer, Tern, Fillennium Falcon and all fighters in this guide share these controls. Change the keys under Controls → Key Binds → Pinnacle of Power.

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
| `adaptivePlanetLods` | true | Request extra Distant Horizons range only on open surfaces. Set to false for the original fixed minimum on supported planets and in orbit. |
| `planetLodRadius` | 384 | Limit the extra range requested by the mod. With adaptive range off, this sets the fixed minimum. Use 0 to keep your own DH radius everywhere. |

### Distant Horizons

The mod requests a stable radius on arrival. It keeps larger DH settings and existing overrides from other mods. On departure it releases its own override. These changes leave the DH settings file and Minecraft’s view and simulation distances alone.

| Location | Default requested radius in chunks |
| --- | ---: |
| Kamino | 48 |
| Coruscant | 64 |
| Bespin | 80 |
| Naboo, Geonosis, Kessel, Yavin 4, Ilum, Dathomir, Moraband and Mandalore | 96 |
| Orbit, small story sites and other mods’ terrain | Your DH setting |

For example, with a personal radius of 32, arriving over Coruscant requests 64. Flying back into orbit restores 32. To keep the boost smaller on all planets, set `planetLodRadius` to 48.

DH is optional. When the generating side has DH API 7, it can request the mod’s procedural terrain directly without loading Minecraft chunks. Nearby cells use full block columns. The outer rings can request one column per 2×2 or 4×4 area. New terrain fills over time and existing DH caches can remain visible until refreshed. Distant previews come from the original terrain. Player changes appear through normal chunk updates. On macOS with DH 3.4.1, the mod skips the unsupported distant cloud and beacon pass to keep terrain rendering active.

Beyond Cloud City’s outer docks, DH gets a single air span per empty column. The same shortcut applies to the mod’s nine empty orbits. A different orbit generator, non-air layers, structures or added decorations disable the orbit shortcut.

## Development

Run `python tools/fighterkit.py` to rebuild the two material atlases and their LabPBR maps. Regenerate the six shared inventory and flight meshes with `python tools/gen_classic_fighters.py`, `python tools/gen_republic_fighters.py` and `python tools/gen_ring_fighters.py`. Preview each generated item with `tools/modelkit/render_model.py`.

Set `POP_SHIP_PREVIEW=fighters` with `-PinstinctTests runClient` to capture the six cockpit and exterior views, ARC-170 deployment and recovery, and the Delta-7B jump to Coruscant in a fresh world. Look for `screenshots/ship-*.png` and the `SHIP` log messages.

Set `POP_FLIGHT_TEST=1` with `-PinstinctTests runClient` in a disposable client profile to exercise Coruscant, orbit, reentry, Bespin and the return home. Check the `APPROACH` log messages and `screenshots/flight-*.png`. Client and server must use matching builds for the transition packet.

Set `POP_SHIP_PREVIEW=manual` for manual controls or `POP_SHIP_PREVIEW=tern` for the opt-in `-PinstinctTests runClient` flight. Use a separate test profile with initial Minecraft setup complete. The flight creates a fresh world and saves screenshots under `screenshots/ship-*.png`. Run `python tools/gen_tern.py` to regenerate both models and the material maps.
