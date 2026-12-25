# Venator and Providence flight manual

## Sith fleet command

Take the **Sith Lord** oath at the Ashen Gate on Moraband to command a Providence-class dreadnaught and two sister ships. Existing Sith Lords qualify immediately.

Fly a solo Wayfarer into orbit and choose **Board Providence** on the galaxy map or use `/providence board`. Creative captains can board from the ground. Use `/providence helm` at the bridge, **F** to start the encounter and **G** to direct the formation. Watch the side hangars open when the Kites launch.

Use `/providence` in place of `/venator` anywhere below. Both commands use your saved oath and the same berth. The Providence shares the walkable command deck, crew, eight Kites, Wayfarer, ground squads and landing sites with the Venator. The Sith oath leaves Jedi objectives and Republic rank locked.

## Earn command

Take the council oath on Ilum to become a **Jedi Knight**. Resolve [The Stolen Chart](CHRONICLE.md#the-stolen-chart), follow the echoes on Moraband, answer the distress call and save Kamino. Hold the platform for 90 seconds with eight team kills or restore all three beacons in Peaceful. The Republic Army commissions you as **General** and assigns one Venator. Existing free-study Knights who completed the defence also qualify. The Jedi tab under **U → Quests** shows your command limit.

Return to Ilum and kneel at the council seal for four seconds to become a **Jedi Master**. Two more Venators join your formation the next time you board or take the helm. Your flagship keeps its bridge, crew and shuttle. The two sister ships have their own hulls, engines and guns. Use **G** at the helm to order all three ships into formation. The two small hull bars below the Venator count show the condition of your sister ships. Lost ships return at the next engagement.

Faction standing and `/forceall` cannot grant command. Anyone can still join an invited crew. Returning captains from earlier saves can retrieve an already docked shuttle with `/venator board` and `/venator leave`. If the ship is landed, use `/venator takeoff` first to free the runway.

## Boarding

Once commissioned in Creative, run `/venator board` from the ground. In Survival, fly a Wayfarer into orbit alone, open its galaxy map with **M** and select **Board Venator**. The command also works aboard the shuttle. Complete any active jump first.

You arrive on the command deck facing the helm. Right-click the white helm light at the end of the central walkway or use `/venator helm` on the bridge. Speak to the crew for a briefing. Take either side stairway down to the hangars and right-click the center of a parked Kite to launch it yourself. Each hangar houses four interceptors. If all pilots are already deployed, recall the wing at the helm and wait for a free pad.

**Esc** releases the console and returns you to the deck. Use the red switch by the rear hatch or `/venator leave` to disembark. In Survival this launches your docked Wayfarer. A Creative ground visit can return to its starting point before a jump. If you saved aboard a pre-0.27 ship with your shuttle still outside, use `/venator leave` once and board again to bring it into the hangar.

## Landing and takeoff

In orbit over **Coruscant, Naboo or Tatooine**, press **V** while piloting or **sneak and use the white helm light** on foot. Select **Land at starport**. Finish any battle and recall fighters first. The crew can watch from the bridge or bow. Players on the ground should stand on the numbered pad side of the pier and keep the runway clear.

1. Wait for **Ramp open**, turn around and follow the gold markings to the hatch left of the engineering passage.
2. Walk through the doorway and down the stairs. To board again, walk up the same stairs. Invited crew keep a return pass while the ship is docked, including across server restarts.
3. Use the white helm light and choose **Take off**. The panel asks for confirmation if crew have shore passes. Takeoff ends those passes. A player standing on the stairs or runway blocks departure.

The helm panel closes when you select a flight action. Press **Esc** to leave the panel without issuing an order. The captain can still use `/venator land` and `/venator takeoff`.

## Invite a crew

1. Open the helm panel, choose **Crew**, then **Invite** next to a friend. You can also type `/venator invite <player>`.
2. The invited player can click the message or run `/venator join <captain>` within two minutes. Leave any vehicle or Falcon cabin first.
3. Take the helm. Passengers can walk past the consoles or use a blue and gold tram terminal to reach Observation. The bow is farther forward and lower than the command tower. A close pass can fill one window and vanish behind a pillar in the other.
4. While docked, walking out of the hatch takes guests to the pier. To return to the place they joined from, guests can use `/venator leave` aboard the ship or use the red switch in orbit. The captain can use **Crew → Dismiss** or `/venator dismiss <player>` to send a guest back. If the return site is blocked the emergency exit leads to world spawn.

Only the owner can fly the flagship, jump, launch the shuttle or take a Kite out. Visitors keep their own ships. They can rejoin the world aboard the same deck after a restart. If the captain leaves the controls, the engagement pauses until they return.

## Ground operations

The low plotting table to your left as you enter the bridge projects a troop transport. Right-click the console for the current fronts, port coordinates and recovery timers. The same report is available with `/venator front`.

1. Orbit **Coruscant** or **Naboo** and leave the helm with **Esc**. As captain, sneak and right-click the plotting table or run `/venator deploy`. You transfer directly to the port and the transport flies in with four troopers. Your Wayfarer stays docked.
2. Players already on foot within 48 blocks of the port can also use `/venator deploy`. Up to two commanders can field one squad each. The first deployment starts the defence if the port is quiet and ready.
3. Aim at your destination or an invading droid, then press **comma** to open Squad orders. Right-click a trooper to select them directly. Select **All** (0), **Blue** (B), **Gold** (G), or troopers **1–4**. Use the buttons or the shortcuts below.
4. Clear three waves in three minutes. Check the boss bar for time and remaining droids. The final wave has a marked section leader. Commanders present at victory earn 120 credits each. Surviving clones return to duty when the encounter ends.
5. To return to your carrier, stand on foot within 16 blocks of the port and use `/venator extract`. Leaving an empty front unattended for 15 seconds ends the defence.

| Order | Key | Example | Effect |
| --- | --- | --- | --- |
| Follow | F | `/clones follow` | Form two pairs behind you |
| Hold | H | `/clones hold gold` | Guard the current positions |
| Move | M | `/clones move blue` | Move to reachable terrain under your crosshair within 36 blocks |
| Focus | X | `/clones focus 3` | Prioritize a visible invading droid within 36 blocks for ten seconds |

Use `/clones` for squad health, distance and orders. The command range is 96 blocks. Keep the fight within 48 blocks of the port.

On Easy, Normal or Hard, a port can come under automatic attack after five minutes of continuous nearby Survival or Adventure activity on foot with mob spawning enabled. Each port has its own cooldown. Manual deployments resume after three minutes. Automatic attacks have a fifteen-minute grace period before the presence timer starts again. Restarting the server clears active battles and retains cooldowns and captains' extraction rights.

## Reading the windows

The physical bridge is the default view at the helm. Right-click the white floor light to face the forward glass. Stairs beside the aft entrance lead down to the recessed crew stations on either side of the walkway. The windows show the fleet, orbital horizon and hyperspace from the viewer's position. Hold the middle mouse button and drag to look around while steering. The view eases back to forward when you let go. Use **F1** for a clean view. The **Damage Tilt** slider controls impact motion and edge lighting. The upper-left display gives its orbit, position and compass heading. Use those coordinates to rendezvous in space. The coordinates on Minecraft's debug screen belong to the walkable deck. If a custom world supplies no planet image, use the orbit name.

## Boost and braking

On a Wayfarer or Falcon, hold **Sprint + Forward** (normally **Left Ctrl + W**) to burn. Release Sprint to return to cruise. **W + S** brakes to a hover. Look where you want to go, use **A / D** for lateral thrust and **Space** to lift off. Atmospheric flight grips more in a turn. Orbit is faster and carries more momentum. The Falcon takes longer to swing around and stop. Use short bursts near a landing pad.

A full charge lasts 2.5 seconds. Recharging begins 0.9 seconds after release. If you run dry, wait for 40% before the next burst. The Venator and each piloted Kite have their own charge. Shield surge uses a separate cooldown. Minecraft's **FOV Effects** slider controls the speed zoom.

## Hyperspace and shore leave

1. At the flagship helm press **M**. Finish any ongoing engagement and recall the wing with **R** first. Wait for all deployed fighters to return.
2. Select a world and click **Jump to orbit**. The five-second charge can be cancelled with **Esc**. The bridge chart offers free transfers between available surface and orbit pairs. Check the suit and temperature requirements before you leave.
3. After arrival press **Esc**. Right-click the Wayfarer on the red-bordered center lane between the two hangars or use `/venator launch`. The eight Kites stay assigned to local defense. Creative commanders commissioning on foot receive one Wayfarer.
4. Descend to **Y 48** to enter the atmosphere, then fly to a landing site. To return, climb 32 blocks above the build limit. The carrier stays at its last coordinates, even if you visit other planets or restart the server.
5. Use `/venator locate` for the orbit and XYZ. In that orbit the Wayfarer shows the range, heading and altitude. Approach within **550 blocks** of the center, then use **M → Board Venator** or `/venator board`. Bring your own solo Wayfarer. If one is already docked, you can board on foot in range to retrieve it. Creative also allows remote boarding.

## Ship tour

The deck runs 500 blocks from the twin ion cores aft to the bow observation gallery. Follow the pressure hatch behind the helm for signals and engineering. In the other direction, take the side stairs through the hangars and follow the center lane through the forward door. The route continues through tactical operations, cargo, medical, bunks, mess, the oxygen garden and survey to the bow.

In the hangars, take either wide central staircase to the elevated walkway. The shuttle docks underneath it. Cross aisles between the blue screens lead to the outer fighter pads. The two red-and-white transports under the cranes are scenery.

For fast travel, look for a three-block blue panel above a white lamp with gold floor trim. Right-click its central column to advance one stop. Sneak and right-click to reverse. The route loops between engineering, the bridge, hangars, tactical, crew quarters, conservatory and observation. The red airlock switch still takes you off the ship.

Existing ships refit once when boarded or when you load a save aboard. This rebuilds the protected deck in its current berth with sloped supports, consoles and ceiling trim. Ships with all 37 duty stations keep their crew. Earlier ships gain the 22 additional stations. The first visit may take a few seconds. Back up worlds with custom edits in the ship dimension before updating.

## Building with slopes

Find Brushed Titanium, Carbon Cladding and Smooth Sandstone slopes under Building Blocks in Creative. A stonecutter makes two slopes from an iron block, polished deepslate or smooth sandstone respectively. Face the tall end of the slope while placing it. Click the upper half of a wall or the underside of a block for an inverted slope.

## Flight stations

| Control | Action |
| --- | --- |
| W / S | Accelerate or reverse. Release to slow down. |
| Ctrl + W | Hold for boost. Watch the charge bar above the speed readout. |
| W + S | Brake hard and turn more tightly |
| A / D | Bank into a turn |
| Q / E | Slide sideways |
| Space / Shift | Ascend or descend |
| Hold right mouse | Point away from center to steer and pitch |
| Left mouse | Click a hostile contact or the siege alert to target it. Hold to fire guns and lock torpedoes onto cruisers. |
| Tab | Cycle enemy contacts, including those outside the current window |
| G | Cycle Venator and escort orders at the flagship helm |
| R | Launch the wing or signal it to return |
| B | Restore up to 850 shield and reduce incoming damage for 3.75 seconds. Recharges in 23 seconds. |
| F | Start an engagement or restart after victory or defeat |
| C | Cycle physical bridge, chase and tactical views. Kites have a cockpit view. |
| Mouse wheel / middle drag | Zoom or rotate the external camera |
| V | Open the captain’s landing and crew panel at the flagship helm |
| H / F1 | Show the control card or hide the display |
| Esc | Return to the deck |

## Battle of the orbital approaches

Press **F** to deploy four allied Lancer escorts. The enemy sends three, four and five cruisers in successive waves, each with five drones. The escorts are separate from the eight Kites and follow your orders. Press **G** to cycle among them.

| Order | Escort behavior |
| --- | --- |
| Screen | Stay in formation ahead of the flagship and prioritize incoming threats. |
| Focus fire | Close on the locked contact and concentrate fire. Click a ship through the glass or use Tab to change targets. |
| Flank | Split into pairs around enemy ships and deliver stronger close-range broadsides. |

**Watch for the siege beam.** At the start of each wave a cruiser on one flank charges for six seconds. Look for the red chevron and the glow between its bows. Click the countdown to target that cruiser, hold the left mouse button and order **Focus fire** to destroy it before it fires. If it survives, press **B** in the last three seconds. A shield surge cuts the 400-point hit to 100. The alert turns blue when your surge will last through the shot.

**Hold fire on a cruiser for 2.5 seconds** to launch a pair of guided torpedoes. The blue bar under your hull gauges shows lock progress. Releasing the button, switching targets or losing the firing angle breaks an unfinished lock. Once the bar turns gold, you can turn away or pick another target. The pair strikes one second later for 340 damage in total. Drones only need guns.

Press **R** to send your Kites after the fighter screen. Amber brackets mark your target. The white and blue bars show carrier hull and shields. A third gold bar shows your fighter hull when flying a Kite. The center bar shows gun heat. The torpedo lock keeps building while the guns cool.

The carrier can engage a selected target within 2,300 blocks. The Kite has a 1,050-block forward firing cone. Stay within 2,600 blocks of the mothership. The clone crew fires covering salvos at your target during a personal sortie. Losing an interceptor switches you to the flagship’s chase view while the deck crew prepares a replacement. Repairs take 17 seconds of active flight time. Recalling your wing opens the dorsal doors for recovery.

## World and multiplayer behavior

The server records one flagship, its formation and encounter per commander, stationed in the last orbit reached. A ground start in Creative uses Coruscant orbit. Other players nearby in that orbit can see the fleet. The walkable flagship is the only boardable capital ship. The other capital ships maneuver in the same orbital simulation. The hull spans 500 world units and uses a fleet simulation independent of terrain chunks. In space the exterior has no terrain collision. At the starport the landed ship is built from solid blocks.

The bridge and two hangars are walkable Minecraft builds in a separate protected dimension. The ship, cockpit and decks share the same eight fighter slots. Battle time pauses when you leave the controls, including while walking the deck. Your ship and encounter persist between sessions. Use matching builds on the client and server. The fleet feed uses protocol 79 to share target IDs, launch positions and weapon timers.

## Battle preview for development

Set `POP_BATTLE_PREVIEW=1` and run `gradlew.bat -PinstinctTests -PlandingPreview runClient` with Minecraft’s initial accessibility setup complete in `build/flightClient`. The script creates a disposable world, opens the bridge, holds fire through the first cruiser loss and launches a Kite. Check `build/flightClient/screenshots/battle-*.png` for bridge, chase, tactical and cockpit views. Unset the variable to run the usual landing preview.
