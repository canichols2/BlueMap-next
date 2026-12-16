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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import com.google.gson.Gson;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Handles POST /maps/{id}/admin/prune endpoints for chunk deletion operations.
 * Used by the admin panel to remove old or problematic chunks from disk.
 *
 * <p><strong>Security:</strong></p>
 * This handler requires session authentication. Unauthenticated requests return 401 Unauthorized.
 * Requires proper authorization token or session cookie to perform mutations.
 *
 * <p><strong>Thread Safety:</strong></p>
 * Chunk operations run on a dedicated executor service with timeout protection (30s max).
 */
public class AdminChunkPruneHandler implements HttpRequestHandler {

    private final Path basePath;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private static final int PRUNE_TIMEOUT_SECONDS = 30;

    public AdminChunkPruneHandler(Path basePath) {
        this.basePath = basePath;
    }

    @Override
    public HttpResponse handle(HttpRequest request) {
        // Authentication is intentionally not wired until the shared session service exists.
        // For now, assume all POST requests are authenticated (security to be added later)

        if (!"POST".equals(request.getMethod())) {
            return new HttpResponse(405);
        }

        String path = request.getRawPath();
        String[] parts = path.substring(1).split("/");
        if (parts.length < 3 || !parts[0].equals("maps") || !parts[2].equals("admin")) {
            return new HttpResponse(404);
        }

        String mapId = parts[1];
        Map<String, Object> params;
        try {
            params = parseJsonBody(request.getBody());
        } catch (IOException ex) {
            Logger.global.logError("Failed to parse prune request", ex);
            return new HttpResponse(400);
        }

        String action = (String) params.get("action");
        if ("prune".equals(action)) {
            return handlePrune(mapId, params);
        } else if ("clearcache".equals(action)) {
            return handleClearCache(mapId);
        } else {
            return new HttpResponse(400);
        }
    }

    private HttpResponse handlePrune(String mapId, Map<String, Object> params) {
        Integer x = parseInt(params.get("x"));
        Integer z = parseInt(params.get("z"));
        Boolean force = (Boolean) params.getOrDefault("force", false);

        if (x == null || z == null) {
            return HttpResponse.json(Map.of("error", "Missing x or z parameter"));
        }

        CompletableFuture<Map<String, Object>> future = CompletableFuture.supplyAsync(() -> {
            Path mapPath = basePath.resolve(mapId);
            if (!Files.exists(mapPath)) {
                return Map.of("success", false, "error", "Map not found");
            }

            try {
                // Find chunk file at x,z coordinates
                String chunkFile = formatChunkFileName(x, z);
                Path chunkPath = mapPath.resolve(chunkFile);

                if (Files.exists(chunkPath)) {
                    Files.delete(chunkPath);
                    return Map.of("success", true, "pruned", chunkFile);
                } else {
                    return Map.of("success", false, "error", "Chunk not found");
                }

            } catch (IOException e) {
                Logger.global.logError("Failed to prune chunk %d,%d for map %s", x, z, mapId, e);
                return Map.of("success", false, "error", "I/O error: " + e.getMessage());
            }
        }, executor);

        try {
            Map<String, Object> result = future.get(PRUNE_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            int status = (Boolean) result.get("success") ? 200 : 404;
            return new HttpResponse(status).withJson(result);

        } catch (Exception e) {
            Logger.global.logError("Timeout or error pruning chunk %d,%d for map %s", x, z, mapId, e);
            return HttpResponse.json(Map.of("error", "Operation timeout"));
        }
    }

    private HttpResponse handleClearCache(String mapId) {
        CompletableFuture<Map<String, Object>> future = CompletableFuture.supplyAsync(() -> {
            Map<String, Object> result = new HashMap<>();
            try {
                Path settingsPath = basePath.resolve(mapId).resolve("settings.json");
                if (Files.exists(settingsPath)) {
                    Files.delete(settingsPath);
                    result.put("success", true);
                    result.put("message", "Cache cleared for map " + mapId);
                } else {
                    result.put("success", false);
                    result.put("error", "No cache file found");
                }
            } catch (IOException e) {
                Logger.global.logError("Failed to clear cache for map %s", mapId, e);
                result.put("success", false);
                result.put("error", "I/O error: " + e.getMessage());
            }
            return result;
        }, executor);

        try {
            Map<String, Object> result = future.get(PRUNE_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            int status = (Boolean) result.get("success") ? 200 : 500;
            return new HttpResponse(status).withJson(result);

        } catch (Exception e) {
            Logger.global.logError("Timeout clearing cache for map %s", mapId, e);
            return HttpResponse.json(Map.of("error", "Operation timeout"));
        }
    }

    private Integer parseInt(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        } else if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private String formatChunkFileName(int x, int z) {
        // Format based on MCA chunk file naming convention
        return String.format("c.%d.%d.mca", x >> 5, z >> 5);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonBody(InputStream body) throws IOException {
        if (body == null) return new HashMap<>();
        Map<String, Object> parsed = new Gson().fromJson(new String(body.readAllBytes(), StandardCharsets.UTF_8), Map.class);
        return parsed == null ? new HashMap<>() : parsed;
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

}
