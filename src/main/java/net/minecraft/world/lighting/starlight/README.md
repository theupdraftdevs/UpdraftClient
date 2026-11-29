# Starlight-inspired lighting rewrite

This package contains the first executable block-light implementation for the
Minecraft 1.14 client. The original vanilla block-light engine remains in the
codebase as a reference implementation; the new engine is kept separate until
output parity and both TeaVM builds have been verified.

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
  It stores packed block positions in sixteen level buckets.
- The graph's primitive position map is authoritative. It records both the
  pending target level and queue bucket, allowing stale duplicate entries to
  be discarded safely after reschedules and cancellations.
- `StarlightBlockLightEngine` is a separate block-light adapter that still
  follows the vanilla 1.14 propagation rules; it is not yet the optimized
  Starlight algorithm.
- `StarlightBlockLightPropagator` is an isolated increase/decrease prototype.
  Increases use the level-bucket queue. Decreases currently rebuild the
  previously lit connected component, preserve its emitters, and propagate
  again. This conservative approach is easier to validate but uses temporary
  boxed collections and is not the optimized Starlight decrease algorithm.
  The kernel uses caller-supplied opacity, neighbour, emission, and
  face-occlusion access. It is deliberately not wired into the Minecraft
  engine yet.
- The engine uses the existing `BlockLightStorage`, `LightDataMap`, and
  `NibbleArray` path, preserving copy-on-write snapshots and packet layout.
- The original `BlockLightEngine` remains available as a vanilla reference.
  `WorldLightManager` has not been switched yet.

## Validation still required before runtime replacement

The isolated increase kernel currently has dependency-free tests for open-air
falloff, opaque obstacles, attenuating blocks, preserving brighter existing
light, and invalid source levels. Its grid harness does not model Minecraft
voxel shapes, chunks, or section storage.

The isolated tests now also cover complete source removal, restoration from
a second emitter, and 200 deterministic randomized one-dimensional decrease
cases compared with an independent fixed-point reference solver. The grid
harness is still deliberately simplified; next build a Minecraft-backed parity
harness. Run the desktop, TeaVM
JavaScript, and TeaVM WASM-GC builds. Then compare the
new engine against the vanilla reference for emitter placement/removal,
opaque and attenuating blocks, partial voxel shapes, all six directions,
section boundaries, chunk boundaries, and unloaded-neighbor behavior.
Do not enable the new engine in `WorldLightManager` until these checks pass.

Skylight remains a separate milestone. Its direct-sky and vertical-column
rules must not be replaced with the generic block-light algorithm.
