# Create: Mint & Machine - Magic Balance

A NeoForge 1.21.1 mod, made for the Create: Mint & Machine modpack. Mod ID: `mintmachine_magic`.

The pack's own magic choices: Hephaestus Forge values and tooltips for other schools' items, the recipes linking Forbidden & Arcanus and Thaumaturge to Botania, Create and Ars Nouveau, and (1.2.0) a harder Twilight Forest portal: besides Twilight Forest's own rules (the pack's tag files make the key a Twilight Key and the rim plants late Botania flowers), at least 4 different flowers on the rim and 1,000,000 mana from Mana Pools within 8 blocks, taken when it lights. Short of either, the key stays in the water and the thrower is told what's missing.

(1.3.0) The pack's ways into the Aether and the Undergarden:

- **Aether:** a frame of the blocks in `aether:aether_portal_blocks` (the pack sets it to its Starmetal Block), lit by right-clicking it with an item from `mintmachine_magic:aether_portal_lighters` (the Archmage Spell Book, not used up) by a player who has `astralsorcery:attune_player`, while Source Jars within 8 blocks hold 40,000 Source, which flows into the portal. The pack turns the Aether's water lighting off in its config.
- **Undergarden:** the Undergarden's own frame, lit by right-clicking it with an item from `mintmachine_magic:undergarden_portal_lighters` (the pack's Verdant Catalyst, kept unless `use_up_lighter` is on) by a player who has `undergarden:undergarden/catalyst` (the pack makes that "get a Verdant Catalyst", made by an Enchanted rite), while Mana Pools within 8 blocks hold 1,000,000 mana, which is taken. The Catalyst and Crumbling Catalyst no longer light it.
- Short of anything, nothing is used up and the player is told what's missing. Nobody (outside creative) goes into either dimension by any portal without that portal's advancement.

(1.3.1) The Undergarden portal is lit with the Verdant Catalyst, which is kept. Portal messages go to chat, where they wrap onto a few lines, instead of one long line across the action bar.

(1.4.0) **Hexed Soil** and **Charmed Soil**, spawning blocks modelled on Mob Grinding Utils' Dreadful and Delightful Dirt, named apart so nobody takes them for that mod. The pack makes 9 of each with a Witchery ritual (data files in the modpack, not in this jar).

- About twice a minute at the default tick speed (on each random tick, and since 1.6.1 as often again in between) the block tries to spawn one mob on top: Hexed Soil one of this biome's monsters, Charmed Soil one of its animals, picked by the biome's spawn weights.
- Only while a player is within 32 blocks, and while fewer than 8 mobs of that kind are within 8 blocks.
- Only mobs that walk on the ground and fit on the spot; never those in the entity tag `mintmachine_magic:spawning_soil_never` (this jar puts `#c:bosses` and the Warden in it). The mob's own light and ground rules are skipped.
- Hexed Soil stops at light 10 or brighter, does nothing on Peaceful, and turns back into plain dirt when a random tick finds it under the open sky by day. Charmed Soil works in any light.
- (1.6.1) Biomes list some peaceful mobs as monsters, such as Quark's Stonelings and Toretoises. Hexed Soil only spawns mobs that are monsters and enemies. The entity tags `mintmachine_magic:hexed_soil_never` and `hexed_soil_also` take out or let in others.
- Nothing spawns while the `doMobSpawning` game rule is off. Other mods can still refuse a spawn (NeoForge's spawn position and finalize events).
- (1.5.0) Mobs standing on either soil can't teleport: endermen and shulkers stay put, and so does a mob eating chorus fruit (NeoForge's teleport events; players aren't affected).
- Their tooltips state the default numbers. Thaumaturge aspects for both are in this jar's data.

(1.5.0) **Blackout Glass** and **Reinforced Blackout Glass**, to watch a soil farm without lighting it.

- Both have connected textures (Fusion's pieced layout): touching blocks of the same glass make one window with a single frame round it. They need Fusion on the client.
- Both are clear to see through but let no light past, block light or sky light (like vanilla Tinted Glass), so Hexed Soil under them stays dark and never sees the sky. They drop themselves.
- Blackout Glass: 8 Glass around a lead ingot (`#c:ingots/lead`) makes 8; the recipe only loads when that tag has an item.
- Reinforced Blackout Glass: 4 Blackout Glass around Create's Powdered Obsidian makes 4 (only with Create). Obsidian's blast resistance, in the `wither_immune` and `dragon_immune` tags, and NeoForge's `canEntityDestroy` refuses every entity but a player. Mined with a pickaxe.

(1.6.0) **Held items in Witchery's wolf and werewolf forms** (client side; only with Witchery, Just Another Witchery Remake). After ostoboru's 1.7.10 addon "Render Held Item While a Wolf"; written new for 1.21.1, none of its code used.

- Wolf form carries the main-hand item in its mouth. Items in `mintmachine_magic:held_by_grip` (vanilla's sword, axe, pickaxe, shovel and hoe tags, `#c:tools/melee_weapon`, `#c:tools/mining_tool`, `#c:rods`, bones and fishing rods) are bitten at the grip, facing forward, the rest out to the wolf's left. Anything else is carried flat under the jaw, as a fox carries things. The item follows the head, sitting included.
- Werewolf form holds the main-hand item in its main arm and the off-hand item in the other, at the end of the forearm, as a player holds them.
- Other players in those forms show their items too. If Witchery's transformation code ever changes so this can't find the player behind a form, it logs one error and draws nothing.

**Settings:** `config/mintmachine_magic/forge_essences.json`, `config/mintmachine_magic/twilight_portal.json`, `config/mintmachine_magic/aether_portal.json`, `config/mintmachine_magic/undergarden_portal.json`, `config/mintmachine_magic/spawning_soil.json`

## Reporting a problem

Open an issue at [TheSkyFell/mintmachine-magic/issues](https://github.com/TheSkyFell/mintmachine-magic/issues/new/choose). The form asks for the mod and NeoForge versions and a link to the game log (`logs/latest.log`) or crash report.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the latest jar and build log are pushed to the `ci-output` branch and attached to each run as an artifact.

The plain-Java rules have unit tests (`./gradlew test`, also run by `build`).

Hexed and Charmed Soil, and the pack's two rituals for them, have game tests in a real server with Witchery (not run by CI or `build`):

```
./gradlew runGameTestServer -PgameTestMods=<folder with Witchery, Kotlin for Forge, Curios, Modonomicon and Lithostitched> -PpackRituals=<the pack's kubejs/data/mintmachine/recipe/witchery folder>
```

Screenshots of the wolf and werewolf forms holding items, from a few angles, come from a client run (needs a display; `xvfb-run` works), into `run/formshots/screenshots`:

```
xvfb-run ./gradlew runFormShots -PgameTestMods=<the same folder> -PpackRituals=<the same folder>
```

The textures are drawn by `tools/soil_textures.py`; the test platform by `tools/platform_nbt.py`.

Other mods' classes come from `stubs/`: compile-only stand-ins whose signatures are copied from the exact versions in the modpack. They are never packaged, and CI fails if a stub class ends up in the jar. If a mod this depends on changes its API, update the matching stub.

MIT-licensed (`LICENSE`). Moved here from [TheSkyFell/mint-machine-mods](https://github.com/TheSkyFell/mint-machine-mods), with its history.
