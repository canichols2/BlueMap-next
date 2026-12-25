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

import de.bluecolored.bluemap.common.surface.SurfaceSampler;
import de.bluecolored.bluemap.common.web.http.ChunkedOutputStream;
import de.bluecolored.bluemap.common.web.http.HttpRequest;
import de.bluecolored.bluemap.common.web.http.HttpResponse;
import de.bluecolored.bluemap.core.util.Grid;
import de.bluecolored.bluemap.core.world.Chunk;
import de.bluecolored.bluemap.core.world.DimensionType;
import de.bluecolored.bluemap.core.world.Entity;
import de.bluecolored.bluemap.core.world.Region;
import de.bluecolored.bluemap.core.world.World;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurfaceMapRequestHandlerTest {
    @Test
    void tileEndpointReturnsSamplesForNegativeTileCoordinates() throws Exception {
        SurfaceMapRequestHandler handler = new SurfaceMapRequestHandler(
                new TestWorld(), SurfaceSampler.activeGenerator((x, z) -> 64));
        HttpRequest request = new HttpRequest(InetAddress.getLoopbackAddress(), "GET",
                "/tiles/-1/-2.json", "HTTP/1.1");

        HttpResponse response = handler.handle(request);
        String body = readBody(response);

        assertEquals(200, response.getStatusCode().getCode());
        assertTrue(body.startsWith("{\"tileX\":-1,\"tileZ\":-2"));
        assertEquals(256, count(body, "\"status\":\"preview\""));
        assertTrue(body.contains("\"x\":-256"));
        assertTrue(body.contains("\"z\":-512"));
    }

    @Test
    void overflowingTileCoordinatesAreRejected() throws Exception {
        SurfaceMapRequestHandler handler = new SurfaceMapRequestHandler(
                new TestWorld(), SurfaceSampler.generatedChunks());
        HttpRequest request = new HttpRequest(InetAddress.getLoopbackAddress(), "GET",
                "/tiles/10000000/0.json", "HTTP/1.1");

        assertEquals(400, handler.handle(request).getStatusCode().getCode());
    }

    private static String readBody(HttpResponse response) throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        ChunkedOutputStream output = new ChunkedOutputStream(raw);
        response.getBody().write(output);
        output.close();
        byte[] bytes = raw.toByteArray();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        int offset = 0;
        while (offset < bytes.length) {
            int lineEnd = indexOf(bytes, offset, (byte) '\r', (byte) '\n');
            int size = Integer.parseInt(new String(bytes, offset, lineEnd - offset, StandardCharsets.US_ASCII), 16);
            if (size == 0) break;
            int dataStart = lineEnd + 2;
            body.write(bytes, dataStart, size);
            offset = dataStart + size + 2;
        }
        return body.toString(StandardCharsets.UTF_8);
    }

    private static int indexOf(byte[] bytes, int start, byte first, byte second) {
        for (int i = start; i + 1 < bytes.length; i++)
            if (bytes[i] == first && bytes[i + 1] == second) return i;
        throw new AssertionError("missing CRLF");
    }

    private static int count(String value, String needle) {
        int count = 0, index = 0;
        while ((index = value.indexOf(needle, index)) >= 0) { count++; index += needle.length(); }
        return count;
    }

    private static final class TestWorld implements World {
        public String getId() { return "test"; }
        public DimensionType getDimensionType() { return DimensionType.OVERWORLD; }
        public Grid getChunkGrid() { return null; }
        public Grid getRegionGrid() { return null; }
        public Chunk getChunkAtBlock(int x, int z) { return Chunk.EMPTY_CHUNK; }
        public Chunk getChunk(int x, int z) { return Chunk.EMPTY_CHUNK; }
        public Region<Chunk> getRegion(int x, int z) { return null; }
        public Collection<com.flowpowered.math.vector.Vector2i> listRegions() { return List.of(); }
        public void preloadRegionChunks(int x, int z, java.util.function.Predicate<com.flowpowered.math.vector.Vector2i> f) {}
        public void invalidateChunkCache() {}
        public void invalidateChunkCache(int x, int z) {}
        public void iterateEntities(int minX, int minZ, int maxX, int maxZ, Consumer<Entity> consumer) {}
    }
}
