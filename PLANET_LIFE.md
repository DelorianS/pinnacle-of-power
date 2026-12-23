# Field guide to planetary life

Right-click a resident with an empty hand to hear them speak and read their dialogue. Ask again for another line. Orri brokers open the exchange. The freight counters, Tatooine guides and Ilum mentors retain their own interactions.

## Wildlife and patrols

Only the Overworld uses ordinary natural mob spawns, chunk-generation spawns and vanilla patrols. This includes passive animals as well as monsters. The Nether, End and other worlds keep their existing mobs. Spawner blocks, breeding, commands, spawn eggs, scripted encounters and the mod’s own settlements and wildlife still work.

A low howl beyond the ritual approach on Moraband signals an Ash Hound. On Tatooine, [Tusken hunting parties](TATOOINE.md#tusken-camps) move through the dunes after dark. Both encounters use already loaded terrain near exposed Survival or Adventure players. Peaceful difficulty or disabling `doMobSpawning` prevents new hunts.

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
- **Fight or flee.** Dodge or deflect stun bolts. Four hits in quick succession lead to 22 seconds of on-site detention once you reach safe ground. Stun fades between volleys. Officers can be injured or killed, which raises your alert.
- **Surrender.** Dismount on safe ground and use `/surrender`, click the surrender link in chat, or right-click an officer with an empty hand. Cooperating cuts detention to 12 seconds. Your inventory stays with you. The countdown pauses offline.
- **Customs.** A failed spice inspection also opens a warrant. A spoofed ID can hide a customs case. Outrunning a patrol leaves customs charges open until you pay a bribe or serve time. A bribe only settles customs charges. Serving time closes all active warrants and preserves unrelated history on your ID.

The officer textures can be rebuilt with Python and Pillow using `python tools/gen_watch.py`.

## Watching wildlife

- Offer wheat to a Dune Bellow or Rime Strider, berries to a Canopy Vix, iron nuggets to an Iron Tusk or Crater Mite, raw copper to a Rust Sail, and magma cream to a Cinder Newt.
- Watch for Rime Striders south of Ilum's threshold, and look for Canopy Vix beyond Theed. Herds can regroup and answer one another across short distances.
- The ten Ad Astra and Star Wars expansion surfaces use their native wildlife when the corresponding pack is present. Researchers visit temperate, breathable worlds and sometimes visit Overworld villages by day.
- Natural arrivals require mob spawning and simulated chunks near a player. Give the population time to arrive. Existing terrain needs no regeneration.

## Voice assets

The 45 clips in this update come from the supplied recording `KOTOR Alien Dialogue - Ithorians.mp3`. The English dialogue is original flavor text. The audio is alien speech and does not translate the lines literally.

To rebuild the clips and mouth timing, use Python with NumPy and SoundFile and run `python tools/gen_alien_voices.py "path/to/KOTOR Alien Dialogue - Ithorians.mp3"`. The script writes mono Ogg Vorbis files, sound registrations and the animation timing table. The source MP3 is kept outside the repository.
