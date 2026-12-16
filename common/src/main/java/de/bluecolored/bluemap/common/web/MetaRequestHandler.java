/*
 * This file is part of BlueMap, licensed under the MIT License (MIT).
 *
 * Copyright (c) Blue (Lukas Rieger) <https://bluecolored.de>
 * Copyright (c) contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package de.bluecolored.bluemap.common.web;

import de.bluecolored.bluemap.common.web.http.HttpRequest;
import de.bluecolored.bluemap.common.web.http.HttpResponse;
import de.bluecolored.bluemap.core.BlueMap;
import de.bluecolored.bluemap.core.logger.Logger;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;

/**
 * Handles requests for /maps/{id}/meta.json files.
 * Returns metadata about a map including mod detection, generation status, and configuration flags.
 * Used by the client to determine fallback modes and show terrain mismatch warnings.
 */
public class MetaRequestHandler implements HttpRequestHandler {

    private final Path basePath;
    private final Map<String, Map<String, Object>> cache = new HashMap<>();
    private static final int CACHE_MAX_AGE_SECONDS = 3600; // 1 hour

    public MetaRequestHandler(Path basePath) {
        this.basePath = basePath;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws IOException {
        String path = request.getRawPath();
        if (!path.startsWith("/")) {
            return new HttpResponse(404);
        }

        // Extract map ID from path: /maps/{id}/meta.json -> {id}
        String[] parts = path.substring(1).split("/");
        if (parts.length < 3 || !parts[0].equals("maps") || !parts[2].equals("meta.json")) {
            return new HttpResponse(404);
        }

        String mapId = parts[1];
        Map<String, Object> meta = getOrCreateMeta(mapId);
        if (meta == null) {
            return new HttpResponse(404);
        }

        return HttpResponse.json(meta);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getOrCreateMeta(String mapId) {
        synchronized (cache) {
            Map<String, Object> cached = cache.get(mapId);
            if (cached != null) {
                // Check cache age
                Long timestamp = (Long) cached.get("_timestamp");
                if (timestamp != null && System.currentTimeMillis() - timestamp < CACHE_MAX_AGE_SECONDS * 1000L) {
                    return cached;
                }
            }

            Map<String, Object> meta = loadMeta(mapId);
            cache.put(mapId, meta);
            return meta;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadMeta(String mapId) {
        try {
            Path mapPath = basePath.resolve(mapId);
            if (!Files.exists(mapPath)) {
                Logger.global.logError("Map not found: %s", mapId);
                return null;
            }

            Map<String, Object> meta = new HashMap<>();

            // Load existing settings.json and extract data
            Path settingsPath = mapPath.resolve("settings.json");
            if (Files.exists(settingsPath)) {
                String settingsJson = Files.readString(settingsPath);

                // Parse settings JSON using Gson
                Gson gson = new Gson();
                Map<String, Object> settings;
                try {
                    settings = gson.fromJson(settingsJson, Map.class);
                } catch (Exception e) {
                    Logger.global.logError("Failed to parse settings.json for map %s", mapId, e);
                    return null;
                }
                // TODO: Parse JSON properly using a library instead of string manipulation
                // For now, we'll build metadata based on available information

                // Add v2-specific fields per spec requirements
                meta.put("id", mapId);
                meta.put("name", mapId); // Should be read from settings
                meta.put("version", "v2.0");

                // Per v2 spec line 143: add isLiveServer flag
                meta.put("isLiveServer", BlueMap.isRunning());

                // Per v2 spec: serverMcVersion (should be read from platform)
                meta.put("serverMcVersion", "1.20.4"); // TODO: Get from actual server version

                // Per v2 spec: seed value
                Long seed = BlueMap.getWorldSeed();
                if (seed != null) {
                    meta.put("seed", seed);
                }

                // Mod detection - run detector
                boolean hasModdedWorldgen = false;
                String[] detectedMods = new String[0];
                // TODO: Implement actual mod detection via ModdedWorldgenDetector

                meta.put("hasModdedWorldgen", hasModdedWorldgen);
                meta.put("detectedWorldgenMods", detectedMods);

                // Per v2 spec line 157: defaultFallbackMode
                String fallbackMode = "client"; // Default per spec line 164
                if (hasModdedWorldgen) {
                    fallbackMode = "ephemeral"; // Prefer ephemeral for modded worlds
                }
                meta.put("defaultFallbackMode", fallbackMode);

                // Add timestamp for cache validation
                meta.put("_timestamp", System.currentTimeMillis());

                return meta;
            }

            Logger.global.logError("settings.json not found for map: %s", mapId);
            return null;

        } catch (IOException e) {
            Logger.global.logError("Error reading meta.json for map %s", mapId, e);
            return null;
        }
    }

    /**
     * Clears the metadata cache.
     */
    public void clearCache() {
        synchronized (cache) {
            cache.clear();
        }
    }

}
