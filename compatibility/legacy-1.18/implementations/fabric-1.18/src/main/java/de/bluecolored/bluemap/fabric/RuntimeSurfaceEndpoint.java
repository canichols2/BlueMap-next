package de.bluecolored.bluemap.fabric;

import de.bluecolored.bluemap.common.web.http.HttpRequest;
import de.bluecolored.bluemap.common.web.http.HttpRequestHandler;
import de.bluecolored.bluemap.common.web.http.HttpResponse;
import de.bluecolored.bluemap.common.web.http.HttpStatusCode;
import de.bluecolored.bluemap.common.web.http.HttpServer;

import java.net.InetSocketAddress;

/** Minimal e2e surface endpoint backed by the live 1.18.2 server generator. */
final class RuntimeSurfaceEndpoint implements HttpRequestHandler {
    private final net.minecraft.server.world.ServerWorld world;

    private RuntimeSurfaceEndpoint(net.minecraft.server.world.ServerWorld world) { this.world = world; }

    static HttpServer start(net.minecraft.server.world.ServerWorld world, int port) throws Exception {
        HttpServer server = new HttpServer(new RuntimeSurfaceEndpoint(world));
        server.bind(new InetSocketAddress("127.0.0.1", port));
        server.start();
        return server;
    }

    @Override
    public HttpResponse handle(HttpRequest request) {
        String path = request.getPath();
        if (path.endsWith("/capabilities.json")) return json("{\"version\":1,\"tileBlocks\":256,\"sampleStep\":16,\"statuses\":[\"generated\",\"preview\",\"unavailable\"]}");
        if (!path.endsWith("/surface/tiles/0/0.json")) return new HttpResponse(HttpStatusCode.NOT_FOUND);
        StringBuilder body = new StringBuilder(14000).append("{\"tileX\":0,\"tileZ\":0,\"step\":16,\"samples\":[");
        boolean first = true;
        for (int z = 0; z < 256; z += 16) for (int x = 0; x < 256; x += 16) {
            if (!first) body.append(','); first = false;
            int height; String status; String source;
            try {
                height = FabricWorld.smokeSampleGenerator(world, x, z);
                boolean loaded = isChunkLoaded(x >> 4, z >> 4);
                status = loaded ? "generated" : "preview";
                source = loaded ? "loaded-chunk" : "active-generator";
            } catch (Exception error) { height = 0; status = "unavailable"; source = "generator-failure"; }
            body.append("{\"x\":").append(x).append(",\"z\":").append(z).append(",\"height\":").append(height)
                    .append(",\"status\":\"").append(status).append("\",\"source\":\"").append(source).append("\"}");
        }
        return json(body.append("]}").toString());
    }

    private boolean isChunkLoaded(int chunkX, int chunkZ) {
        try {
            Object manager = world.getChunkManager();
            Object result = manager.getClass().getMethod("isChunkLoaded", int.class, int.class).invoke(manager, chunkX, chunkZ);
            return Boolean.TRUE.equals(result);
        } catch (Exception ignored) { return false; }
    }

    private static HttpResponse json(String body) {
        HttpResponse response = new HttpResponse(HttpStatusCode.OK);
        response.addHeader("Content-Type", "application/json");
        response.addHeader("Cache-Control", "no-store");
        response.setData(body);
        return response;
    }
}
