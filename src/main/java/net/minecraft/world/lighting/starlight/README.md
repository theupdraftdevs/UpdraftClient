# Starlight-inspired lighting rewrite

This package contains the first executable block-light implementation for the
Minecraft 1.14 client. The Starlight engines are now selected by
WorldLightManager; the original vanilla engines remain in the codebase as
reference implementations for parity checks.

## Compatibility boundaries

- Keep `WorldLightManager`, `IWorldLightListener`, and
  `IChunkLightProvider` public contracts unchanged.
- Keep `NibbleArray` as the 4096-nibble / 2048-byte section representation.
- Keep `LightDataMap` copy-on-write behavior for published render data.
- Keep `SUpdateLightPacket` masks and payload format unchanged.
- In multiplayer, server-supplied light data remains authoritative. The
  client must not run local propagation over received server light.
- Keep source Java compatible with the project's Java 11 target and avoid
  desktop-only APIs so both TeaVM targets can compile it.

## Implemented in this milestone

- `StarlightLightQueue` is now the work queue used by `LevelBasedGraph`.
  It stores packed block positions in level buckets and supports a configurable
  bucket count: light engines use sixteen, while chunk-distance graphs use
  their larger ticket-level range.
- The graph's primitive position map is authoritative. It records both the
  pending target level and queue bucket, allowing stale duplicate entries to
  be discarded safely after reschedules and cancellations.
- `StarlightBlockLightEngine` is the block-light engine selected by
  `WorldLightManager`. It uses `StarlightBlockLightPropagator` for light
  changes while keeping the existing block-light storage, section lifecycle,
  and packet-facing data.
- `StarlightSkyLightEngine` is the skylight engine selected by
  `WorldLightManager`. Direct-sky and vertical-column rules are inherited from
  `SkyLightEngine`; only the shared scheduler is Starlight-backed.
- `StarlightBlockLightPropagator` implements the increase and decrease
  kernels. Increases use the level-bucket queue. Decreases rebuild the
  previously lit connected component, preserve its emitters, and reseed
  unaffected boundary light before propagating again. This is deliberately
  conservative: it uses temporary boxed collections for the cleared component
  and is not yet the final optimized Starlight decrease algorithm.
  The kernel uses caller-supplied opacity, neighbour, emission, and
  face-occlusion access, so it does not depend on Minecraft storage directly.
- The engines use the existing `BlockLightStorage`, `SkyLightStorage`,
  `LightDataMap`, and `NibbleArray` path, preserving copy-on-write snapshots
  and packet layout.
- The original `BlockLightEngine` and `SkyLightEngine` remain available as
  vanilla references.

## Validation status

The isolated kernels have dependency-free tests. Block light covers open-air
falloff, opaque obstacles, attenuating blocks, preserving brighter existing
light, invalid source levels, complete source removal, restoration from a
second emitter, and 200 deterministic randomized one-dimensional decrease
cases compared with an independent fixed-point reference solver. Sky light
covers open columns, full-strength downward transfer, roofs, reopening a
covered column, partial opacity, and 200 deterministic randomized
one-dimensional decrease cases against a reference with an implicit level-15
sky layer.

`StarlightBlockLightParityTest` and `StarlightSkyLightParityTest` add
Minecraft-backed harnesses on the desktop target, run together by
`StarlightLightingParitySuite`. They compare the live engines with independent
three-dimensional fixed-point solvers across emitter/roof placement and
removal, opaque, transparent, and partially attenuating blocks, all six
directions, section boundaries, and 80 deterministic randomized edits each.
The block harness found and validated the boundary-reseed fix in the decrease
kernel. `ChunkDistanceGraphLevelCountTest` guards graphs that use more than
sixteen levels, such as the chunk-ticket tracker.

Remaining parity work: partial voxel shapes (slabs, stairs, fences) and
unloaded-neighbour behavior against the vanilla reference. Run all three
platform builds after changes and keep the dependency-free suite and both
parity harnesses green.
