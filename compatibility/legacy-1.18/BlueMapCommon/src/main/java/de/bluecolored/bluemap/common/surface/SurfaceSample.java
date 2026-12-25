package de.bluecolored.bluemap.common.surface;

public final class SurfaceSample {
    public enum Status { GENERATED, PREVIEW, UNAVAILABLE }
    private final int x, z, height;
    private final Status status;
    private final String source;
    public SurfaceSample(int x, int z, int height, Status status, String source) { this.x=x; this.z=z; this.height=height; this.status=status; this.source=source; }
    public int x() { return x; }
    public int z() { return z; }
    public int height() { return height; }
    public Status status() { return status; }
    public String source() { return source; }
    public static SurfaceSample unavailable(int x, int z) { return new SurfaceSample(x, z, 0, Status.UNAVAILABLE, "none"); }
}
