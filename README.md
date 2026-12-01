# Create: Mint & Machine - Magic Balance

A NeoForge 1.21.1 mod, made for the Create: Mint & Machine modpack. Mod ID: `mintmachine_magic`.

The pack's own magic choices: Hephaestus Forge values and tooltips for other schools' items, the recipes linking Forbidden & Arcanus and Thaumaturge to Botania, Create and Ars Nouveau, and (1.2.0) a harder Twilight Forest portal: besides Twilight Forest's own rules (the pack's tag files make the key a Twilight Key and the rim plants late Botania flowers), at least 4 different flowers on the rim and 1,000,000 mana from Mana Pools within 8 blocks, taken when it lights. Short of either, the key stays in the water and the thrower is told what's missing.

**Settings:** `config/mintmachine_magic/forge_essences.json`, `config/mintmachine_magic/twilight_portal.json`

## Reporting a problem

Open an issue at [TheSkyFell/mintmachine-magic/issues](https://github.com/TheSkyFell/mintmachine-magic/issues/new/choose). The form asks for the mod and NeoForge versions and a link to the game log (`logs/latest.log`) or crash report.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the latest jar and build log are pushed to the `ci-output` branch and attached to each run as an artifact.

The plain-Java rules have unit tests (`./gradlew test`, also run by `build`).

Other mods' classes come from `stubs/`: compile-only stand-ins whose signatures are copied from the exact versions in the modpack. They are never packaged, and CI fails if a stub class ends up in the jar. If a mod this depends on changes its API, update the matching stub.

MIT-licensed (`LICENSE`). Moved here from [TheSkyFell/mint-machine-mods](https://github.com/TheSkyFell/mint-machine-mods), with its history.
