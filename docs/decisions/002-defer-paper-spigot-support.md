# ADR 002: Defer Paper and Spigot Support for v2 Upgrade

**Status**: Deferred - Future Improvement

**Date**: 2026-12-10

**Context**: The BlueMap v2 upgrade requires deep integration with server platforms to implement EphemeralChunkProvider, web worker integration, three-tier LOD system, and admin authentication. These features depend on understanding each platform's world generation API surface.

Paper and Spigot are separate server implementations from the main Minecraft codebase (a fork of vanilla). While they exist in `implementations/paper/` and `implementations/spigot/`, their world generation APIs differ significantly from Forge and Fabric, particularly regarding modded registries and chunk generation hooks.

The team has limited direct experience with Paper/Spigot internals compared to Forge/Fabric implementations. There's uncertainty about whether Paper/Spigot require client-side fallback modes similar to modded platforms, or if they can use vanilla-compatible EphemeralChunkProvider implementations.

**Decision**: Defer Paper and Spigot implementation until after the core v2 upgrade (Fabric + Forge) is complete. Document this as a future improvement with clear acceptance criteria for discovery and implementation.

**Consequences**: 
- **Positive**: Reduces initial scope, allows focused testing on mainline mod loaders first
- **Negative**: Paper/Spigot users cannot benefit from v2 features immediately after launch
- **Mitigation**: Clear documentation of discovery work needed:
  - Map Paper/Spigot world generation APIs to Forge/Fabric equivalents
  - Determine if client-side fallback is needed for modded worlds on these servers
  - Identify any threading or API differences that affect EphemeralChunkProvider implementation
