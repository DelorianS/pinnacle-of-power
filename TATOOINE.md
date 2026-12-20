# Tatooine field guide

Choose **Tatooine** on the ship's galaxy map. A direct jump from another planet brings you in over the southern workshops of Mos Eisley, looking north. Descending from Tatooine orbit keeps your horizontal coordinates.

| Destination | X | Z | What to look for |
| --- | ---: | ---: | --- |
| Mos Eisley | -2040 | 1032 | Follow the towers to the circular berth. The north and south stairs lead to the landing pad. |
| Mos Eisley airfield | -2040 | 1224 | Follow the inset lights south of town to the transit gate. The long strip serves Venators, and the eight numbered bays are to the east. |
| Jabba’s palace | -2040 | 776 | Follow the tall watchtower north of Mos Eisley. Enter from the south at Z 801. |
| Cantina | -2064 | 1057 | Look west from the stalls for a blue and white sign. Enter through the east or south arch. |
| Mos Espa | -1528 | 1032 | Travel 512 blocks east from Mos Eisley. Follow the striped sails north through the bazaar. |
| Boonta Circuit | -1528 | 1005 | Right-click the finish stripe with an empty hand or use `/pod` to enter a race. |

Right-click a Veli guide with an empty hand for directions. Orri brokers offer the exchange. Street residents use the local population cap and require mob spawning to be enabled.

## Inside Jabba’s palace

Follow the bronze floor studs through the gate and cross the grille to the dais. Right-click **Jabba** himself to take a warrant or collect payment. Varko stays near the throne and gives advice. Speak to the other residents with an empty hand.

- Dova runs the exchange behind the counter **east of the court**. Go around the south end of the bar to find the musicians. Their set uses the Jukebox/Note Blocks volume control. Insert a disc into the stage jukebox to give them a break.
- A ladder between the **west booths** leads to the lookout. The low passage on the west side of the throne leads to the boilers. Look for the stairs near the back wall to get beneath the grille.
- Take the passage under the blue lantern **east of the throne** to reach the holding cells.

The palace generates in fresh chunks 256 blocks north of Mos Eisley. Existing builds stay in place. On an older save, look for Jabba on the old dais or on open ground near X -2040, Z 770. The new household and light effects need the new building.

Star Wars Expansion 4.3.0 supplies Jabba’s model, idle animation and voice when installed. The mod includes a separate animated model and uses a lower-pitched local voice when those resources are absent.

## Bounty hunting

Use `/bounty` anywhere for directions or your current file. Both contacts work on the Ad Astra and Star Wars Planets surface `swplanets:tatooine`. Right-click a contact to see two target portraits, the terms and the exact payout. Pick one contract at a time. A new pair is available after a successful delivery, or ten seconds after failing or using `/bounty abandon`.

| Contact | Location | Deadline | Base fee |
| --- | --- | --- | --- |
| Gingar | Just inside the east entrance of the Mos Eisley cantina at X -2056, Z 1057 | 12 minutes | 475–850 credits |
| Jabba the Hutt | Palace dais at X -2040, Z 770. Enter through the south arch | 24 minutes | 1,550–3,200 credits |

Gingar keeps you near Mos Eisley. Palace marks may be in Mos Espa, Theed or Coruscant. The tracker shows the destination, then distance and compass direction. Jobs continue across travel and saves. The clock runs while you are online, including the return journey. Your first ten deliveries each add 15 credits to future local fees and 35 to palace fees.

### Rarity and rewards

The board shows the fee you lock in when you sign, including your past deliveries, species and Guild bonuses. Each tier also guarantees supplies and Guild standing at handover. The standing shown is the base amount before species bonuses and the reputation cap.

| Rarity | Base credits | Guaranteed supplies | Base Guild standing |
| --- | --- | --- | --- |
| Common | 475–500 | 2 nutrition bars | 75 |
| Uncommon | 625–650 | 2 ender pearls | 95 |
| Rare | 825–850 locally or 1,550–1,650 at the palace | 1 golden apple | 140 |
| Epic | 2,250–2,350 | 3 diamonds | 180 |
| Legendary | 3,000–3,200 | 1 netherite ingot | 240 |

