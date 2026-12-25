# Field guide to planetary life

Right-click a resident with an empty hand to hear them speak and read their dialogue. Ask again for another line. Orri brokers open the exchange. The freight counters, Tatooine guides and Ilum mentors retain their own interactions.

## Wildlife and patrols

Only the Overworld uses ordinary natural mob spawns, chunk-generation spawns and vanilla patrols. This includes passive animals as well as monsters. The Nether, End and other worlds keep their existing mobs. Spawner blocks, breeding, commands, spawn eggs, scripted encounters and the mod’s own settlements and wildlife still work.

A low howl beyond the ritual approach on Moraband signals an Ash Hound. On Tatooine, [Tusken hunting parties](TATOOINE.md#tusken-camps) move through the dunes after dark. Both encounters use already loaded terrain near exposed Survival or Adventure players. Peaceful difficulty or disabling `doMobSpawning` prevents new hunts.

### Rancors

Listen for a roar in the forests beyond Dathomir’s Veil Tree. Wild rancors hunt players, reaching forward with both arms or stomping when you get close. Feed one **three pieces of raw beef, porkchop or mutton** to tame it. You can mix meats. Hearts mark the bond, and more meat heals an injured mount.

Only the owner can ride. Use an empty hand to mount, steer with the mouse and movement keys, and sneak to dismount. The rancor stays where you leave it. The mounted display shows your key bindings and the time until the next attack.

- **Attack** (left click) reaches up to 5¼ blocks ahead. Aim before you strike. The claws land after half a second.
- **Use** (right click) stomps the ground after 0.7 seconds, knocking back grounded enemies within four blocks in every direction.

You can also use the Rancor Spawn Egg or `/summon pinnacleofpower:rancor`.

## Otoh Gunga

Take a boat south from Theed’s Royal Quays. Follow the channel into the open lake and look for two lamps on a floating ring at **X 0, Z 454**. Dive between the chains, face south and swim through the pale blue arch at **0, 38, 458**. The Moonpool is dry inside. The same gate lets you swim back out.

The first glass bridge leads to the Pearl Council. From the council floor, head east for the lantern market, west for the kelp gardens or south for the navigators’ school. Right-click a Gungan with an empty hand for directions and stories. The submerged windows beneath your feet look into the flooded lower hulls.

Swim past the coral fans at dusk to see glow squid and schools of fish stir the plankton. Dolphins stay near open water. Fish and squid also visit other Naboo lakes, including previously explored water, while `doMobSpawning` is enabled. Set **Particles** to **All** for ripples of sunlight on the lake bed.

The city, its residents, the channel and the new reefs generate with fresh terrain. Existing chunks stay as you built them. For the whole city, use a save where the lake around **0, 512** is unexplored, or a new world.

Rebuild the city and its light and resident positions with `python tools/gen_otoh.py`. Use `python tools/gen_otoh.py preview` to render the buildings with BuildKit.

## Galactic HoloNet

Open **HoloNet** on the datapad or use `/holonet`. At ports, Night Line platforms and the Mos Eisley cantina, aim at the floating blue bulletin and sneak-right-click. Scroll or use the arrow keys to change channels. Read **Across the galaxy** before you travel. The local channel lists the next change in local time.

**Project** sends a life-size hologram of you to open ground three blocks ahead. Move, crouch or swing and nearby players see your projection follow along. Select **End cast** or use the same toggle command, `/holonet project`. The signal fades after 30 seconds and cuts out if you go invisible or move more than 24 blocks away.

Your datapad shows your own signal. On the HoloNet, move the cursor to turn a portrait. Player stories and Watch notices carry these portraits to street relays too. Offline subjects use a stand-in skin.

The wire remembers the last eight dispatches in your world. Compare the Republic headline for a Kessel escape with the broadcast on Free Rim Radio. Stop by Dexter’s afterward and look for Korruk. His crewmates have their own destinations in Theed and Mos Eisley.

| Destination | When to visit | What to look for |
| --- | --- | --- |
| [Night Line](NIGHT_LINE.md) | 09:24, 15:12, 18:48 | A duet outside the diner, then a Watch sweep, then the night market |
| [Mos Eisley](TATOOINE.md) | 11:54, 17:48 | Take shelter from the sand front. A fight breaks out by the cantina when the wind drops |
| Theed | 06:00, 12:24, 18:18 | The royal escort, the afternoon recital and the lantern festival |
| [Kessel](KESSEL.md) | 14:42, 16:06 | The lockdown drill sounds before the prisoner convoy leaves the apron |

**Watch bulletins** show active warrants. On Coruscant or Naboo, use `/holonet report` within 24 blocks of a visible suspect. The Watch takes the nearest identifiable suspect in sight. Stay within 48 blocks for a forced arrest within a minute to collect the posted bounty. A witness can collect once every 24,000 game ticks. A voluntary surrender pays no bounty.

**Meditate** on the HoloNet or use `/meditate` after Force training. Stand still on solid ground for three seconds. On worlds without a local schedule, visions follow Coruscant. Return to the dais on Ilum and the shrines on Moraband and Dathomir after making important choices.

## Port markets

For work, speak to a pilot, mechanic or surveyor on the apron. [Dockwire](DOCKWIRE.md) lists today's shift and freight routes. The first crew to clear the berth sets the market discount for the trading day.

Look for an Orri broker beside the landing lane. Aim at them within four blocks to see the market name and **Trade** near the bottom of your screen. Right-click the broker or open your trade datapad on that surface. Click once for a single item or Shift-click for as many as you can afford up to one stack. Customs restrictions still apply.

The regular price of a **Nutrition Bar** is 6 credits. Jedi Knights and respected members of the Order with a clear record get courtesy prices on local stock. Night Line counters offer night market rates from 18:48 until 03:36. The discounts do not stack. A bar restores three hunger icons and takes half the usual time to eat. The common shelf also has torches, redstone and milk buckets.

| Port | Market | Local stock |
| --- | --- | --- |
| Mos Eisley, Tatooine | Twin Suns Bazaar | Water buckets and cooked rabbit |
| Coruscant | Skyport Exchange | Compasses and clocks |
| Naboo | Theed Greenmarket | Honey bottles and golden carrots |
| Bespin | Cloud City Outfitters | Spyglasses and scaffolding |
| Geonosis | Arena Salvage | Shields and iron axes |
| Kessel | Shift Market | Iron pickaxes and ladders |
| Mandalore | Clan Quartermaster | Iron chestplates and anvils |
| Ilum | Glacier Outpost | Leather boots and powder snow buckets |

Kamino remains off the market network. The ordinary exchange still works there. Server-configured stock takes precedence over local prices.

## Skies and sound

Step outside and turn up **Ambient/Environment**. The wind and traffic fade under cover. Subtitles identify distant calls. The **Minimal** particle setting hides the extra ground effects and engine trails. Weather and traffic are local scenery. Passing ships cannot attack, land or be boarded.

| Surface | What to look and listen for |
| --- | --- |
| Tatooine | Watch both suns set west of Mos Eisley. Listen for droids around the markets and booming dunes beyond town. |
| [Kessel](KESSEL.md) | Watch the wind drag smoke across the pit. Under the rim, listen for ore crushers and the rhythm of three picks. |
| Geonosis | Look above the arena for orbital rings and pairs of drones. Listen for wings in the red dust. |
| Naboo | Watch the lake for glints and night lights. Marsh singers take over from reed birds after dusk. |
| Coruscant | Traffic grows louder above the lower levels. Listen for the transit chime between speeders. |
| Bespin | Follow the air lanes past the crescent moon and listen for the harbor horn. |
| Kamino | Platform beacons, breakers and patrols cut through the rain. |
| Ilum | Step outside the ice halls to see the aurora and hear the crystals resonate. |
| Dathomir | Green lights follow the path to the Veil Tree beneath two moons. |
| Moraband | Ash travels away from the gate. Listen for stone grinding in the valley. |
| Mandalore | A forge rings across the highlands as fighters pass over the court. |
| Endor, Hoth and Mustafar | Look up through the canopy for a gas giant, follow a patrol through the snow, or watch drones over the lava fields. |
| The Moon, Mercury and Mars | Listen to the suit fan, receiver and metal under thermal stress. Look for passing fragments overhead. |
| Venus and Glacio | Sulfurous haze and vents give way to snow and glacial resonance on the ice world. |

The separate planet music settings still control your soundtrack. Existing saves need no new terrain. To rebuild the original sky and sound assets, run `python tools/gen_satellites.py` and `python tools/gen_surface_audio.py` with NumPy, Pillow and SoundFile installed.

## Giants, storms and traces

Some things on these worlds are far bigger than you. They are local scenery on a shared clock, so everyone on a server sees the same one at the same moment. They cannot be hit or ridden, they never damage terrain, and nothing is written to your save.

| Where | What happens | When |
| --- | --- | --- |
| Bespin | Beldon herds drift past the ends of the piers. Light ripples down each bell and the calves answer the bull. | Six herds circle the city. One comes by about every 5 minutes. |
| Kamino | Three aiwhas burst from the sea, sweep around the platforms at deck height and dive again. | Every 75 seconds |
| Tatooine | A hump races through the sand, then a krayt dragon leaps over the dunes and buries itself. | At random in open, fairly level sand away from settlements. It stays down during a sandstorm. |
| Geonosis | The rings shed. Meteors fan out from one point in the sky and larger pieces strike beyond the ridges. | For about 85 seconds every 7 minutes |
| Mustafar | The volcano on the horizon erupts with lava bombs and lightning in the ash. | For about 45 seconds every 2½ minutes |

Watch for the flash, then listen. Sound from a distant strike or eruption takes a few seconds to reach you.

Walk across sand or snow on any planet and you leave prints. So do residents, creatures and other players. The trail lasts about a minute in a light wind. A storm wipes it away in seconds. On Hoth, Ilum and Glacio you can see people breathe, faster when they sprint.

The **Minimal** particle setting hides dust, spray and breath. **Hide Lightning Flashes** turns off the lightning in the ash cloud. Lodestone's screenshake setting controls the tremors.

Rebuild the skins with `python tools/gen_wild.py textures` and the recordings with `python tools/gen_wild.py audio`.

## New arrivals

| Resident | Look for | Where to meet one |
| --- | --- | --- |
| Ithorian Botanist | An arched neck, two side mouths and a seedling in a brass flask | Theed, Coruscant, Tatooine or a visiting field expedition |
| Seln Surveyor | Four eyes, mobile ears and an instrument pack | Tatooine markets, Kamino, Coruscant or a field expedition |
| Veyr Navigator | Facial tendrils, blue eyes and a light mantle | Naboo's quays, Kamino's atriums or Coruscant |

Creative mode has a spawn egg for each species. Each citizen species has six outfits, including a cross-body wrap, field vest, ceremonial robe, workshop apron and shoulder mantle alongside their usual uniform. Look for split hems that move with the legs, buckles, contrast stitching and tools. Each animal has three palettes. Appearance and voice stay with the individual across saves.

## Royal Naboo Security and the Coruscant Guard

In Survival and Adventure, type `/law` to check your warrant, which disguises the patrol has identified, and the time left to escape or serve. The two worlds share warrants. On Naboo, look for burgundy coats and silver-scoped pistols. Red-striped clone guards carry carbines on Coruscant. Police operate on the two planet surfaces. You can still fight invading battle droids freely.

| Incident | Initial alert | Time out of sight | Maximum assigned officers |
| --- | --- | --- | --- |
| Assaulting a citizen, villager, iron golem or player without a warrant | 1 | 45 seconds | 2 |
| Attacking a guard or field clone | 2 | 60 seconds | 3 |
| Killing a protected person | 3 | 75 seconds | 4 |

Repeated incidents can raise your alert. The top-right display shows the current level, whether guards see you and how much stun has built up. A patrol that loses you goes to your last known position. Time spent offline or away from both planets does not count toward escape.

- **Hide.** Equip a Jedi Cloak or wear a Forged Helmet. Committing a crime identifies every type of disguise worn at the time. Swapping helmets, dyeing a cloak or changing its hood leaves that type flagged for the case. Remove flagged gear before switching to a clean type. Use `/cloak remove` to take off the cloak.
- **Head underground.** On Coruscant, ride a skyport lift at X 96, Z ±26 down to the Works or [Night Line](NIGHT_LINE.md). Below Y 27, even a level 3 pursuit ends after **four seconds** out of contact. Turn a corner or get more than five blocks from inspectors to shed your stun. Only one guard can pursue you there and reinforcements stay topside. Quick escapes give no pursuit reputation bonus.
- **Fight or flee.** Dodge or deflect stun bolts. Four hits in quick succession lead to arrest once you reach safe ground. Stun fades between volleys. Injuring or killing an officer raises your alert.
- **Surrender.** Dismount on safe ground and use `/surrender`, click the surrender link in chat, or right-click an officer with an empty hand. On Naboo, cooperating shortens a 22-second local hold to 12 seconds. On Coruscant, it halves your prison term. You keep your inventory and the countdown pauses offline.
- **Customs.** A failed spice inspection also opens a warrant. A spoofed ID can hide a customs case. Outrunning a patrol leaves customs charges open until you pay a bribe or serve time. A bribe only settles customs charges. Serving time closes all active warrants and preserves unrelated history on your ID.

The officer textures can be rebuilt with Python and Pillow using `python tools/gen_watch.py`.

## Republic Prison

Look for the tower with a broad landing crown south of the Coruscant skyport. If you have no open warrants, use the blue screen at the **south reception desk, 96, 85, 812**. Visitors can meet the crew, play Eleven and help a friend escape. Type `/law leave` to check out.

When arrested, you arrive in an open cell overlooking the watchtower. At alert levels 1, 2 and 3, forced sentences last **90, 120 and 150 seconds**. Surrender takes **45, 60 or 75 seconds**. Explore both decks and right-click people and lit consoles. Combat, powers, travel and building are restricted. Type `/law` to check your time and next task.

| Activity | Where to go | Time off, once per sentence |
| --- | --- | --- |
| Medical run | Take a kit from the west infirmary to the south laundry. Report to Officer Tarn on the west side of the central tower. | 20 seconds |
| Circuit repair | Use the east workshop screen. Step on the three colored pads in the displayed order. Sneak and use the screen again to turn in the repair. | 30 seconds, consumes the override |
| Roll call | At the bell, take either staircase to the upper bridge over the yard. Reach its center before the ten-second call ends. | 15 seconds |
| Eleven | Visit Pell in the southwest cell. Right-click to roll. Sneak and right-click to bank a total of 8 through 11. A higher total busts. | 10 to 25 seconds for your first banked roll |

Serving your time closes active warrants and returns you to the arrest site if it's safe. The skyport and reception are backup exits. If your save already has older buildings on the site, the Watch uses a short local hold when it can't transfer you. Existing chunks are left intact.

### Breaking out

1. Get a spare ration at the north mess. Trade it to Nix in the northeast cell for a wrench.
2. Solve the east workshop circuit and **keep the override**. If you already turned in a repair, solve a fresh circuit.
3. Use the south laundry screen. If you're carrying a medkit, deliver it first. With the wrench and override ready, a visitor can sneak and use the same screen near you to jam the scanners for 25 seconds, once per sentence.
4. Face the screen, turn right behind the dryers and enter the vent. Reach the end and use the exhaust grate within **25 seconds**. Run on green and hold sneak through each red scan. Getting caught sends you back to your cell with the tools to try again.

The chute drops you at Skyport Central on the Night Line. Escape goes on your record and leaves at least a level 2 alert. Stay out of the inspectors’ sight for four seconds to shake pursuit. Customs still wants its bribe or a served sentence.

### Planning a break with other inmates

Friends remember you across sentences. **Sneak and right-click a friend** to invite them on this break. You can recruit either or both. Check `/law` for your crew, next step and riot signal.

| Friend | How to earn their trust | What they do |
| --- | --- | --- |
| Nix, northeast cell | Share a spare ration from the north mess. | Brings a wrench, even on later visits, and marks turns in blue. During a riot, Nix can open the laundry vent without a workshop override. |
| Pell, southwest cell | Bank 8 through 11 in Eleven. Sneak and right-click again after banking to invite Pell. | Loops the scanner feed for your entire run. Take a wrench and workshop override for a quiet escape. |

Use the laundry screen when you're ready. Your friends take a parallel shaft and regroup with you at Skyport Central before splitting up.

### Riots and lockdown

Sneak and right-click the **north mess screen** to bang the trays. With a friend on your crew, you can also signal a riot from anywhere inside the prison with `/law riot`. For a fast break with Nix, get to the **south laundry** first, signal the riot, then use the screen.

Both officers rush to the crowd. **Every inmate gets 20 seconds without scans.** The guards give a five-second warning. Use the exhaust grate before the riot timer expires, even if the fans have time left.

**Lockdown lasts 10 seconds.** The guards recall remaining inmates to their cells, cancel open vent runs and suspend work, trades and visits. Sentences keep counting down. Visitors can still use `/law leave`. After the all-clear, your crew and tools are still available. Each inmate can start one riot per sentence, with a 45-second wait for the whole prison after lockdown.

For previews run `python tools/republic_prison.py`. Append `bake` to validate the routes and rebuild the terrain plan.

## Watching wildlife

- Offer wheat to a Dune Bellow or Rime Strider, berries to a Canopy Vix, iron nuggets to an Iron Tusk or Crater Mite, raw copper to a Rust Sail, and magma cream to a Cinder Newt.
- Watch for Rime Striders south of Ilum's threshold, and look for Canopy Vix beyond Theed. Herds can regroup and answer one another across short distances.
- The ten Ad Astra and Star Wars expansion surfaces use their native wildlife when the corresponding pack is present. Researchers visit temperate, breathable worlds and sometimes visit Overworld villages by day.
- Natural arrivals require mob spawning and simulated chunks near a player. Give the population time to arrive. Existing terrain needs no regeneration.

## Voice assets

The 45 clips in this update come from the supplied recording `KOTOR Alien Dialogue - Ithorians.mp3`. The English dialogue is original flavor text. The audio is alien speech and does not translate the lines literally.

To rebuild the clips and mouth timing, use Python with NumPy and SoundFile and run `python tools/gen_alien_voices.py "path/to/KOTOR Alien Dialogue - Ithorians.mp3"`. The script writes mono Ogg Vorbis files, sound registrations and the animation timing table. The source MP3 is kept outside the repository.
