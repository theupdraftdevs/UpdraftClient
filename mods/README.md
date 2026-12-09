# Mod audit catalog

This directory is **not a Fabric mods folder**. It used to hold hand-written Updraft feature modules that were compiled into the client. Those modules have been removed, so the browser Fabric loader is now driven by real installed JARs instead of local stand-ins.

The only file here is [catalog.json](catalog.json), an audit list of upstream projects and how the client currently relates to them. The browser loader does **not** read this catalog; it is build-time documentation only.

## Installing mods

Use the in-game mod screen (Right Shift) or the main-menu Mods button to install a Fabric JAR. JARs stay in this browser's storage and are loaded by the sandbox runtime under `src/teavm/javascript/runtime/`. Nothing is uploaded.

## Important compatibility distinction

The browser runtime can install Fabric JARs, validate their metadata and dependencies, run `main`/`client` entrypoints, and isolate crashes between mods. It provides a Fabric compatibility surface for `FabricLoader`/`ModContainer` metadata, `Identifier`, the generic `Registry`, `Item`/`ItemGroup`/`Block` registration, a sandboxed in-memory config filesystem, client tick events, the HUD render event and the Updraft jump event. Basic Mixin `@Inject` points at `HEAD`, `RETURN` and `TAIL` are supported.

This is not full Fabric compatibility yet. Minecraft objects are read-only snapshots, most Fabric API modules are absent, and unsupported Mixin transformations are rejected instead of being silently ignored. Reflection, threads, network access, real file I/O and arbitrary rendering are intentionally outside the sandbox. A third-party mod still needs to stay within this supported surface.

## Catalog classifications

| Classification | Count | Meaning |
| --- | ---: | --- |
| Built-in equivalent | 19 | Already provided by the client or launcher; no separate mod is compiled |
| Dependency | 7 | Library placeholders only; no library implementation is shipped |
| Unsupported | 16 | Not implemented or not applicable to this browser client |

### Built-in equivalents

`3d-skin-layers`, `betterf3`, `chat-heads`, `iris`, `morechathistory`, `notenoughanimations`, `simple-voice-chat`, `totemcounter`, `ukus-armor-hud`, `bettershields`, `gamma-utils`, `in-game-account-switcher`, `modmenu`, `no-chat-reports`, `particle-core`, `resource-pack-overrides`, `xaeros-minimap`, `zoomify`, and `yosbr`.

These map to existing client or launcher behavior such as the thick outer skin layer, the trimmed debug overlay, chat heads, shader controls, the larger chat history, the eating/drinking arm pose, the WebRTC voice overlay, the classic armor and totem readouts, low-shield rendering, fullbright, profile switching, the Updraft mod screen, the absence of chat-report support, particle culling, resource-pack selection, waypoints, zoom and launcher-managed defaults. They are not independent upstream mod implementations and are not registered as installable mods.

### Library placeholders

`cloth-config`, `fabric-language-kotlin`, `fzzy-config`, `konkrete`, `ukulib`, `unilib`, and `yacl`.

These are dependencies used by other mods, not end-user features. Their placeholder entrypoints have been removed.

### Unsupported

`craftpresence`, `cull-fewer-leaves`, `entityculling`, `fabric-api`, `fancymenu`, `ferrite-core`, `immediatelyfast`, `ixeris`, `lithium`, `melody`, `modernfix-mvus`, `obe`, `sodium-extra`, `sodium`, `tiertagger`, and `viafabricplus`.

These entries are retained in the audit catalog only. No functionality is claimed for them.

## Removed hand-written modules

The 25 Updraft-native modules that previously lived in this directory have been deleted.

- Nine of them mapped to behavior that still exists directly in the client: `3d-skin-layers`, `betterf3`, `chat-heads`, `iris`, `morechathistory`, `notenoughanimations`, `simple-voice-chat`, `totemcounter` and `ukus-armor-hud`. They remain in the catalog as `builtin` for audit purposes.
- The other sixteen — `ambientsounds`, `appleskin`, `betterhurtcam`, `combat-hud`, `dynamic-fps`, `enchantment-descriptions`, `inventory-hud-forge`, `keystrokes`, `nowheel`, `numeral-ping`, `potion-hud`, `potioncounter`, `server-hud`, `shulkerboxtooltip`, `whoami` and `why-am-i-on-fire` — are gone, and their catalog entries have been removed.

The Gradle integration still supports an `updraft-feature` descriptor if one is ever added again. With no such descriptors present, it generates an empty bootstrap and compiles no feature modules.

## Next loader milestone

The loader now handles JAR installation, dependency ordering, lifecycle isolation and a Fabric API surface, but arbitrary JARs still need more coverage. The next steps are broader Minecraft event dispatch and object access, more Fabric API events, additional Mixin injection points, and persistent per-mod configuration. Until those exist, a JAR being loadable is not the same as being fully Fabric-compatible.
