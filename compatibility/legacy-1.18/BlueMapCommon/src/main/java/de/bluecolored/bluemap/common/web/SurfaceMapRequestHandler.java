package de.bluecolored.bluemap.common.web;

import de.bluecolored.bluemap.common.surface.SurfaceSample;
import de.bluecolored.bluemap.common.surface.SurfaceSampler;
import de.bluecolored.bluemap.common.web.http.HttpRequest;
import de.bluecolored.bluemap.common.web.http.HttpRequestHandler;
import de.bluecolored.bluemap.common.web.http.HttpResponse;
import de.bluecolored.bluemap.common.web.http.HttpStatusCode;
import de.bluecolored.bluemap.core.world.World;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SurfaceMapRequestHandler implements HttpRequestHandler {
    private static final Pattern TILE = Pattern.compile("tiles/(-?\\d+)/(-?\\d+)\\.json");
    private final World world;
    private final SurfaceSampler sampler;

    public SurfaceMapRequestHandler(World world, SurfaceSampler sampler) { this.world = world; this.sampler = sampler; }

    @Override public HttpResponse handle(HttpRequest request) {
        String path = request.getPath();
        if ("capabilities.json".equals(path)) return json("{\"version\":1,\"tileBlocks\":256,\"sampleStep\":16,\"statuses\":[\"generated\",\"preview\",\"unavailable\"]}");
        Matcher matcher = TILE.matcher(path);
        if (!matcher.matches()) return new HttpResponse(HttpStatusCode.NOT_FOUND);
        try {
            int tileX = Integer.parseInt(matcher.group(1));
            int tileZ = Integer.parseInt(matcher.group(2));
            StringBuilder body = new StringBuilder(4096).append("{\"tileX\":").append(tileX).append(",\"tileZ\":").append(tileZ).append(",\"step\":16,\"samples\":[");
            boolean first = true;
            for (int z = 0; z < 256; z += 16) for (int x = 0; x < 256; x += 16) {
                SurfaceSample sample = sampler.sample(world, tileX * 256 + x, tileZ * 256 + z);
                if (!first) body.append(','); first = false;
                body.append("{\"x\":").append(sample.x()).append(",\"z\":").append(sample.z()).append(",\"height\":").append(sample.height()).append(",\"status\":\"").append(sample.status().name().toLowerCase()).append("\",\"source\":\"").append(sample.source()).append("\"}");
            }
            return json(body.append("]}").toString());
        } catch (NumberFormatException e) { return new HttpResponse(HttpStatusCode.BAD_REQUEST); }
    }

    private static HttpResponse json(String body) {
        HttpResponse response = new HttpResponse(HttpStatusCode.OK);
        response.addHeader("Content-Type", "application/json");
        response.addHeader("Cache-Control", "public, max-age=5");
        response.setData(body);
        return response;
    }
}
