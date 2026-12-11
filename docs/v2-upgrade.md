
AI Agent Specification: Hybrid BlueMap Fork (V2)


1. System Architecture Overview

Fork BlueMap (targeting Minecraft 1.18.2 through latest 1.21+, plus the standalone CLI/Docker implementation). The goal is to seamlessly blend real persisted chunks with ephemeral unexplored chunks across three progressive zoom tiers and selectable map layers, while adding authenticated chunk pruning and pre-generation tools.

Core Capabilities Required

1. Dual Procedural Generation Engine:
	• Client-Side (Default for Vanilla / Standalone Docker): Uses deepslate / cubiomes in Web Workers to generate unexplored terrain in-browser with a selectable target Minecraft version (1.18–1.21+).
	• Server-Side In-Memory (Default for Modded Worldgen / Optional Toggle for Vanilla): Uses the running Forge/Fabric server's native ChunkGenerator to synthesize chunks in RAM without writing .mca region files to disk, feeding BlueMap's native tile renderer on demand.
2. Progressive 3-Tier Zoom & Layer System (WKD-Style):
	• Tier 1 (Far Zoom): Flat 2D top-down biome/block map.
	• Tier 2 (Mid Zoom): 2.5D/3D surface heightmap mesh (no overhangs/caves, fast rendering).
	• Tier 3 (Close Zoom): Full 3D block-column mesh with overhangs, foliage, and free camera tilt/rotation.
	• Map Layers (Google Maps-style switcher): Standard Block View, Biome Color View, and Hybrid (explored chunks in true block colors; unexplored chunks dimmed/tinted or shown as biome map).
3. Authenticated Admin Web UI:
	• Login/session auth to unlock map overlays for Chunk Pruning (deleting .mca chunk entries + BlueMap tiles) and Server Pre-Generation (Chunky-style persistent generation queue).

2. Backend Implementation Plan (Java: common, forge, fabric, cli)


2.1 World Metadata & Modded Worldgen Detection

• Endpoint: GET /maps/<map-id>/meta.json
• Data Payload:json
{
  "mapId": "world",
  "isLiveServer": true,
  "serverMcVersion": "1.21.4",
  "seed": "1234567890123456789",
  "hasModdedWorldgen": true,
  "detectedWorldgenMods": ["terralith", "tectonic"],
  "defaultFallbackMode": "server"
}
Use code with caution.
• Detection Logic (forge & fabric modules):
	• Inspect the server's RegistryAccess (Registries.BIOME, Registries.NOISE_SETTINGS, Registries.DENSITY_FUNCTION) for non-minecraft: namespaces, and check loaded mod IDs against known worldgen mods (e.g., terralith, biomesoplenty, byg, oh_the_biomes_weve_gone, tectonic, regions_unexplored, alexscaves, william_wythers).
	• If non-vanilla namespaces exist in worldgen registries, set hasModdedWorldgen = true and defaultFallbackMode = "server". Otherwise default to "client".
	• Allow explicit overrides in maps/<map-id>.conf (fallback-mode = "auto" | "client" | "server", seed-override = "", version-override = "") so standalone Docker containers (e.g., downloaded maps) work out of the box.

2.2 Ephemeral In-Memory Server Chunk Generator

• Goal: When the web frontend requests a tile (x, z) that does not exist on disk and fallbackMode == "server", synthesize it in RAM without saving to disk or triggering entity/block ticks.
• Implementation (forge & fabric platform bridges):
	• Create an EphemeralWorldView implementing BlueMap's World / Chunk abstraction (de.bluecolored.bluemap.core.world.World).
	• When BlueMap's tile renderer (TileRenderer) queries a chunk (cx, cz) not present in the region file cache:
		1. Check a bounded LRU RAM Cache (e.g., max 512 chunks) for (cx, cz).
		2. On cache miss, invoke the server's ServerChunkCache.getGenerator() (ChunkGenerator) on a dedicated low-priority worker executor (using ProtoChunk / ImposterProtoChunk up to ChunkStatus.SURFACE or ChunkStatus.FEATURES without adding to ChunkMap's persistent updatingChunkMap).
		3. Pass the resulting ProtoChunk block states and biome palette directly into BlueMap's HiresModelManager / LowresModelManager to render the .prbm / tile binary in memory, stream it to the HTTP response, and discard/LRU-evict the chunk without ever calling RegionFileStorage.write().
	• Rate Limiting & Circuit Breaker: Cap concurrent ephemeral chunk generations (e.g., max 2–4 threads, max N requests/sec per IP) and pause ephemeral generation if server MSPT exceeds 45ms.

