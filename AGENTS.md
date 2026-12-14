# Working on Pinnacle of Power

This is a Minecraft Forge 1.20.1 mod. Use Java 17 and the Windows Gradle wrapper.

## Parallel work

- Work in the folder and on the branch assigned to your task. Commit there and report the commit SHA for review. Integrate changes from the main checkout after review.
- Run builds and Minecraft from your own worktree. Each checkout has its own ignored build and run directories. Use a test world in that checkout when testing gameplay.
- Call out changes to shared files such as `Powers.java`, `PowerManager.java`, `FxKind.java`, `PowerFx.java` and `en_us.json` in your handoff. Append new powers in `Powers.java` because saved selections use their list indices.

## Verification

- Run `.\gradlew.bat build` to compile and package. The JAR is under `build/libs`.
- For changes to Silver Instinct combat, run `.\gradlew.bat -PinstinctTests runGameTestServer`.
