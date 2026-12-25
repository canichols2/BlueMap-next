package de.bluecolored.bluemap.common.surface;

@FunctionalInterface
public interface SurfaceGenerator {
    int getSurfaceY(int blockX, int blockZ) throws Exception;
}
