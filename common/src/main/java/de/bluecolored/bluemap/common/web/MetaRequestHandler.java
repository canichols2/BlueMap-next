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
import de.bluecolored.bluemap.core.logger.Logger;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Collections;
import java.util.Map;

import com.google.gson.Gson;

/**
 * Handles requests for /maps/{id}/meta.json files.
 * Returns metadata about a map including mod detection, generation status, and configuration flags.
 * Used by the client to determine fallback modes and show terrain mismatch warnings.
 */
public class MetaRequestHandler implements HttpRequestHandler {

    private final Path basePath;
    private final String serverMcVersion;
    private final boolean liveServer;
    private final String mapIdOverride;
    private final Map<String, Map<String, Object>> cache = new HashMap<>();
    private static final int CACHE_MAX_AGE_SECONDS = 3600;

    public MetaRequestHandler(Path basePath) {
        this(basePath, null, false);
    }

    public MetaRequestHandler(Path basePath, String serverMcVersion, boolean liveServer) {
        this.basePath = basePath;
        this.serverMcVersion = serverMcVersion;
        this.liveServer = liveServer;
        this.mapIdOverride = basePath.getFileName() == null ? null : basePath.getFileName().toString();
    }

    @Override
    public HttpResponse handle(HttpRequest request) {
        String path = request.getRawPath();
        if (!path.startsWith("/")) {
            return new HttpResponse(de.bluecolored.bluemap.common.web.http.HttpStatusCode.NOT_FOUND);
        }

        String[] parts = path.substring(1).split("/");
        String mapId;
        if (parts.length == 1 && "meta.json".equals(parts[0]) && mapIdOverride != null) {
            mapId = mapIdOverride;
        } else if (parts.length == 3 && "maps".equals(parts[0]) && "meta.json".equals(parts[2])) {
            mapId = parts[1];
        } else {
            return new HttpResponse(de.bluecolored.bluemap.common.web.http.HttpStatusCode.NOT_FOUND);
        }
        Map<String, Object> meta = getOrCreateMeta(mapId);
        if (meta == null) {
            return new HttpResponse(de.bluecolored.bluemap.common.web.http.HttpStatusCode.NOT_FOUND);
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
            Path mapPath = mapId.equals(mapIdOverride) ? basePath : basePath.resolve(mapId);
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
                meta.put("mapId", mapId);
                meta.put("name", settings.getOrDefault("name", mapId));
                meta.put("version", settings.getOrDefault("version", "unknown"));
                meta.put("isLiveServer", liveServer);
                if (serverMcVersion != null) meta.put("serverMcVersion", serverMcVersion);
                Object seed = settings.get("seed");
                if (seed instanceof Number) meta.put("seed", ((Number) seed).longValue());
                meta.put("hasModdedWorldgen", false);
                meta.put("detectedWorldgenMods", Collections.emptyList());
                meta.put("defaultFallbackMode", "auto");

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
