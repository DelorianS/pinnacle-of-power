# Tern shuttle and starship flight

The Tern seats a pilot and four passengers. Find it in Creative under Tools & Utilities or use `/give @s pinnacleofpower:tern_shuttle`. Deploy it on an open pad with space for the nose, fins and engines. Right-click to board. The first player aboard pilots.

In survival, upgrade a Wayfarer at a crafting table. The recipe consumes the Wayfarer.

| Left | Centre | Right |
| --- | --- | --- |
| Cyan concrete | Tinted glass | Cyan concrete |
| Iron block | Wayfarer Starship | Iron block |
| Blast furnace | Sea lantern | Blast furnace |

## Flying

The Wayfarer, Tern and Fillennium Falcon share these controls. Change the keys under Controls → Key Binds → Pinnacle of Power.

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

## Development

Set `POP_SHIP_PREVIEW=manual` for manual controls or `POP_SHIP_PREVIEW=tern` for the opt-in `-PinstinctTests runClient` flight. Use a separate test profile with initial Minecraft setup complete. The flight creates a fresh world and saves screenshots under `screenshots/ship-*.png`. Run `python tools/gen_tern.py` to regenerate both models and the material maps.
