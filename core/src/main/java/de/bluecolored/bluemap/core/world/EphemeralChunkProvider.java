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
package de.bluecolored.bluemap.core.world;

import org.jetbrains.annotations.Nullable;

/**
 * Interface for platform-specific chunk generators used to generate ephemeral (in-memory) chunks.
 * Used for client-side world generation fallback, modded worldgen detection, and admin chunk operations.
 *
 * <p><strong>Thread Safety Requirements:</strong></p>
 * - All methods must be thread-safe as they may be called from HTTP server threads, web worker handlers,
 *   or async task queues
 * - Platform implementations MUST wrap all generator invocations in {@code CompletableFuture.supplyAsync()}
 *   on a dedicated ExecutorService with timeout handling (5000ms per spec)
 * - Chunk generators may block and should never be called directly from I/O threads
 */
public interface EphemeralChunkProvider {

    /**
     * Generates an ephemeral chunk at the given coordinates.
     *
     * @param world the world to generate the chunk in
     * @param x the X coordinate (chunk position)
     * @param z the Z coordinate (chunk position)
     * @param includeBiomes whether to include biome data
     * @return the generated chunk, or null if generation failed
     * @throws RuntimeException if generation exceeds timeout or encounters error
     */
    Chunk generateChunk(World world, int x, int z, boolean includeBiomes);

    /**
     * Checks if this provider supports modded world generation features.
     * Used to signal that client-side fallback may produce terrain mismatches.
     *
     * @return true if this provider handles modded registries or custom worldgen
     */
    default boolean hasModdedWorldgen() {
        return false;
    }

    /**
     * Gets the list of detected modded world generation mods/features.
     * Returned as an array of mod namespace strings (e.g., "minecraft", "byg", "iceandfire").
     *
     * @return array of mod namespaces, empty array if none detected
     */
    default String[] getDetectedWorldgenMods() {
        return new String[0];
    }

    /**
     * Gets the maximum Y level for world generation.
     * Used to determine chunk height bounds for in-memory chunks.
     *
     * @return the maximum Y level (typically 320 for modern versions)
     */
    default int getMaxGenerationY() {
        return 320;
    }

    /**
     * Gets the minimum Y level for world generation.
     * Used to determine chunk height bounds for in-memory chunks.
     *
     * @return the minimum Y level (typically -64 for modern versions)
     */
    default int getMinGenerationY() {
        return -64;
    }

}
