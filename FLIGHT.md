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
| Mouse | Steer toward your view |
| W / S | Thrust / brake, then reverse |
| W + S | Brake to a hover |
| A / D | Strafe |
| Space | Lift |
| W + Sprint | Boost while the capacitor has charge |
| ← / → | Roll 360° left or right |
| ↑ / ↓ | Loop up or down through 360° |
| Hold grave accent (backtick) | Look around without steering. Release to face forward. |
| Scroll while holding free look | Move the Tern pilot's first-person camera along the aisle |
| F5 | Cycle cockpit and exterior views |
| M | Galaxy map |
| Sneak | Dismount |

Fly clear of the pad before tapping an arrow. Hold W at cruising speed for a round loop. Leave extra room below for a downward loop, especially when boosting. A roll turns the lateral and lift thrusters with the ship. Try holding Space through a roll to curve around the flight path. The Falcon takes longer to complete each maneuver. Automatic docking and hyperspace charging take priority.

In the Tern, the centre display shows speed, altitude and drive charge. F1 hides the game HUD while the instruments stay live. The aisle camera keeps the pilot seated and the ship flying. Passengers can look around freely from their seats.

## Development

Set `POP_SHIP_PREVIEW=tern` for the opt-in `-PinstinctTests runClient` flight. Use a separate test profile with initial Minecraft setup complete. The flight creates a fresh world and saves screenshots under `screenshots/ship-tern-*.png`. Run `python tools/gen_tern.py` to regenerate both models and the material maps.
