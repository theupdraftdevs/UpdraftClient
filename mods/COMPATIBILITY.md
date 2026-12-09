# Requested mod compatibility matrix

Status values:

- **builtin** — the client provides an equivalent behavior directly; no JAR is compiled.
- **planned** — a browser-side implementation is technically possible and needs a Fabric API surface that is not written yet.
- **dependency** — a library another mod needs; the loader must satisfy it before that mod can start.
- **unsupported** — the mod needs runtime class loading, native code, threads, or renderer access this sandbox does not provide.

The loader does not read this file. It is build-time documentation for the next API work.

## Performance

| Mod | Status | What is missing |
| --- | --- | --- |
| Sodium | unsupported | Full renderer rewrite; replaces chunk rendering and the GL pipeline. |
| Lithium | unsupported | Rewrites server and client tick logic through many Mixins; no JVM class loading. |
| Entity Culling | unsupported | Needs live entity list and per-frame render hooks. |
| ImmediatelyFast | unsupported | Replaces immediate-mode buffer submission. |
| Ferrite Core | unsupported | JVM heap and object layout changes; not applicable to WASM. |
| ThreadTweak | unsupported | No threads in the sandbox. |
| Dynamic FPS | planned | Needs window focus events; can run as a client loop hook. |
| Cull Fewer Leaves | unsupported | Chunk render-layer hooks. |
| More Culling | unsupported | Renderer hooks for item frames, beacons and spawners. |
| Better Block Entities | unsupported | Block-entity renderer replacement. |

## PvP and combat

| Mod | Status | What is missing |
| --- | --- | --- |
| uku's Armor HUD | builtin | Classic armor readout. |
| BetterHurtCam | planned | Hurt-camera hook; needs a camera event. |
| BetterShields | builtin | Low-shield rendering. |
| TotemCounter | builtin | Totem readout. |
| PotionCounter | planned | Status-effect list access and a HUD event. |
| Tier Tagger | planned | Item registry plus tooltip hook. |
| NoWheel | planned | Mouse-wheel input hook. |
| Zoomify | builtin | Smooth zoom. |
| Why Am I on Fire | planned | Damage-source and fire-tick state. |

## HUD and info

| Mod | Status | What is missing |
| --- | --- | --- |
| AppleSkin | planned | Hunger, saturation and exhaustion values; HUD event. |
| Xaero's Minimap | builtin | Waypoint HUD. |
| Who am I? | planned | UUID and client address access. |
| Numeral Ping | planned | Ping value and player-list hook. |
| CustomHUD | planned | Configurable HUD element API. |
| Inventory HUD | planned | Inventory snapshot and HUD event. |
| Shulker Box Tooltip | planned | Item NBT access and tooltip event. |
| Gamma Utils | builtin | Fullbright. |

## QoL and utility

| Mod | Status | What is missing |
| --- | --- | --- |
| ViaFabricPlus | unsupported | Full protocol translation and a second game version. |
| CraftPresence | unsupported | Discord IPC and native sockets. |
| FancyMenu | unsupported | Screen replacement plus asset loading. |
| In-Game Account Switcher | builtin | Profile switching. |
| No Chat Reports | builtin | No report button. |
| Model Gap Fix | planned | Model part transform hook. |
| Cubes Without Borders | planned | Window and viewport control. |
| Melody | planned | Music manager and audio events. |
| Sodium Extra | unsupported | Depends on Sodium. |
| Reese's Sodium Options | unsupported | Depends on Sodium. |
| YOSBR | builtin | Launcher-managed defaults. |
| Resource Pack Overrides | builtin | Resource-pack selection. |

## Libraries

| Library | Status | Notes |
| --- | --- | --- |
| Fabric API | dependency | Partial surface in `68-fabric.js`; see `libs.json`. |
| Fabric Language Kotlin | dependency | Absent; Kotlin adapter and stdlib are not shipped. |
| Architectury API | dependency | Absent. |
| Cloth Config API | dependency | Config file access only; no config screens. |
| YACL | dependency | Absent. |
| ukulib | dependency | Absent. |
| UniLib | dependency | Absent. |
| Konkrete | dependency | Absent. |
| Iris | builtin | Built-in deferred shader controls, not the Iris pipeline. |
| Mod Menu | builtin | Updraft mod screen. |