2.3 Dedicated Biome Layer Tile Pipeline

• Extend BlueMap's LowresModelManager (or add a lightweight biome-tiles generator) so persisted chunks also export a 2D biome-ID grid tile alongside standard block tiles. This allows the Biome Layer toggle to seamlessly render both explored and unexplored chunks in uniform biome colors.

2.4 Authentication & Admin Chunk Operations

• Auth (webserver.conf):
	• Add admin-password-hash (BCrypt) and session-ttl-minutes settings.
	• Implement POST /api/auth/login (returns HttpOnly; SameSite=Strict session cookie) and GET /api/auth/status.
• Chunk Pruning (POST /api/admin/<map-id>/prune):
	• Payload: { "regions": [[rx, rz], ...], "chunks": [[cx, cz], ...] }.
	• Safety Protocol: If isLiveServer == true, verify none of the target chunks are currently loaded in ServerChunkCache (and have 0 players within simulation distance). If loaded, reject with 409 Conflict listing active chunks (or provide an optional forceUnload flag that teleports/kicks players out of the selection first).
	• Modify .mca region headers/sectors atomically (using BlueMap's region file utilities or deleting entire .mca files when all 1024 chunks in a region are selected), then delete the corresponding rendered BlueMap tiles so they immediately revert to unexplored fallback rendering.
• Chunk Pre-Generation (POST /api/admin/<map-id>/generate & DELETE /api/admin/<map-id>/generate):
	• Available only when isLiveServer == true.
	• Queues target chunk coordinates into a tick-budgeted server task (consuming max e.g. 15ms per server tick) that loads chunks at ChunkStatus.FULL, marks them dirty for saving, and triggers BlueMap's normal map update pipeline.
	• Expose live progress (chunksDone, chunksTotal, cps, mspt) via GET /api/admin/<map-id>/tasks.

3. Frontend Implementation Plan (Vue.js + Three.js: implementations/web)


3.1 Progressive 3-Tier Zoom Camera & LOD Controller

Modify BlueMap's Three.js camera controller and tile manager (MapViewer / TileManager) to enforce three distinct zoom states based on camera distance d (with user-configurable thresholds):
1. Tier 1 — 2D Flat Map (d > T_mid):
	• Lock camera pitch to top-down (90° / nadir) and disable free tilt rotation.
	• Render flat 2D orthographic-style quad tiles (either persisted 2D tiles or fast 2D canvas/texture tiles from the Web Worker) for ultra-fast panning across thousands of blocks.
2. Tier 2 — 3D Surface Heightmap (T_close < d <= T_mid):
	• Unlock camera tilt (up to e.g. 60°) and orbit rotation.
	• Render BlueMap's low-res LOD surface meshes for explored chunks, and 3D heightmap terrain meshes (surface elevation + biome/top-block vertex colors, no subterranean caves) for unexplored chunks.
3. Tier 3 — Full 3D Block View (d <= T_close):
	• Full 3D camera freedom.
	• Render BlueMap's high-res .prbm block meshes for explored chunks.
	• For unexplored chunks:
		• If fallbackMode === "server", fetch server-rendered .prbm tiles from the ephemeral generator endpoint.
		• If fallbackMode === "client", generate full top-surface + overhang block column meshes in the Web Worker (capped to a tight radius around the camera target to protect browser RAM).

3.2 Client-Side Procedural Engine (Web Workers)

• Integrate misode/deepslate (or a WASM build of cubiomes + deepslate worldgen) inside a dedicated WorldgenWorker pool (navigator.hardwareConcurrency - 1 workers).
• Support selectable Minecraft generation profiles (1.18, 1.19, 1.20, 1.21+) so switching the version dropdown invalidates client-generated tiles and immediately re-renders unexplored terrain using that version's noise/biome rules.
• Tile Interceptor: Hook BlueMap's tile loader so when a real tile HTTP request returns 404:
	• Route to GET /maps/<map-id>/ephemeral/<tile-path> if fallbackMode === "server".
	• Dispatch to WorldgenWorker if fallbackMode === "client".

3.3 Google Maps-Style Layer Switcher & Controls

Add a floating layer/control widget to the BlueMap UI:
• Base Layer Selector:
	• Block View: True block textures/colors for both real and generated terrain.
	• Biome View: Flat/shaded biome color palette across the entire map.
	• Hybrid Explorer (Default): Real chunks in full Block View; unexplored chunks rendered with a subtle translucent tint/desaturation (or biome shading) + a toggleable "Show Unexplored Boundary" grid outline so players clearly see where generated land ends.
• Generation Source & Version Panel:
	• Toggle between Client-Side (Browser) and Server-Side (In-Memory) (disabled if isLiveServer == false).
	• Version selector dropdown (1.18 – 1.21+) when Client-Side is active.

3.4 Authenticated Admin Selection Tool

• Add an Admin Login button in the sidebar. Once authenticated, enable an Edit Chunks toolbar mode:
	• Renders a world-aligned chunk (16x16) and region (512x512) grid overlay on the map.
	• Click-and-drag rectangle selection showing exact chunk count and estimated disk size.
	• Action buttons: Prune Selected Chunks (with confirmation modal) and Pre-Generate Selected Chunks (with live progress bar widget).

4. Crucial Technical Gotchas to Watch Out For

1. Minecraft 1.18–1.21+ API Churn Across Loaders:
	• Mojang completely overhauled chunk generation internals between 1.18.2, 1.19.4, 1.20.5 (Data Components), and 1.21+.
	• Rule for the Agent: Isolate all ChunkGenerator / ProtoChunk / RegistryAccess calls behind a strict internal Java interface (EphemeralChunkProvider) inside BlueMap's loader-specific subprojects (forge-1.18, forge-1.20.1, fabric-1.21, etc.), keeping 95% of the HTTP routing, LRU caching, and tile mesh conversion inside common.
2. Thread-Safety & Deadlocks During In-Memory Server Generation:
	• Many modded ChunkGenerator implementations (especially ones placing features or structures) assume they are running on Minecraft's WORLDGEN executor pool and may deadlock if invoked synchronously on the main server thread or HTTP Netty threads.
	• Rule for the Agent: Always execute EphemeralChunkProvider tasks on a separate ExecutorService with a strict timeout (e.g., 5000ms per chunk), and only run generation stages up to SURFACE / FEATURES—never run SPAWN (entity spawning) or LIGHT if the mod hooks world-level entity lists, as adding entities to a live ServerLevel from a background thread will throw ConcurrentModificationException and crash the server.
3. Browser Memory Spikes on Tier 3 (Full 3D) Client Generation:
	• Generating full 3D block meshes in JavaScript for dozens of chunks simultaneously can easily exceed 2–4 GB of browser tab memory.
	• Rule for the Agent: Enforce a strict tile budget in Tier 3 for client-generated chunks (e.g., only generate Tier 3 full 3D meshes within a 128–256 block radius of the camera's focal point, keeping everything beyond that at Tier 2 heightmap LOD).
4. Modded Client-Side Fallback Expectations:
	• If a user switches a modded world from Server-Side to Client-Side fallback in the UI, deepslate will render vanilla terrain that won't match the modded chunks at the border. Display a small info badge in the UI when hasModdedWorldgen == true and fallbackMode == "client" noting that terrain preview uses vanilla generation rules.
