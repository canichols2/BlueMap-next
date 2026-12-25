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
package de.bluecolored.bluemap.common.surface;

import de.bluecolored.bluemap.core.util.Grid;
import de.bluecolored.bluemap.core.world.Chunk;
import de.bluecolored.bluemap.core.world.DimensionType;
import de.bluecolored.bluemap.core.world.Entity;
import de.bluecolored.bluemap.core.world.Region;
import de.bluecolored.bluemap.core.world.World;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SurfaceSamplerTest {
    @Test
    void generatedChunkSurfaceIsReturnedWithGeneratedStatus() {
        Chunk chunk = new Chunk() {
            public boolean isGenerated() { return true; }
            public boolean hasWorldSurfaceHeights() { return true; }
            public int getWorldSurfaceY(int x, int z) { return 70 + x + z; }
        };
        AtomicReference<String> requestedChunk = new AtomicReference<>();
        SurfaceSample sample = SurfaceSampler.generatedChunks().sample(new FakeWorld(chunk, requestedChunk), -1, -1);
        assertEquals("-1,-1", requestedChunk.get());
        assertEquals(-1, sample.x());
        assertEquals(-1, sample.z());
        assertEquals(100, sample.height());
        assertEquals(SurfaceSample.Status.GENERATED, sample.status());
    }

    @Test
    void activeGeneratorPreviewsUngeneratedChunkWithoutChangingGeneratedStatus() {
        SurfaceSample sample = SurfaceSampler.activeGenerator((x, z) -> 128)
                .sample(new FakeWorld(Chunk.EMPTY_CHUNK), 32, -16);
        assertEquals(32, sample.x());
        assertEquals(-16, sample.z());
        assertEquals(128, sample.height());
        assertEquals(SurfaceSample.Status.PREVIEW, sample.status());
        assertEquals("active-generator", sample.source());
    }

    @Test
    void ungeneratedChunkIsExplicitlyUnavailable() {
        SurfaceSample sample = SurfaceSampler.generatedChunks().sample(new FakeWorld(Chunk.EMPTY_CHUNK), 0, 0);
        assertEquals(SurfaceSample.Status.UNAVAILABLE, sample.status());
    }

    @Test
    void generatedChunkDoesNotInvokePreviewGenerator() {
        AtomicInteger calls = new AtomicInteger();
        Chunk chunk = new Chunk() {
            public boolean isGenerated() { return true; }
            public boolean hasWorldSurfaceHeights() { return true; }
            public int getWorldSurfaceY(int x, int z) { return 72; }
        };
        SurfaceSample sample = SurfaceSampler.activeGenerator((x, z) -> {
            calls.incrementAndGet();
            return 128;
        }).sample(new FakeWorld(chunk), 0, 0);
        assertEquals(SurfaceSample.Status.GENERATED, sample.status());
        assertEquals(0, calls.get());
    }

    @Test
    void generatorFailureBecomesUnavailable() {
        SurfaceSample sample = SurfaceSampler.activeGenerator((x, z) -> {
            throw new IllegalStateException("generator unavailable");
        }).sample(new FakeWorld(Chunk.EMPTY_CHUNK), 0, 0);
        assertEquals(SurfaceSample.Status.UNAVAILABLE, sample.status());
    }

    private static final class FakeWorld implements World {
        private final Chunk chunk;
        private final AtomicReference<String> requestedChunk;
        private FakeWorld(Chunk chunk) { this(chunk, null); }
        private FakeWorld(Chunk chunk, AtomicReference<String> requestedChunk) {
            this.chunk = chunk;
            this.requestedChunk = requestedChunk;
        }
        public String getId() { return "test"; }
        public DimensionType getDimensionType() { return DimensionType.OVERWORLD; }
        public Grid getChunkGrid() { return null; }
        public Grid getRegionGrid() { return null; }
        public Chunk getChunkAtBlock(int x, int z) { return chunk; }
        public Chunk getChunk(int x, int z) {
            if (requestedChunk != null) requestedChunk.set(x + "," + z);
            return chunk;
        }
        public Region<Chunk> getRegion(int x, int z) { return null; }
        public Collection<com.flowpowered.math.vector.Vector2i> listRegions() { return List.of(); }
        public void preloadRegionChunks(int x, int z, java.util.function.Predicate<com.flowpowered.math.vector.Vector2i> f) {}
        public void invalidateChunkCache() {}
        public void invalidateChunkCache(int x, int z) {}
        public void iterateEntities(int minX, int minZ, int maxX, int maxZ, Consumer<Entity> consumer) {}
    }
}
