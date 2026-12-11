# Auto Hit Crystal

I help you D-Tap your enemies.

Created by **Cxebby**. [GitHub repository](https://github.com/cxebbxd-blip/Auto-crystal)

A client-side Fabric mod for Minecraft Java Edition 1.21.11 and 26.3. **Auto Hit Crystal** selects obsidian, places a base and switches to end crystals. **Auto Crystal** places and breaks crystals while you hold Use. You can enable either module on its own.

## Installation

Choose the JAR for your Minecraft instance from the [latest release](https://github.com/cxebbxd-blip/Auto-crystal/releases/latest).

| Minecraft | Java | Release JAR | Optional Mod Menu |
| --- | --- | --- | --- |
| 1.21.11 | 21 | `auto-hit-crystal-2.2.0+mc1.21.11.jar` | 17.0.1 |
| 26.3 | 25 | `auto-hit-crystal-2.2.0+mc26.3.jar` | 21.0.2 |

1. Install Fabric Loader 0.20.1 or later for your Minecraft version.
2. Close Minecraft. Replace any earlier copy of the mod in your instance’s `mods` folder with the single JAR for that instance.
3. For in-game settings, install the matching Mod Menu and its Fabric API dependencies. Open **Mods → Auto Hit Crystal → Configure**. Both gameplay modules work without Mod Menu.

## Using the modules

For **Auto Hit Crystal**, put obsidian and end crystals in your hotbar. With a sword or totem selected, hold Use while aiming at a reachable floor. The mod switches to obsidian, places it and selects crystals. Aiming at an existing obsidian or bedrock base skips the obsidian step. Keep aiming at the base or crystal to continue. Release Use to stop. If return to totem is enabled, the mod selects a hotbar totem when one is available.

For **Auto Crystal**, select end crystals and hold Use while aiming at a crystal or an obsidian or bedrock base. This also works with Auto Hit Crystal turned off. A manual hotbar change ends the current hold.

## Timing and settings

| Module | Delay | Default | Range |
| --- | --- | --- | --- |
| Auto Hit Crystal | Hotbar switch | 1 tick | 1–20 ticks |
| Auto Hit Crystal | Obsidian placement | 1 tick | 1–20 ticks |
| Auto Crystal | Crystal placement | 1 tick | 1–20 ticks |
| Auto Crystal | Crystal break | 1 tick | 1–20 ticks |

With a one-tick delay, a hotbar switch, crystal placement or attack can repeat on the next eligible tick. When you aim away from the current base to set up another, Auto Hit Crystal waits for two consecutive ticks over usable floor. While the first crystal on a newly placed base is still pending, hold your aim on the new cell for six ticks.

Each action also has a chance setting from 0% to 100%. All four default to 100%. Set an action’s chance to 0% to disable it. Item cooldowns, reach, collisions and server updates can add time between actions.

The Auto Hit Crystal tab controls starter items, base selection and totem return. The Auto Crystal tab includes options for attacking slimes, switching to a sword under Weakness, pausing near a dead player, and punching on a miss. **Done** saves your changes. **Cancel** or Escape discards them.

Each tab has its own **Click Simulation** switch, off by default. Enable it under **Auto Hit Crystal** to show right clicks for obsidian setup attempts. Enable it under **Auto Crystal** to show crystal placement and attack clicks, including optional punches on a miss. These are 35 ms mouse-button pulses inside Minecraft. A compatible click display can count an attempt even when placement fails.

Hotbar swaps now send the selected slot to the server as soon as it changes. With **Weakness swap** enabled, the earliest sword attack is the following tick, provided the target is still reachable and the sword can attack.

Settings are saved in `config/autohitcrystal.properties`. On upgrade, the mod reads your previous settings if the new file is absent. Saved delays below one tick load as one tick. Use **Done** to save the normalized values in the new file.

## Building from source

Install JDK 21 and JDK 25. Set `JAVA_HOME` to JDK 25 and run `./gradlew build` on Linux or macOS, or `.\gradlew.bat build` on Windows. Gradle compiles each target with its matching JDK and writes both installable JARs to `build/libs/`.

## Reuse and credit

You may use my code and fork this repository. Please credit me, Cxebby, as the original author. Do not claim my work as your own.
