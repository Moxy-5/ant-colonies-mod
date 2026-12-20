---
name: spectator-no-spawns
description: "The user often explores in spectator mode; Minecraft spawns no animals near a spectator, so check the log for that first on \"nothing spawns\" reports"
metadata:
  node_type: memory
  type: project
  originSessionId: 0b9e198a-051a-457a-ad07-22687e9a1715
  modified: 2026-11-18T13:08:44.425Z
---

The user often switches to spectator to explore new land (log line "Set own game mode to Spectator Mode"). Minecraft never spawns mobs round a spectator (`ChunkMap.playerIsCloseEnoughForSpawning`) and nothing despawns with only a spectator near, and our river animals come only from the ongoing spawner (no worldgen placement). So rivers explored in spectator are empty.

**Why:** 2026-11-18 report "big sections of the river away from spawn have zero wildlife": the save showed every river group exactly at its cap in one patch where the user stood before going spectator, none in the spawn chunks.

**How to apply:** on any "animals don't spawn" report, grep `run/logs/latest.log` for the game mode before digging into code; tell the user to test spawning in creative or survival. Related: [[judge-the-code]].
