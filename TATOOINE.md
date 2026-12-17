# Tatooine field guide

Choose **Tatooine** on the ship's galaxy map. A direct jump from another planet brings you in over the southern workshops of Mos Eisley, looking north. Descending from Tatooine orbit keeps your horizontal coordinates.

| Destination | X | Z | What to look for |
| --- | ---: | ---: | --- |
| Mos Eisley | -2040 | 1032 | Follow the towers to the circular berth. The north and south stairs lead to the landing pad. |
| Cantina | -2064 | 1057 | Look west from the stalls for a blue and white sign. Enter through the east or south arch. |
| Mos Espa | -1528 | 1032 | Travel 512 blocks east from Mos Eisley. Follow the striped sails north through the bazaar. |
| Boonta Circuit | -1528 | 1005 | Right-click the finish stripe with an empty hand or use `/pod` to enter a race. |

Right-click a Veli guide with an empty hand for directions. Orri brokers offer the exchange. Residents use the local population cap and require mob spawning to be enabled.

## Bounty hunting

Use `/bounty` anywhere for directions or your current file. Both contacts work on the Ad Astra and Star Wars Planets surface `swplanets:tatooine`. Right-click a contact to see two target portraits, the terms and the exact payout. Pick one contract at a time. A new pair is available after a successful delivery, or ten seconds after failing or using `/bounty abandon`.

| Contact | Location | Deadline | Base fee |
| --- | --- | --- | --- |
| Gingar | Just inside the east entrance of the Mos Eisley cantina at X -2056, Z 1057 | 12 minutes | 390–545 credits |
| Varko, issuing Jabba's orders | Palace dais at X -2040, Z 770. Enter through the south arch | 24 minutes | 1,330–2,210 credits |

Gingar keeps you near Mos Eisley. Palace marks may be in Mos Espa, Theed or Coruscant. The tracker shows the destination, then distance and compass direction. Jobs continue across travel and saves. The clock runs while you are online, including the return journey. Your first ten deliveries each add 15 credits to future local fees and 35 to palace fees.

### Live capture

1. Approach from behind or use solid cover. A local mark scans up to 23 blocks away. Palace marks scan up to 32 blocks with a wider field of view. Sneaking reduces those distances by a fifth. If your mark spots you beyond **8 blocks locally or 5 on a palace job**, the contract fails. A close sighting starts a chase. Stay close or break sight.
2. Distant citizens and patrols can report the capture while you apply restraints. Watch for the witness warning before starting. A bystander must have a clear view and be farther than the close-sighting distance, up to 16 blocks for Gingar or 22 for the palace.
3. Get within three blocks on foot and right-click the mark with your main hand empty. The contract supplies the binders. Stay close, keep that hand empty and avoid damage for 1.5 seconds locally or 2.5 seconds on palace jobs. Broken restraints can be retried after 1.5 seconds. Killing a live target voids the fee.
4. Once the transport pod seals, return to the issuing contact and right-click for payment. The prisoner travels in the contract record. You do not need a spare passenger seat.

### Assassination

The killing blow must be yours. Runners flee. Armed marks use blasters and can retreat when wounded. Attacking a mark on Naboo or Coruscant triggers local law enforcement. Check `/law` for your warrant and disguise status. **Death, surrender or forced detention at any point before collection fails an assassination**, even after the kill. Return to the issuing contact before the deadline.

The palace generates in new chunks 256 blocks north of Mos Eisley. If your save already generated that area, Varko meets you on the surface at the same coordinates. Existing terrain is left intact.

## Race day

Use **/pod join** on foot near the stripe. The first entry opens a 12-second sign-up period followed by three seconds on the grid. Invite up to three other players. NPCs fill the six starting slots. The circuit guides your pod around the bends. Use W for throttle, S for brakes and A/D to change lanes. Try third-person view with F5.

Aim for cyan arrows and avoid red strips. The next boost direction and distance appear beside your lap and position. Riding the outside rail slows you down. Finish three laps within two minutes. Shift or **/pod leave** retires without a prize.

Entry is free. First through sixth place earn 500, 325, 220, 140, 100 and 75 credits respectively. Open **/pod** between races to buy engine speed, steering response and longer boosts. Each part has three permanent tiers costing 250, 500 and 750 credits. On older tracks pods rise above the original scenery, so follow the directional display.

## Worlds and saves

The towns generate in new chunks on `swplanets:tatooine` from Ad Astra and Star Wars Planets. Elevations vary with terrain. If you already explored these coordinates, existing chunks keep their previous terrain and builds. A fresh test world will show both towns in full.

Star Wars Expansion supplies optional materials for the settlements, desert rock bands, Hoth snow, Endor logs and Theed's waterfront. Without it, the generators use Minecraft blocks. Existing dimensions and save folders stay separate, including the expansion's own Tatooine.
