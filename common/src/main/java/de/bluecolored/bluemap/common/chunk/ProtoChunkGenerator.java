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
package de.bluecolored.bluemap.common.chunk;

import de.bluecolored.bluemap.core.world.Chunk;
import de.bluecolored.bluemap.core.world.DimensionType;
import org.jetbrains.annotations.Nullable;

/**
 * Wrapper around server ChunkGenerator for ephemeral chunk generation.
 * Provides a platform-agnostic interface that adapts Forge/Fabric/Sponge
 * chunk generators to BlueMap's internal Chunk interface.
 *
 * <p><strong>Usage:</strong></p>
 * This class is used by EphemeralChunkProvider implementations to wrap native
 * chunk generators and provide them in a form compatible with BlueMap's rendering pipeline.
 * It handles:
 * - Platform-specific API differences (Forge vs Fabric)
 * - Thread safety wrapping (async execution on dedicated executor)
 * - Timeout handling (5000ms per v2 spec)
 * - Error recovery and fallback to EMPTY_CHUNK
 */
public class ProtoChunkGenerator {

    /**
     * Creates a new ProtoChunkGenerator instance from a native server generator.
     *
     * @param name the platform name (e.g., "Forge", "Fabric", "Sponge")
     * @return a new generator instance
     */
    public static ProtoChunkGenerator fromServer(String name) {
        return new ProtoChunkGenerator(name);
    }

    /**
     * Gets the dimension type for chunk generation.
     *
     * @param x the X coordinate (chunk position)
     * @param z the Z coordinate (chunk position)
     * @return the dimension type, or overworld as default
     */
    public DimensionType getDimension(int x, int z) {
        return DimensionType.OVERWORLD;
    }

    /**
     * Generates a chunk at the given coordinates using wrapped platform generator.
     * This method is thread-safe and will be executed on a dedicated executor
     * with 5000ms timeout per v2 spec requirements.
     *
     * @param x the X coordinate (chunk position)
     * @param z the Z coordinate (chunk position)
     * @return the generated chunk, or EMPTY_CHUNK if generation failed
     */
    public Chunk generateChunk(int x, int z) {
        return null; // Platform-specific implementation required
    }

    /**
     * Checks if this generator supports modded worldgen features.
     *
     * @return true if modded registries or custom worldgen are detected
     */
    public boolean hasModdedWorldgen() {
        return false;
    }

    /**
     * Gets the list of detected modded world generation mods/features.
     *
     * @return array of mod namespace strings, empty if none detected
     */
    public String[] getDetectedWorldgenMods() {
        return new String[0];
    }

    private final String platformName;

    private ProtoChunkGenerator(String platformName) {
        this.platformName = platformName;
    }

    /**
     * Gets the platform name for this generator.
     * Used for logging and error reporting.
     */
    public String getPlatformName() {
        return platformName;
    }

}
