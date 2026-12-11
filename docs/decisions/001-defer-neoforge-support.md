# ADR 001: Defer NeoForge Support for v2 Upgrade

**Status**: Deferred - Future Improvement

**Date**: 2026-12-10

**Context**: The BlueMap v2 upgrade introduces EphemeralChunkProvider, web worker integration, three-tier LOD system, and admin authentication. These changes require deep API integration with the server platform's world generation systems.

NeoForge (a fork of Forge that diverges after 1.19) has not been added to the current codebase despite v2-upgrade.md mentioning it as a target platform. The existing `implementations/neoforge/` directory is empty, while Forge and Fabric have mature implementations in `implementations/forge/` and `implementations/fabric/`.

**Decision**: Defer NeoForge implementation until after the core v2 upgrade (Fabric + Forge) is complete. Document this as a future improvement with clear acceptance criteria.

**Consequences**: 
- **Positive**: Reduces initial scope, allows focused testing on mainline mod loaders
- **Negative**: NeoForge users cannot benefit from v2 features immediately after launch
- **Mitigation**: Clear documentation of what's needed for NeoForge support (similar Forge API surface)
