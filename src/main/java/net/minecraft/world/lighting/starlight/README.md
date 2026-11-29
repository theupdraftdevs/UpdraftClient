# Starlight-inspired lighting rewrite

This package is the isolated implementation area for the Minecraft 1.14
lighting rewrite. It is intentionally not wired into `WorldLightManager`
yet. Vanilla remains active until the replacement passes light-output parity
checks.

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

## First milestone: block light

1. Build a deterministic, allocation-conscious work scheduler.
2. Implement block-light increase and decrease propagation while preserving
   opacity and adjacent voxel-shape occlusion rules.
3. Keep the existing section and packet storage contracts at the integration
   boundary.
4. Compare generated light values against the current vanilla engine across
   emitters, opaque blocks, partial shapes, section edges, and chunk edges.
5. Only switch the block-light engine after parity is demonstrated.

Skylight is a separate milestone. Its direct-sky and vertical-column rules
must not be replaced with the generic block-light algorithm.

## Current foundation

- `StarlightLightQueue`: primitive packed-position buckets for sixteen light
  levels. Duplicate work entries are allowed; consumers validate current
  state when processing them.
- `StarlightSection`: a dirty-tracked wrapper around the existing
  `NibbleArray`.
- `StarlightLightStorage`: a primitive-keyed working set for section data.
  It does not replace the published `LightDataMap` or packet data.

These classes are groundwork only. They are not currently used by the
runtime lighting path.
