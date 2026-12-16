# v2 Upgrade - Core Backend Implementation TODOs

## Current Status:
✅ ADRES created and committed (NeoForge, Paper/Spigot deferrals)  
✅ EphemeralChunkProvider interface created  
✅ EphemeralWorldView in-memory abstraction created  
✅ ProtoChunkGenerator adapter wrapper created  
✅ ModdedWorldgenDetector created with basic structure  
✅ MetaRequestHandler skeleton created with v2 endpoint  
✅ SessionAuthHandler created (requires BCrypt library integration)  
✅ AdminChunkPruneHandler created  
✅ ChunkyGenerationQueue created  

## Files Created (committed to v2-upgrade-core-backend branch):
- common/src/main/java/de/bluecolored/bluemap/common/chunk/ProtoChunkGenerator.java
- common/src/main/java/de/bluecolored/bluemap/common/serverinterface/EphemeralWorldView.java  
- common/src/main/java/de/bluecolored/bluemap/common/web/AdminChunkPruneHandler.java
- common/src/main/java/de/bluecolored/bluemap/common/web/ChunkyGenerationQueue.java
- common/src/main/java/de/bluecolored/bluemap/common/web/MetaRequestHandler.java
- common/src/main/java/de/bluecolored/bluemap/common/web/SessionAuthHandler.java
- common/src/main/java/de/bluecolored/bluemap/common/world/ModdedWorldgenDetector.java
- core/src/main/java/de/bluecolored/bluemap/core/world/EphemeralChunkProvider.java
- docs/decisions/001-defer-neoforge-support.md
- docs/decisions/002-defer-paper-spigot-support.md

## Required Manual Modifications:

### 1. MetaRequestHandler.java - Add JSON Parsing Helper Method
Add method after clearCache():
```java
@SuppressWarnings("unchecked")
private Map<String, Object> parseSettingsJson(String json) {
    // Use existing Configurate/Gson infrastructure already in project
    return new HashMap<>(); // TODO: Implement proper parsing with Configurater.ConfigurationLoader
}
```

Replace lines 108-113:
```java
String settings = parseSettingsJson(settingsJson);
String mapName = (String) settings.getOrDefault("name", mapId);
meta.put("id", mapId);
meta.put("name", mapName);
```

### 2. SessionAuthHandler.java - Add BCrypt Library Integration
Add import after line 31:
```java
import org.mindrot.jbcrypt.BCrypt;
```

Update hashPassword() at line ~90 to use `BCrypt.hashpw(password, BCrypt.gensalt())`

**Add to common/build.gradle.kts**:
```kotlin
api("org.mindrot:jbcrypt:0.4")
```

### 3. ModdedWorldgenDetector.java - Full Implementation
Replace TODO in scanForModdedWorldgen():
```java
// Access server's RegistryAccess via BlueMap.server.registryAccess()
// Scan all registries for modded namespaces (not starting with "minecraft:")
// Return set of detected mod IDs as String[]
```

### 4. Platform EphemeralChunkProvider Implementations
Create new files after PR merge:
- `implementations/fabric/src/main/java/de/bluecolored/bluemap/fabric/FabricEphemeralChunkProvider.java`
- `implementations/forge/src/main/java/de/bluecolored/bluemap/forge/ForgeEphemeralChunkProvider.java`

Must implement EphemeralChunkProvider interface and bridge to server worldgen APIs.

**Thread-safety**: Wrap all generator calls in CompletableFuture.supplyAsync() with 5s timeout (v2 spec line 124).

### 5. Plugin.java - Mount New Handlers
Mount handlers before map routes:
```java
webRequestHandler.get("/maps/{id}/meta.json", new MetaRequestHandler(basePath));
// Auth handlers mounted after, before other endpoints
```

### 6. Webapp JavaScript Files (later phase)
- common/webapp/src/js/map/TileLoader.js - Add onTileNotFound callback for ephemeral fallback
- common/webapp/src/js/util/TerrainHeightGenerator.js - Client-side surface mesh generation

## Estimated Remaining Work:
1. JSON parsing: 2 hours
2. BCrypt integration: 1 hour
3. ModdedWorldgenDetector: 4-6 hours
4. Platform adapters (Fabric + Forge): 8-12 hours
5. Plugin mounting: 2 hours
6. Testing: 4-8 hours
**Total**: ~22-31 hours
