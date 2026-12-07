# Build-time client mods

This client's *game* code is compiled ahead of time to WebAssembly (or
JavaScript). Fabric `.jar` mods still cannot be woven into that compiled game,
so supported client mods live under `mods/` and are compiled into the build.

Separately, the JavaScript target now ships an experimental browser-side mod
runtime. It can validate a JAR (ZIP structure, sizes and CRC32), parse class
files and annotations, decode and validate bytecode, and execute a deliberately
constrained subset of it in a sandbox with plain-JavaScript host bindings. That
runtime is used by the mod manager for real bytecode inspection and is the
foundation for a future loader; it is not yet connected to Minecraft and is not
a full JVM or Mixin implementation. See
`src/teavm/javascript/runtime/` and `tests/mod-runtime/`.

## Layout

```
mods/
  my-mod/
    mod.json
    src/main/java/com/example/MyMod.java
```

`mod.json`:

```json
{
  "id": "my-mod",
  "name": "My Mod",
  "version": "1.0.0",
  "description": "What the mod does",
  "category": "Combat",
  "entrypoint": "com.example.MyMod"
}
```

`category` is optional (defaults to `Utility`). It selects the tab the module
appears under in the module browser. The available tabs are `HUD`, `Visual`,
`Combat`, `World`, `Performance` and `Utility`, plus the `All` overview.

`entrypoint` must be a class implementing
`net.minecraft.client.mod.ClientMod` with a public no-arg constructor:

```java
package com.example;

import net.minecraft.client.mod.ClientMod;

public final class MyMod implements ClientMod {
    @Override
    public void onInitializeClient() {
        // register listeners, tweak settings, etc.
    }
}
```

On startup the generated `ModBootstrap` registers every mod's metadata and calls
its entry point once. The mod screen (Right Shift, `Options > Mods`, or
`Client Modules` in the pause menu) opens the browser-backed Fabric manager,
alongside the HUD layout editor and theme selector. Built-in ports run whenever
their hook is active; the browser manager handles user-supplied JAR archives.

## Bundle: uku's PvP modpack

The `mods/` folder mirrors the mod list of the
[ukupvp](https://modrinth.com/modpack/ukupvp) modpack (57 entries). Each entry is
either ported to this client, mapped onto an existing built-in feature, or kept
only as metadata because the original depends on a JVM, a Fabric loader or a
native library. All mod names, ideas and assets belong to their original
authors.

Mods with a working port in this client (24):

| Mod | Behaviour |
| --- | --- |
| AppleSkin | saturation and food line |
| PotionCounter | potion count |
| TotemCounter | totem count |
| uku's Armor HUD | armor durability |
| Numeral Ping | latency number |
| Who am I? | your username |
| Why Am I on Fire? | fire cause line |
| Inventory HUD+ | arrows, pearls, XP bottles, held item |
| BetterHurtCam | halved damage camera tilt |
| Dynamic FPS | 30 fps cap while unfocused |
| NoWheel | blocks hotbar scrolling |
| Keystrokes | WASD, mouse buttons and CPS overlay |
| Combat HUD | combo, reach and last-hit target |
| Potion HUD | effect amplifier and remaining time |
| Server HUD | server name, ping and player count |
| ShulkerBoxTooltip | grouped shulker contents in the item tooltip |
| Enchantment Descriptions | enchantment explanation in item tooltips |
| More Chat History | 10,000-line chat backlog |
| Chat Heads | sender's skin next to each chat line |
| 3D Skin Layers | thick extruded outer skin layer |
| Not Enough Animations | eating/drinking arm pose |
| Simple Voice Chat | voice channel and speaking overlay |
| AmbientSounds | random cave and underwater ambience |
| BetterF3 | compact debug overlay |

The client also ships built-in modules (shown as `CLIENT` in the browser):
fullbright, no damage tint, no hurt cam, no view bobbing, no death animation,
custom crosshair, low fire, low shield, modern HUD, classic armor/totem/shield
readouts, waypoints, zoom, freelook, combat hitboxes, particle culling, no
entity glow, chat timestamps, toggle sprint, toggle sneak, JEI item browser,
world sharing, and the HUD layout editor.

Performance and platform mods such as Sodium, Lithium, FerriteCore,
EntityCulling, Iris, Clumps, Litematica or ModernFix replace JVM, renderer,
server or loader internals that do not exist in an ahead-of-time WebAssembly
build. They are registered but **hidden from the module browser** by
`ClientModEvents.isFunctional`, so only modules that actually run are shown.
Any stub that gains a listener or calls `ClientModEvents.markFunctional(...)`
appears automatically.

Adding or removing a mod requires a Gradle re-sync and a rebuild, because the
bootstrap and the source set are configured at build time.

## Porting a Fabric mod

Fabric mods are distributed as JVM bytecode with Mixins, and cannot be used as
is. Porting one means:

1. Copy its Java sources into `mods/<id>/src/main/java` (do not copy the JAR).
2. Rewrite names to this codebase's mappings. This is a decompiled 1.14 port with
   its own names, not Fabric's intermediary/Yarn names.
3. Replace Mixins with source changes or direct calls. Mixins weave bytecode
   while classes load; here classes are compiled once, so there is no weaving
   step. Call the mod's code where it needs to hook in, or expose a hook in the
   client.
4. Remove everything the browser runtime does not have: runtime reflection,
   `Class.forName`, native libraries, `java.desktop`, threads that block, and
   filesystem paths outside the virtual filesystem.
5. Keep the code TeaVM-compatible. Arbitrary JVM bytecode is not supported.

Only the parts of the Fabric API a mod actually uses need to be reproduced, and
they can be ported as small helper classes in the mod itself.

## Why not a full loader yet?

A full Fabric loader would need to run Mixin/ASM transforms against the game's
classes at load time, discover entry points through reflection, and support
arbitrary JVM bytecode plus the JDK and Fabric APIs a mod touches. The game
itself is still ahead-of-time compiled to WASM, so browser mod code cannot
replace or weave into its classes.

The browser runtime is being built in stages: parsers and validation, then a
constrained interpreter and host library, then mod loading and lifecycle, then
Minecraft dispatch/events, Mixin transformations, a Fabric compatibility layer
and the manager. Until those stages cover a mod's actual API usage, treat
browser JAR support as inspection plus sandboxed experiments, not as a
general-purpose Fabric loader.
