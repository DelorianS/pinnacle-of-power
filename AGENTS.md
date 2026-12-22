# Working on Pinnacle of Power

This is a Minecraft Forge 1.20.1 mod. Use Java 17 and the Windows Gradle wrapper.

## Parallel work

- Work in the folder and on the branch assigned to your task. Commit there and report the commit SHA for review. Integrate changes from the main checkout after review.
- Run builds and Minecraft from your own worktree. Each checkout has its own ignored build and run directories. Use a test world in that checkout when testing gameplay.
- Call out changes to shared files such as `Powers.java`, `PowerManager.java`, `FxKind.java`, `PowerFx.java` and `en_us.json` in your handoff. Append new powers in `Powers.java` because saved selections use their list indices.

## Verification

- Run `.\gradlew.bat build` to compile and package. The JAR is under `build/libs`.
- For changes to Silver Instinct combat, run `.\gradlew.bat -PinstinctTests runGameTestServer`.

## Models, textures and animation

- Read `.claude/skills/minecraft-models/SKILL.md` before designing or changing 3D item models, GeckoLib `.geo.json` rigs, or mob textures. Apply the same skill to player, weapon, creature, vehicle and procedural animation work, including Java pose changes. Run `python tools/modelkit/render_model.py <model> -o <preview.png>` and visually inspect the rendered 4-angle contact sheet (or animation strip) before shipping.

- For animation changes, follow the skill’s motion and review checklist. Inspect anticipation, contact, follow-through and recovery in motion. Check the relevant first-person and third-person views in a scratch world. Report the preview paths, what was exercised and any views or transitions you could not verify.
- Preserve server hit timing and movement unless gameplay changes are requested. Keep editable sources or generators in sync with shipped clips.

## Buildings and interiors

- Read `.claude/skills/minecraft-building/SKILL.md` before designing or changing anything made of blocks. `tools/buildkit` draws builds with the real textures, criticises them and has the game check them. Do not ship a build nobody has looked at.
