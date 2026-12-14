# Target HUD 1.5 (Fabric 1.21.11, client-side)

Target HUD 1.4 rebuilt from source, plus:

* **Reach circles** for you AND the enemy you are fighting
* **Hitbox** drawn only on that enemy, with a **glow** (layered, optional pulse / rainbow)
* **Colours change with reach**: hitbox + circles use one colour when the target is in reach, another when not
* Everything configurable in Mod Menu (tabs: HUD, Style, Info, Reach, Circles, Hitbox, Glow, Colors)
* Keys: **H** toggles the HUD panel, **J** toggles the reach circles / hitbox (rebindable)

"Enemy" = the last player you hit. The overlay stays on them for "Keep on target" seconds (default 8).

## Build the jar (no installs, via GitHub)

1. Create a free GitHub account and a new **empty repository**.
2. Upload everything in this folder (drag-and-drop in the web UI works; make sure the hidden `.github` folder is included).
3. Open the **Actions** tab -> the `build` workflow runs by itself.
4. When it finishes (green), open the run -> **Artifacts** -> download `targethud-jar`.
5. Put `targethud-1.5.jar` in `.minecraft/mods` with Fabric API (and Mod Menu to open the settings).

## Build locally instead

JDK 21 + Gradle 9.2 or newer, then in this folder: `gradle build` -> `build/libs/targethud-1.5.jar`.

## Notes

* Config file: `config/targethud.json` (old 1.4 files still load).
* If the build fails, send the error text. World-render code is isolated in `WorldOverlay.java`
  so any version-specific fix is confined to that one file.
