package de.bluecolored.bluemap.common.surface;

import de.bluecolored.bluemap.core.world.Chunk;
import de.bluecolored.bluemap.core.world.World;

public interface SurfaceSampler {
    SurfaceSample sample(World world, int blockX, int blockZ);
    static SurfaceSampler activeGenerator(SurfaceGenerator generator) {
        SurfaceSampler generated = generatedChunks();
        return (world, x, z) -> {
            SurfaceSample existing = generated.sample(world, x, z);
            if (existing.status() == SurfaceSample.Status.GENERATED) return existing;
            try { return new SurfaceSample(x, z, generator.getSurfaceY(x, z), SurfaceSample.Status.PREVIEW, "active-generator"); }
            catch (Exception ignored) { return SurfaceSample.unavailable(x, z); }
        };
    }
    static SurfaceSampler generatedChunks() {
        return (world, x, z) -> {
            Chunk chunk = world.getChunk(Math.floorDiv(x, 16), Math.floorDiv(z, 16));
            if (!chunk.isGenerated() || !chunk.hasWorldSurfaceHeights()) return SurfaceSample.unavailable(x, z);
            return new SurfaceSample(x, z, chunk.getWorldSurfaceY(Math.floorMod(x, 16), Math.floorMod(z, 16)), SurfaceSample.Status.GENERATED, "loaded-chunk");
        };
    }
}
