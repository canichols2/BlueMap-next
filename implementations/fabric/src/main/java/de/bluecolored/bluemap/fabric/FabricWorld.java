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
package de.bluecolored.bluemap.fabric;

import de.bluecolored.bluemap.common.serverinterface.ServerWorld;
import de.bluecolored.bluemap.common.surface.SurfaceSampler;
import de.bluecolored.bluemap.core.util.Key;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.levelgen.Heightmap;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

public class FabricWorld implements ServerWorld {

    private final WeakReference<net.minecraft.server.level.ServerLevel> delegate;
    private final Path worldFolder;
    private final Key dimension;

    public FabricWorld(net.minecraft.server.level.ServerLevel delegate) {
        this.delegate = new WeakReference<>(delegate);

        MinecraftServer server = Objects.requireNonNull(delegate.getServer());
        this.worldFolder = server.getServerDirectory().resolve(server.getWorldPath(LevelResource.ROOT));

        this.dimension = dimensionKey(delegate);
    }

    @Override
    public boolean persistWorldChanges() throws IOException {
        net.minecraft.server.level.ServerLevel world = delegate.get();
        if (world == null) return false;

        var taskResult = CompletableFuture.supplyAsync(() -> {
            try {
                world.save(null, true, false);
                return true;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, world.getServer());

        try {
            return taskResult.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        } catch (ExecutionException e) {
            Throwable t = e.getCause();
            if (t instanceof IOException) throw (IOException) t;
            if (t instanceof IllegalArgumentException) throw (IllegalArgumentException) t;
            throw new IOException(t);
        }
    }


    @Override
    public SurfaceSampler getSurfaceSampler() {
        net.minecraft.server.level.ServerLevel world = delegate.get();
        if (world == null) return SurfaceSampler.generatedChunks();
        return SurfaceSampler.activeGenerator((blockX, blockZ) -> sampleGenerator(world, blockX, blockZ));
    }


    /**
     * Keeps the preview adapter binary/source compatible across Mojang API eras:
     * the dimension id and generator height method were renamed between 1.18 and
     * current versions. Reflection is limited to these unstable seams; the rest
     * of the platform adapter remains strongly typed.
     */
    private static Key dimensionKey(net.minecraft.server.level.ServerLevel world) {
        try {
            Object dimension = world.dimension();
            Object id;
            try {
                id = dimension.getClass().getMethod("identifier").invoke(dimension);
            } catch (NoSuchMethodException ignored) {
                id = dimension.getClass().getMethod("location").invoke(dimension);
            }
            return new Key((String) id.getClass().getMethod("getNamespace").invoke(id),
                    (String) id.getClass().getMethod("getPath").invoke(id));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read dimension id", e);
        }
    }

    private static int sampleGenerator(net.minecraft.server.level.ServerLevel world, int blockX, int blockZ) {
        try {
            Object chunkSource = world.getChunkSource();
            Object generator = chunkSource.getClass().getMethod("getGenerator").invoke(chunkSource);
            for (String methodName : new String[] {"getFirstOccupiedHeight", "getBaseHeight"}) {
                for (var method : generator.getClass().getMethods()) {
                    if (!method.getName().equals(methodName) || method.getParameterCount() != 5) continue;
                    Object[] args = resolveHeightArguments(method.getParameterTypes(), world, chunkSource,
                            blockX, blockZ);
                    if (args == null) continue;
                    Object value = method.invoke(generator, args);
                    return ((Number) value).intValue();
                }
            }
            throw new NoSuchMethodException("No supported surface-height method");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot sample active generator", e);
        }
    }

    private static Object[] resolveHeightArguments(Class<?>[] types, Object world, Object chunkSource,
                                                   int blockX, int blockZ) {
        Object[] args = new Object[types.length];
        int intIndex = 0;
        for (int i = 0; i < types.length; i++) {
            Class<?> type = types[i];
            if (type == int.class) args[i] = intIndex++ == 0 ? blockX : blockZ;
            else if (type == Heightmap.Types.class) args[i] = Heightmap.Types.WORLD_SURFACE_WG;
            else if (type.isInstance(world)) args[i] = world;
            else {
                args[i] = findContext(type, world, chunkSource);
                if (args[i] == null) return null;
            }
        }
        return args;
    }

    private static Object findContext(Class<?> type, Object... owners) {
        for (Object owner : owners) {
            for (var method : owner.getClass().getMethods()) {
                if (method.getParameterCount() != 0 || !type.isAssignableFrom(method.getReturnType())) continue;
                try {
                    Object value = method.invoke(owner);
                    if (value != null) return value;
                } catch (ReflectiveOperationException ignored) {
                    // Try the next context accessor.
                }
            }
        }
        return null;
    }

    @Override
    public Path getWorldFolder() {
        return worldFolder;
    }

    @Override
    public Key getDimension() {
        return dimension;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        FabricWorld that = (FabricWorld) o;
        Object world = delegate.get();
        return world != null && world.equals(that.delegate.get());
    }

    @Override
    public int hashCode() {
        Object world = delegate.get();
        return world != null ? world.hashCode() : 0;
    }

}
