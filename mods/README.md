# Mod catalog and Updraft features

This directory is **not a Fabric mods folder**. It contains a small set of Updraft-native features that are compiled into the client, plus an audit catalog of upstream mod ideas that were previously represented by placeholder classes.

The source of truth is [catalog.json](catalog.json). The Gradle integration compiles only entries marked \`updraft-feature\`. Every active descriptor must explicitly declare the same status, and its entrypoint source must exist. Built-in equivalents, libraries and unsupported mods are not compiled or shown as installed mods.

## Important compatibility distinction

The 25 active entries below are **Updraft implementations inspired by features from other projects**. They are not the original projects, are not drop-in replacements, and do not mean that their Fabric JARs can run here. Some are intentionally small recreations rather than feature-complete ports.

The browser runtime under \`src/teavm/javascript/runtime/\` can install Fabric JARs, validate their metadata and dependencies, run \`main\`/\`client\` entrypoints, and isolate crashes between mods. It provides a Fabric compatibility surface for \`FabricLoader\`/\`ModContainer\` metadata, \`Identifier\`, the generic \`Registry\`, \`Item\`/\`ItemGroup\`/\`Block\` registration, a sandboxed in-memory config filesystem, client tick events, the HUD render event and the Updraft jump event. Basic Mixin \`@Inject\` points at \`HEAD\`, \`RETURN\` and \`TAIL\` are supported.

This is not full Fabric compatibility yet. Minecraft objects are read-only snapshots, most Fabric API modules are absent, and unsupported Mixin transformations are rejected instead of being silently ignored. Reflection, threads, network access, real file I/O and arbitrary rendering are intentionally outside the sandbox. A third-party mod still needs to stay within this supported surface.

## Active Updraft features

| Updraft feature | Current scope |
| --- | --- |
| 3D Skin Layers | Toggleable thick outer player-skin parts |
| Ambient Audio | Randomized cave and underwater ambience using existing sounds |
| Saturation HUD | Food and saturation values; not the full AppleSkin prediction overlay |
| Compact Debug | Removes blank spacing and help footer from the debug overlay |
| Reduced Hurt Camera | Scales down vanilla damage camera tilt |
| Chat Heads | Draws player skins beside supported player chat lines |
| Combat HUD | Combo count, last-hit reach and target |
| Background FPS Limit | Caps FPS while the window is unfocused |
| Enchantment Notes | Descriptions for a curated set of vanilla enchantments |
| Inventory HUD | Selected item counts and held-item readout |
| Shader Controls | Exposes the client's existing Eaglercraft shader pipeline |
| Keystrokes | WASD, mouse buttons and clicks-per-second |
| Chat Archive | Keeps up to 10,000 chat lines |
| Eating Animations | Adjusts the third-person arm pose while eating or drinking |
| Scroll Lock | Prevents mouse-wheel hotbar changes |
| Numeric Ping | Numeric server latency |
| Potion HUD | Active effects, amplifier and remaining time |
| Potion Counter | Counts carried potions |
| Server HUD | Server name, latency and player count |
| Shulker Contents | Summarizes stored items in shulker tooltips |
| Voice Overlay | Controls the existing Eaglercraft WebRTC voice overlay; not Simple Voice Chat protocol support |
| Totem Counter | Counts carried Totems of Undying |
| Armor HUD | Equipped armor durability |
| Player Identity | Displays the local username |
| Fire Cause | Displays a likely fire cause while burning |

## Audited legacy entries

| Classification | Count | Meaning |
| --- | ---: | --- |
| Updraft feature | 25 | Compiled Updraft-native feature implementations listed above |
| Built-in equivalent | 10 | Already handled by the client or launcher; no separate mod entry is compiled |
| Dependency | 7 | Library placeholders only; no library implementation is shipped |
| Unsupported | 16 | Not implemented or not applicable to this browser client |

### Built-in equivalents

\`bettershields\`, \`gamma-utils\`, \`in-game-account-switcher\`, \`modmenu\`, \`no-chat-reports\`, \`particle-core\`, \`resource-pack-overrides\`, \`xaeros-minimap\`, \`zoomify\`, and \`yosbr\`.

These map to existing client or launcher behavior such as low-shield rendering, fullbright, profile switching, the Updraft mod screen, the absence of chat-report support, particle culling, resource-pack selection, waypoints, zoom and launcher-managed defaults. They are not independent upstream mod implementations.

### Library placeholders

\`cloth-config\`, \`fabric-language-kotlin\`, \`fzzy-config\`, \`konkrete\`, \`ukulib\`, \`unilib\`, and \`yacl\`.

These are dependencies used by other mods, not end-user features. Their placeholder entrypoints have been removed.

### Unsupported

\`craftpresence\`, \`cull-fewer-leaves\`, \`entityculling\`, \`fabric-api\`, \`fancymenu\`, \`ferrite-core\`, \`immediatelyfast\`, \`ixeris\`, \`lithium\`, \`melody\`, \`modernfix-mvus\`, \`obe\`, \`sodium-extra\`, \`sodium\`, \`tiertagger\`, and \`viafabricplus\`.

These entries are retained in the audit catalog only. Their placeholder source files and active descriptors have been removed. No functionality is claimed for them.

## Adding an Updraft feature

1. Add a folder under \`mods/<id>/\`.
2. Add \`mod.json\` with \`"status": "updraft-feature"\` and a real entrypoint.
3. Implement the feature against the Updraft client APIs.
4. Add the ID to \`catalog.json\` with the same status.
5. Add a test or a clear manual verification step.

The Gradle build fails if the catalog and active descriptors disagree, or if an entrypoint source is missing.

## Next loader milestone

The loader now handles JAR installation, dependency ordering, lifecycle isolation and a first Fabric API surface, but arbitrary JARs still need more coverage. The next steps are broader Minecraft event dispatch and object access, more Fabric API events, additional Mixin injection points, and persistent per-mod configuration. Until those exist, a JAR being loadable is not the same as being fully Fabric-compatible.
