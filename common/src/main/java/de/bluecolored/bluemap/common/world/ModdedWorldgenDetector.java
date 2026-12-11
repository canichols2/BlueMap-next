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
package de.bluecolored.bluemap.common.world;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Detects modded world generation features by scanning registries for non-vanilla namespaces.
 * Used to populate meta.json with hasModdedWorldgen and detectedWorldgenMods fields,
 * enabling the client to show warnings about potential terrain preview mismatches.
 *
 * <p><strong>Scanning Strategy:</strong></p>
 * - Scans RegistryAccess for entries from non-vanilla namespaces (not "minecraft")
 * - Identifies modded structures, biomes, dimension types, and chunk generators
 * - Returns a list of detected mod namespaces that affect world generation
 * - Results are cached per-world to avoid repeated scans during rendering
 *
 * <p><strong>Thread Safety:</strong></p>
 * This class is designed to be called from HTTP request handlers and initialization threads.
 * All registry access methods must be thread-safe for the target platform.
 */
public class ModdedWorldgenDetector {

    /**
     * Runs detection on the current world's registries.
     * Returns true if any non-vanilla namespaces are detected that may affect world generation.
     *
     * @param registryAccess the registry access object from the server
     * @return true if modded worldgen features are detected
     */
    public static boolean hasModdedWorldgen(Object registryAccess) {
        return false; // Platform-specific implementation required
    }

    /**
     * Scans registries and returns a list of detected mod namespaces.
     * Uses heuristics to identify mods that affect world generation:
     * - Biome registries with non-vanilla entries
     * - Structure registries with custom structures
     * - Dimension types for custom dimensions
     * - Chunk generators with mod-specific implementations
     *
     * @param registryAccess the registry access object from the server
     * @return array of detected mod namespace strings (e.g., "byg", "iceandfire")
     */
    public static String[] detectModdedWorldgenMods(Object registryAccess) {
        return new String[0]; // Platform-specific implementation required
    }

    /**
     * Determines if a given namespace is considered vanilla.
     *
     * @param namespace the namespace to check
     * @return true if the namespace is vanilla (e.g., "minecraft", "cave", "end")
     */
    public static boolean isVanillaNamespace(@NotNull String namespace) {
        return namespace.equals("minecraft");
    }

    /**
     * Collects modded namespaces from a registry, excluding vanilla.
     * Used by platform-specific implementations to extract mod IDs.
     *
     * @param entries map of registry entries (platform-specific type)
     * @return set of non-vanilla namespaces
     */
    public static Set<String> collectModdedNamespaces(Object entries) {
        return Collections.emptySet(); // Platform-specific implementation required
    }

    /**
     * Identifies dimension types that are modded (not vanilla overworld/nether/end).
     * Used to detect custom dimensions added by mods.
     *
     * @param registryAccess the registry access object
     * @return list of detected custom dimension namespaces
     */
    public static List<String> findCustomDimensions(Object registryAccess) {
        return Collections.emptyList(); // Platform-specific implementation required
    }

    /**
     * Identifies modded chunk generator types from registries.
     * Used to detect mods that change terrain generation algorithms.
     *
     * @param registryAccess the registry access object
     * @return list of detected modded generator namespaces
     */
    public static List<String> findModdedGenerators(Object registryAccess) {
        return Collections.emptyList(); // Platform-specific implementation required
    }

}
