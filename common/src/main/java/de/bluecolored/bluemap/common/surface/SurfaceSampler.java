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

import de.bluecolored.bluemap.core.world.Chunk;
import de.bluecolored.bluemap.core.world.World;

public interface SurfaceSampler {
    SurfaceSample sample(World world, int blockX, int blockZ);

    static SurfaceSampler activeGenerator(SurfaceGenerator generator) {
        SurfaceSampler generated = generatedChunks();
        return (world, blockX, blockZ) -> {
            SurfaceSample existing = generated.sample(world, blockX, blockZ);
            if (existing.status() == SurfaceSample.Status.GENERATED) return existing;
            try {
                return new SurfaceSample(blockX, blockZ, generator.getSurfaceY(blockX, blockZ),
                        SurfaceSample.Status.PREVIEW, "active-generator");
            } catch (Exception ignored) {
                return SurfaceSample.unavailable(blockX, blockZ);
            }
        };
    }

    static SurfaceSampler generatedChunks() {
        return (world, blockX, blockZ) -> {
            int chunkX = Math.floorDiv(blockX, 16);
            int chunkZ = Math.floorDiv(blockZ, 16);
            Chunk chunk = world.getChunk(chunkX, chunkZ);
            int localX = Math.floorMod(blockX, 16);
            int localZ = Math.floorMod(blockZ, 16);
            if (!chunk.isGenerated() || !chunk.hasWorldSurfaceHeights())
                return SurfaceSample.unavailable(blockX, blockZ);
            return new SurfaceSample(blockX, blockZ, chunk.getWorldSurfaceY(localX, localZ),
                    SurfaceSample.Status.GENERATED, "loaded-chunk");
        };
    }
}
