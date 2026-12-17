# Monster Chest (Mimic Chest) — v1.1.0

A survival-ready Minecraft mod that disguises deadly **Mimic Chests** among dungeon and structure loot. Open the wrong chest and watch it snap awake with fangs, a purple grapple tongue, and relentless pursuit.

## Features

- **Natural Dungeon & Structure Ambush**: Structure loot chests have a configurable chance to be Mimics, and extra ambush Mimics can spawn near Spawners, Trial Spawners, and dungeon treasure rooms (tracked per chunk so they never duplicate).
- **Group Awakening**: Opening a Mimic Chest awakens all other Mimic Chests within a 10-block radius.
- **Upgraded Combat AI**:
  - **Tongue Grapple**: Pulls fleeing players back at mid-range (4–6.5 blocks) and applies Slowness.
  - **Lunge Dash**: Winds up and pounces rapidly across clear sightlines.
  - **Lethal Bite**: Deals 40% max-HP bite damage (configurable percent or flat) + Poison II.
  - **Ambush Repack**: Returns to its pedestal or repacks in-place into a closed chest after losing its target.
- **Rare Loot & New Items**:
  - Defeating a Mimic drops **Mimic Teeth**, wood/iron, XP, and configurable rare loot rolls (Diamonds, Emeralds, Golden Apples, Enchanted Books, Netherite Scrap, Echo Shards, Totem of Undying, Enchanted Golden Apples).
  - Craftable **Monster Chest** trap, **Mimic Fang** weapon, and **Mimic Spawn Egg**.
- **Runtime Configuration (`config/monster_chest.json`)**:
  - Auto-generated on launch; customize health, bite/tongue damage, poison duration, rare drop rates/rolls, dungeon spawn rates, and AI toggles.
  - Reload live in-game with `/monsterchest reload`.

## Installation

- **Minecraft**: `1.21.1` (Fabric Loader `>= 0.16.5`, Java `21`, Fabric API).
- Download the latest `.jar` from **GitHub Releases** (or CurseForge) and place it in your `mods/` folder.
- Required on both client and server for multiplayer.

## In-Game Commands

- `/give @p monster_chest:monster_chest` — Get a placeable Mimic Chest trap.
- `/summon monster_chest:mimic` — Summon a Mimic directly.
- `/monsterchest reload` — Reload `config/monster_chest.json` without restarting.

## Building & Testing

Requires **Java 21** and **Gradle 8.10.2**:

```bash
gradle build
gradle runGameTest
gradle runVisualTest
```

- `runGameTest`: Verifies chest awakening, group radius, tongue/lunge/bite combat, repacking, config overrides, rare loot, and dungeon worldgen.
- `runVisualTest`: Spins up an isolated flat test world to verify entity part models and animations.

## License

Licensed under the [MIT License](LICENSE).

## Supported Loaders

- Fabric, Forge, NeoForge (multiloader builds available in GitHub Releases).

## Supported Loaders

- Fabric, Forge, NeoForge (multiloader builds available in GitHub Releases).