Gingar offers five Common, three Uncommon and two Rare files per ten offers in each column. Jabba offers four Rare, three Epic and one Legendary per eight. Your player ID sets your starting point in the rotation. Signing advances both boards. Reopening them keeps the same offers. Destinations unavailable on the server are skipped.

A silent capture or long shot adds **15% of the signed fee**, rounded down, and **50% extra Galactic XP**. Use `/bounty` after securing proof to check the final payment. If your inventory or credit balance is full, make room and try again before the deadline.

### Live capture

1. Approach from behind or use solid cover. A local mark scans up to 23 blocks away. Palace marks scan up to 32 blocks with a wider field of view. Sneaking reduces those distances by a fifth. If your mark spots you beyond **8 blocks locally or 5 on a palace job**, the contract fails. A close sighting starts a chase. Stay close or break sight.
2. Distant citizens and patrols can report the capture while you apply restraints. Watch for the witness warning before starting. A bystander must have a clear view and be farther than the close-sighting distance, up to 16 blocks for Gingar or 22 for the palace.
3. Get within three blocks on foot and right-click the mark with your main hand empty. The contract supplies the binders. Stay close, keep that hand empty and avoid damage for 1.5 seconds locally or 2.5 seconds on palace jobs. Broken restraints can be retried after 1.5 seconds. Killing a live target voids the fee.
4. Once the transport pod seals, return to the issuing contact and right-click for payment. The prisoner travels in the contract record. You do not need a spare passenger seat.

For a **silent capture**, approach unseen before the mark is alerted and stay crouched throughout the bind. Hand over the prisoner for the skill bonus. Hunters can spend points on [Quick binders](CHRONICLE.md#field-training) between jobs.

### Assassination

The killing blow must be yours. Finish the mark with a projectile from at least 16 blocks away for a **long shot** and 50% extra Galactic XP at handover. Runners flee. Armed marks use blasters and can retreat when wounded. Attacking a mark on Naboo or Coruscant triggers local law enforcement. Check `/law` for your warrant and disguise status. **Death, surrender or forced detention at any point before collection fails an assassination**, even after the kill. Return to the issuing contact before the deadline.

## Race day

Use **/pod join** on foot near the stripe. The first entry opens a 12-second sign-up period followed by three seconds on the grid. Invite up to three other players. NPCs fill the six starting slots. The circuit guides your pod around the bends. Use W for throttle, S for brakes and A/D to change lanes. Try third-person view with F5.

Aim for cyan arrows and avoid red strips. The next boost direction and distance appear beside your lap and position. Riding the outside rail slows you down. Finish three laps within two minutes. Shift or **/pod leave** retires without a prize.

Entry is free. First through sixth place earn 500, 325, 220, 140, 100 and 75 credits respectively. Open **/pod** between races to buy engine speed, steering response and longer boosts. Each part has three permanent tiers costing 250, 500 and 750 credits. On older tracks pods rise above the original scenery, so follow the directional display.

## Worlds and saves

The towns generate in new chunks on `swplanets:tatooine` from Ad Astra and Star Wars Planets. Elevations vary with terrain. If you already explored these coordinates, existing chunks keep their previous terrain and builds. A fresh test world will show both towns in full.

New chunks on Tatooine, Hoth and Endor also get their own ground:
- **Tatooine:** rippled dune sand, cracked hardpan and salt pans on the flats, and banded rust-and-ochre cliffs. Wind drifts pile against rock, and pebbles lie scattered on the desert pavement.
- **Hoth:** wind-packed snow with sastrugi ridges, blue glacier fields with ice shards, and layered ice cliffs over frostbitten rock.
- **Endor:** a needle-strewn forest floor with leaf litter and dark loam in the hollows. Roots heave around the giant trunks, and bracket fungus grows on the bark.

Chunks you have already explored keep their old ground. The towns' surroundings are left as they were.

Star Wars Expansion supplies optional materials for the settlements, desert rock bands, Hoth snow, Endor logs and Theed's waterfront. Without it, the generators use Minecraft blocks. Existing dimensions and save folders stay separate, including the expansion's own Tatooine.
