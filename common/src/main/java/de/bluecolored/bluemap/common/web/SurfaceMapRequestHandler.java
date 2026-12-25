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

import de.bluecolored.bluemap.common.surface.SurfaceSample;
import de.bluecolored.bluemap.common.surface.SurfaceSampler;
import de.bluecolored.bluemap.common.web.http.HttpRequest;
import de.bluecolored.bluemap.common.web.http.HttpRequestHandler;
import de.bluecolored.bluemap.common.web.http.HttpResponse;
import de.bluecolored.bluemap.common.web.http.HttpStatusCode;
import de.bluecolored.bluemap.core.world.World;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SurfaceMapRequestHandler implements HttpRequestHandler {
    private static final Pattern TILE = Pattern.compile("/tiles/(-?\\d+)/(-?\\d+)\\.json");
    private static final int TILE_BLOCKS = 256;
    private static final int SAMPLE_STEP = 16;
    private final World world;
    private final SurfaceSampler sampler;

    public SurfaceMapRequestHandler(World world, SurfaceSampler sampler) {
        this.world = world;
        this.sampler = sampler;
    }

    @Override
    public HttpResponse handle(HttpRequest request) {
        String path = request.getPath();
        if ("/capabilities.json".equals(path))
            return json("{\"version\":1,\"tileBlocks\":256,\"sampleStep\":16,\"statuses\":[\"generated\",\"preview\",\"unavailable\"]}");
        Matcher matcher = TILE.matcher(path);
        if (!matcher.matches()) return new HttpResponse(HttpStatusCode.NOT_FOUND);
        try {
            int tileX = Integer.parseInt(matcher.group(1));
            int tileZ = Integer.parseInt(matcher.group(2));
            StringBuilder body = new StringBuilder(4096);
            body.append("{\"tileX\":").append(tileX).append(
                    ",\"tileZ\":").append(tileZ).append(
                    ",\"step\":").append(SAMPLE_STEP).append(
                    ",\"samples\":[");
            boolean first = true;
            for (int z = 0; z < TILE_BLOCKS; z += SAMPLE_STEP) {
                for (int x = 0; x < TILE_BLOCKS; x += SAMPLE_STEP) {
                    int blockX = Math.addExact(Math.multiplyExact(tileX, TILE_BLOCKS), x);
                    int blockZ = Math.addExact(Math.multiplyExact(tileZ, TILE_BLOCKS), z);
                    SurfaceSample sample = safeSample(blockX, blockZ);
                    if (!first) body.append(',');
                    first = false;
                    body.append("{\"x\":").append(sample.x())
                            .append(",\"z\":").append(sample.z())
                            .append(",\"height\":").append(sample.height())
                            .append(",\"status\":\"").append(sample.status().name().toLowerCase())
                            .append("\",\"source\":\"").append(escape(sample.source())).append("\"}");
                }
            }
            return json(body.append("]}").toString());
        } catch (ArithmeticException | NumberFormatException ex) {
            return new HttpResponse(HttpStatusCode.BAD_REQUEST);
        }
    }

    private SurfaceSample safeSample(int blockX, int blockZ) {
        try {
            return sampler.sample(world, blockX, blockZ);
        } catch (RuntimeException ignored) {
            return SurfaceSample.unavailable(blockX, blockZ);
        }
    }

    private static HttpResponse json(String body) {
        HttpResponse response = new HttpResponse(HttpStatusCode.OK);
        response.setHeader("Content-Type", "application/json");
        response.setHeader("Cache-Control", "public, max-age=5");
        response.setBody(body);
        return response;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
