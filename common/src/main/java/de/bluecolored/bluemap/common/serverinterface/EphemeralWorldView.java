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
package de.bluecolored.bluemap.common.serverinterface;

import de.bluecolored.bluemap.core.world.Chunk;

/**
 * In-memory world abstraction for ephemeral chunk generation and manipulation.
 * Provides a lightweight interface to generate, cache, and query chunks without
 * persisting them to disk. Used by EphemeralChunkProvider implementations.
 *
 * <p><strong>Usage Pattern:</strong></p>
 * 1. Create a new EphemeralWorldView instance for each generation operation
 * 2. Use getChunk(x, z) to retrieve cached or generate new chunks on demand
 * 3. Provide the view to downstream processing/rendering pipelines
 * 4. Discard after use - no persistence semantics
 *
 * <p><strong>Thread Safety:</strong></p>
 * This interface is designed to be accessed from HTTP server threads and web worker handlers.
 * Implementations must ensure thread-safety for all operations.
 */
public interface EphemeralWorldView {

    /**
     * Gets a chunk at the given coordinates, generating it if necessary.
     * Uses an internal LRU cache to avoid redundant generation of the same chunks.
     *
     * @param x the X coordinate (chunk position)
     * @param z the Z coordinate (chunk position)
     * @return the chunk, or EMPTY_CHUNK if generation failed or world is unloaded
     */
    Chunk getChunk(int x, int z);

    /**
     * Gets a chunk at the given coordinates with biome data.
     *
     * @param x the X coordinate (chunk position)
     * @param z the Z coordinate (chunk position)
     * @return the chunk with biome data, or EMPTY_CHUNK if generation failed
     */
    Chunk getChunkWithBiomes(int x, int z);

    /**
     * Checks if the world has a valid seed for deterministic generation.
     *
     * @return true if the world has an available seed
     */
    boolean hasSeed();

    /**
     * Gets the seed value for this world.
     * Used for reproducible chunk generation and client-side fallback.
     *
     * @return the world seed, or null if unavailable
     */
    Long getSeed();

    /**
     * Gets the dimension type for this world view.
     * Used to determine rendering mode (overworld, nether, end).
     *
     * @return the dimension type
     */
    de.bluecolored.bluemap.core.world.DimensionType getDimensionType();

    /**
     * Gets the maximum Y level available in this world view.
     *
     * @return the max Y level (e.g., 320 for modern versions)
     */
    int getMaxY();

    /**
     * Gets the minimum Y level available in this world view.
     *
     * @return the min Y level (e.g., -64 for modern versions)
     */
    int getMinY();

    /**
     * Checks if this world view supports modded world generation features.
     * Used to signal client-side that terrain previews may not match server rendering.
     *
     * @return true if modded registries or custom worldgen are present
     */
    boolean hasModdedWorldgen();

    /**
     * Gets the list of detected modded world generation mods/features.
     *
     * @return array of mod namespace strings, empty array if none detected
     */
    String[] getDetectedWorldgenMods();

}
