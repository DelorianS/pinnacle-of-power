# Kessel and the Spice Mines

Choose **Kessel** in the Outer Rim on your ship’s galaxy map. A direct jump brings you in facing north over the landing pad at **0, 89, 79**. Descent from orbit keeps your horizontal coordinates. The air is breathable. The sun stays low, and dust can hide the far rim.

Look for the blue gate between the pad and the pit. Beyond it, a double row of amber lamps leads down seven benches to a tunnel. Cross the floor and follow the grates north until you hear picks on shale.

## Prison Break

Open **U → Quests → World → The Night Shift → Prison Break** to navigate. Any career can play.

1. Right-click Ruurra, Korruk or Haarlo at the working face **(0, 54, -49)**. The miners will tell you how to disable their collars.
2. Use the red padlock in the west booth **(-15, 55, -31)**. Cross to the east booth **(15, 55, -31)** and use the second lock.
3. Return to the seam and speak to a miner. Everyone within 12 blocks who has completed both overrides can join the escape. The crew drops their picks and the alarm sounds.
4. Lead all three south on foot. Listen for the wardens charging their blasters. Dodge, deflect or fight past them. They stay off duty on Peaceful and when a Creative player starts the escape.
5. Climb the south ramp and wait at the blue transfer gate **(0, 89, 56)** for all three. Open the journal and choose **Claim Rewards**.

You have three minutes. If you get more than 22 blocks ahead, the crew waits for you. Return within 15 seconds or regroup at the seam. The relay overrides survive a failed attempt, death and logout. The mine hosts one escape at a time. Each rescuer should be at the gate when the last miner arrives. After a successful escape the next shift starts in 30 seconds.

## Phrik plating

Your first rescue pays **four Phrik** alongside the journal’s holocrons. Put an armor piece in the left slot of an **anvil** and Phrik in the right. Taking the result costs one Phrik and one level. The armor keeps its name, wear, trim and enchantments. Look for the purple plating line in its tooltip.

Each equipped plated piece reduces damage from lit lightsabers, returning sabers and blaster bolts by **8%**, up to **32%** for a full set. Each piece can carry up to [three different plating types](ARMOR.md), including Phrik. Other plates reduce the damage remaining after each material takes effect.

## Raw spice

The miners chip samples from the amber veins. A pickaxe can also extract raw spice directly, including from deposits in the surrounding badlands. Silk Touch preserves the block. The Exchange’s default goods list pays six credits per sample. Existing custom goods lists can add `pinnacleofpower:raw_spice=6`. [Spice freight contracts](SPICE.md) still require a booked shipment.

## For server owners and builders

Use matching client and server builds with protocol 66. The surface and orbit are new dimensions. Normal terrain generation places the pit, relays and gate. Leave the three stair lanes clear for the miners.

- `python tools/gen_kessel.py preview` draws the pit, gate, booths and working face with BuildKit. `python tools/gen_kessel.py bake` writes the column plan. Rim height is 88 in the world and 0 in the plan.
- `tools/gen_kessel_crew.py`, `tools/gen_kessel_materials.py` and `tools/gen_kessel_audio.py` rebuild the rigs, textures and sounds. They use Python with NumPy, Pillow and SoundFile.
- `KesselTests` runs with `-PinstinctTests runGameTestServer`. It checks relay order, a failed attempt, a two-player escape under fire, one payout per rescuer, anvil costs and damage resistance.
