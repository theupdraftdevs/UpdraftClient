# Mod audit catalog

This directory is **not a Fabric mods folder**. It holds build-time documentation for the browser Fabric loader. Real mods are installed as JARs through the in-game mod screen (Right Shift) and stay in this browser's storage. Nothing is uploaded.

## Files

- [catalog.json](catalog.json) — every upstream project the client tracks and its classification.
- [libs.json](libs.json) — library dependencies, target versions and the compatibility surface the sandbox provides.
- [configs/defaults.json](configs/defaults.json) — default values seeded into `/config` the first time a mod loads.
- [COMPATIBILITY.md](COMPATIBILITY.md) — per-mod status and the API each one still needs.

## Classifications

| Classification | Count | Meaning |
| --- | ---: | --- |
| Built-in equivalent | 19 | Already provided by the client or launcher; no separate mod is compiled |
| Dependency | 9 | Library the loader must satisfy before dependent mods start |
| Planned | 15 | Possible in the sandbox, blocked on a Fabric API surface that is not written yet |
| Unsupported | 17 | Not implementable in this browser client |

### Built-in equivalents

`3d-skin-layers`, `betterf3`, `bettershields`, `chat-heads`, `gamma-utils`, `in-game-account-switcher`, `iris`, `modmenu`, `morechathistory`, `no-chat-reports`, `notenoughanimations`, `particle-core`, `resource-pack-overrides`, `simple-voice-chat`, `totemcounter`, `ukus-armor-hud`, `xaeros-minimap`, `yosbr`, `zoomify`.

These map to existing client or launcher behavior. They are not independent upstream mod implementations and are not registered as installable mods.

### Planned

`appleskin`, `betterhurtcam`, `cubes-without-borders`, `customhud`, `dynamic-fps`, `inventory-hud`, `melody`, `model-gap-fix`, `nowheel`, `numeral-ping`, `potioncounter`, `shulkerboxtooltip`, `tiertagger`, `whoami`, `why-am-i-on-fire`.

Each one needs a small amount of new Fabric API surface (an input hook, a HUD event, a tooltip event, a status-effect list, or window focus). None needs a renderer rewrite.

### Dependencies

`architectury-api`, `cloth-config`, `fabric-api`, `fabric-language-kotlin`, `fzzy-config`, `konkrete`, `ukulib`, `unilib`, `yacl`.

`fabric-api` has a partial surface. The rest are absent; `libs.json` records the missing pieces.

### Unsupported

`better-block-entities`, `craftpresence`, `cull-fewer-leaves`, `entityculling`, `fancymenu`, `ferrite-core`, `immediatelyfast`, `ixeris`, `lithium`, `modernfix-mvus`, `more-culling`, `obe`, `reeses-sodium-options`, `sodium`, `sodium-extra`, `threadtweak`, `viafabricplus`.

These need a renderer rewrite, JVM heap control, native threads, native sockets, or a second game version. No functionality is claimed for them.

## Loader scope

The browser runtime can install Fabric JARs, validate metadata and dependencies, run `main`/`client` entrypoints, and isolate crashes between mods. It provides `FabricLoader`/`ModContainer` metadata, `Identifier`, the generic `Registry`, `Item`/`ItemGroup`/`Block` registration, a sandboxed `/config` filesystem, client tick events, the HUD render event and the Updraft jump event. Basic Mixin `@Inject` at `HEAD`, `RETURN` and `TAIL` is supported.

This is not full Fabric compatibility yet. Minecraft objects are read-only snapshots, most Fabric API modules are absent, and unsupported Mixin transformations are rejected instead of being silently ignored.

## Next loader milestone

Add the small API surfaces listed as **planned**: window focus, mouse wheel, tooltip, status effects, and a configurable HUD element list. Those unlock the largest group of requested mods without touching the renderer.
