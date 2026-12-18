---
name: minecraft-building
description: Design Minecraft buildings, rooms, furniture, ruins, towns or any structure made of blocks, and judge or improve existing ones. Use whenever blocks are being chosen or placed, in structure files or in Java generators, or when a build looks flat, boxy, empty or badly coloured. Gives real-texture renders, colour gradients, a critic and an in-game check.
---

# Minecraft building

Builds fail when they are written blind. `tools/buildkit` closes the loop: describe the build in Python, look at it in seconds,
read the critic, fix, repeat. It reads the 1.20.1 textures, so colour decisions are made on what the player will see.

## Loop

1. **Set the idea.** One sentence for who lives there and the single feature people will remember (a grand stair, a crooked tower).
   If the user gave a picture, list its bays, depths, roof pitch, materials and where light comes from before writing code.
2. **Choose a palette and look at it**, from `tools/`:
   `python -m buildkit near stone_bricks`, `gradient 5 deepslate_tiles calcite`, `forms cherry_planks`, `find cherry`, `swatch out.png a b c`.
   Never guess that a stair or slab exists: `forms` knows. Calcite, terracotta and concrete have none.
3. **Write the build** as a script like `tools/buildkit/examples/cherry_house.py`, ending in `show(b)`. Start with massing and roof only, then look.
4. **Read `build/buildkit/<name>/sheet.png` with the Read tool**, then the single pictures. Say what is wrong before editing.
   Look in this order: silhouette, light against dark, depth, texture, interior. Add `extra={"hall": eye(x, y, z, at=(...))}` for each room.
5. **Fix and repeat, three rounds at least.** The first version is never the last one. The critic finds flat walls, speckle, empty
   rooms, dark floors, unreachable rooms and impossible blocks. A clean report means it is time to look harder, not that the build is good.
6. **`python -m buildkit verify`** lets the game place every design in `build/buildkit` and lists each block it changed. Aim for 0.
   `python -m buildkit install <file.nbt> <world folder>` puts it in a world for `/place template <name>`. Only write to a world the user names.

## What makes it look right

**The post-1.14 look.** These textures are calm with soft directional shading, so the pattern comes from *shape and grain direction*, not noise.
- Give each part its own material: base, frame, wall, roof, one accent. Wall and frame differ in hue, roof differs in lightness.
- Stripped logs are the best trim. Use them upright as posts and lying down (`axis=x`) as beams, so the grain turns at each joint.
- Mix blocks only with neighbours in colour (`near`, distance under about .06) and in patches: `Mix(..., scale=3)`. Single random blocks look like static.
- Use a gradient for a reason: damp and moss at the foot, soot near a chimney, bleaching at the top. `Fade([...], y0, y1)`. Keep it to one or two surfaces.
- Busy textures (cobblestone, mossy, gravel: grain .08 and up) belong in small areas or near the ground, with calm ones beside them.

**Depth, in layers.** Wall at 0, posts and beams at +1, roof overhang at +1 to +2, openings at -1. No flat stretch longer than about 4 blocks.
- Half blocks are the detail budget: upside-down stairs under sills, balconies and eaves as brackets; slabs as lintels, caps and thin roofs;
  trapdoors as shutters, planter sides, shelves and chair arms; walls and fences as slim posts; buttons and chains as small metalwork.
- A roof is the largest thing in view. Overhang it, line it one course lower in a darker block (`under=`), and break its edge with
  a chimney, a dormer or leaves. `pitch="slab"` is gentle, `"stairs"` steep, `"swoop"` both.
- Corners in the top of an opening (`arch`) turn a hole into a doorway.
- Break symmetry once: an off-centre door, a porch on one side, a chimney.

**Ground.** Cut the building into a slope or raise it, with worn paths, bushes hiding the hard line at the foot and petals or grass in drifts.

**Interiors.** Plan rooms before walls: at least 7 by 7 for furniture, ceiling 3 to 4 high, beams under anything higher.
- Give each zone a purpose and its things: cooking (smoker, cauldron, barrels, shelf), sitting (stairs round a hearth on a rug), sleeping, working, storing.
- Furnish the edges and the ceiling and leave a path two wide where it matters. About one fitting per floor cell.
- Vary heights: rug, seat, table, shelf, hanging lamp. Change floor material between zones. Give an interior wall a low band or shelves.
- Light from several small warm sources: lanterns on chains, candles on tables, a hearth. Not one block in the ceiling.
- Line the roof inside with a warm wood even when the outside lining is dark: `under` takes a function of x, y, z.

## Kit in one look

`Build(name)`: x east, y up, z south. Blocks are strings, `"cherry_stairs[facing=north,half=top]"`, or a `Mix`/`Fade`/function of x, y, z.
Fence, pane and wall links, stair corners, persistent leaves and grass under blocks are worked out when saving.

- Shape: `set fill ring air post beam roof stairway arch blob land meadow`
- Openings: `window planter door lamp`
- Furniture: `bed chair table counter shelf fireplace rug beams tall`
- `f = b.frame(x, y, z, "east")` gives local axes for a wall facing east: x right along it, y up, z out of it. Design a detail once facing south,
  then use it on any side. Facings and axes turn by themselves.
- `with b.scenery():` for trees and paths, so that they are drawn but not framed or judged. `b.ground` is the y people walk on top of.
- `show(b, quality="draft|good|final", sun=(yaw, height), biome="cherry", ground=y, extra={...})`. `light="vanilla"` shows the unshaded game look;
  check it too, because most players have no shader. A shot may carry `clip=[x0,y0,z0,x1,y1,z1]` to cut the build open.
- `Build.load(file)` reads any structure, including the game's. `python -m buildkit render file.nbt` draws and judges it.
- Facing: stairs face their tall side, so a chair that looks south is `facing=north`. Trapdoors and wall things face away from their wall.

Helpers are a start, not a style. Write shapes by hand where the build needs character, and add a helper when you use something three times.

**In this mod.** Blocks of this mod work by id, `pinnacleofpower:pale_panel`. For generators written in Java, design the room or facade here first,
then copy the result over or load the `.nbt` from `data/pinnacleofpower/structures`. Placing a template in terrain needs cleared ground around it.

**Limits.** The renderer approximates signs, banners, heads and pots, draws no paintings, item frames or mobs, and imitates a shader's light
instead of running one. The critic counts things. Only looking tells you if a build is beautiful.
