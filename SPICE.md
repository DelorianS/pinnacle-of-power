# Spice runs between Theed and Coruscant

Press **K** or enter `/spice` to open the Spice Exchange. You can check a shipment from anywhere.
To take a contract, visit a Freight Fixer. Right-click the attendant or the console, or open the exchange within six blocks.

| Port | Freight Fixer | Customs station |
| --- | --- | --- |
| Theed, Naboo | -6, 124, 44 | 6, 124, 61 |
| Coruscant | 86, 85, 30 | 106, 85, -30 |

## First flight

1. Pick a contract. Each port offers three jobs with 15, 10 or 5 minutes to deliver. Larger loads pay more and carry more risk. The server records the shipment against your character. It takes no inventory space and cannot be transferred.
2. Choose how to pack the cargo under **Contracts**. The percentage beside each option is the chance of seizure. Loose cargo costs nothing. A plant crate consumes one flowering azalea. Droid parts consume one redstone dust. Judicial Customs on Coruscant scrutinizes droid parts, while Royal Customs on Naboo scrutinizes plants.
3. For the lowest risk, sneak and right-click a **Fillennium Falcon** to walk its deck. Lift an iron floor hatch near the lounge, freight stacks or reactor, then right-click the dark recess. The sealed spice case appears under the floor. Close the hatch and arrive aboard the same ship. Use that recess again before arrival to retrieve the spice. Switching ships after packing leaves the cargo exposed. A fixer sells the Falcon for 3,200 credits under **Hangar**. You can also craft it from a Wayfarer. Deploy it on open ground and use **M** from the pilot seat to plot the jump.
4. On arrival, watch the five-second scan. Press the freight key (default **K**) once when the white cursor enters the gold band. A bell and a **Transmit now** cue mark the opening. A match halves the risk of seizure, rounding up. Missing or ignoring the cue keeps the original odds. The cargo is sealed and reconnecting keeps the same inspection roll.
5. Once cleared, hand over the shipment to the destination fixer before the deadline. A matched shipment pays **50% extra Galactic XP** at delivery. Smugglers can then open [Field training](CHRONICLE.md#field-training) to improve signal masking.

## Walking the Falcon

Right-click the hull normally to ride, or sneak and right-click to enter the shared interior. Follow the forward passage around to the starboard cockpit and use the central cyan light to take the pilot seat. Crew on deck travel with the pilot. Use the orange airlock or `/falconexit` to disembark. Land first for a safe exit.

Each ship has its own deck instance. Each hatch can hold one runner’s sealed consignment. Only that runner can retrieve it. Delivery, expiry, seizure or abandonment releases the compartment. Switching ships forfeits its protection at customs.

## Shared contracts and charges

Jobs rotate every ten minutes of server time. All players share the available slots. Each runner can claim a listing once per rotation, even if they later abandon it. A seizure alerts nearby players and raises the pay and risk of new contracts bound for that port until rotation. Existing bookings keep their original terms.

A seizure forfeits the cargo and puts a spice charge on your chain code. This blocks Exchange purchases, chip withdrawals and new contracts. You can still travel, sell goods and deposit chips.

- At a fixer, open **Chain code** to buy a five-minute spoof for 100 credits. Other players scanning your ID see a temporary chain code with the spice charges hidden. Your own record remains visible. A new seizure ends the spoof early.
- At either customs station, open **Chain code** to pay 200 credits plus 150 per spice charge. This clears all spice charges and preserves unrelated offenses.

## Existing worlds

Use the same mod build on the server and clients (network protocol 51). New port chunks generate staffed counters. Previously explored ports get a console only where the original floor and clear space remain intact. Existing structures stay in place.
