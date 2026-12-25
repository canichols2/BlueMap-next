package de.bluecolored.bluemap.fabric;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntSupplier;
import java.util.stream.Collectors;

final class RuntimeSmoke {
    private RuntimeSmoke() {}

    static void run(Path worldRoot, IntSupplier sampler) {
        Path report = Path.of("build", "smoke-report.json");
        try {
            Map<String, String> before = snapshot(worldRoot.resolve("region"));
            int height = sampler.getAsInt();
            Map<String, String> after = snapshot(worldRoot.resolve("region"));
            boolean unchanged = before.equals(after);
            String body = "{\"status\":\"" + (unchanged ? "passed" : "failed")
                    + "\",\"generatorSample\":true,\"height\":" + height
                    + ",\"regionFilesUnchanged\":" + unchanged + "}";
            Files.createDirectories(report.getParent());
            Files.writeString(report, body, StandardCharsets.UTF_8);
            if (!unchanged) throw new IllegalStateException("preview sampling changed region files");
        } catch (Exception e) {
            try {
                Files.createDirectories(report.getParent());
                Files.writeString(report, "{\"status\":\"failed\",\"error\":\"" + escape(e.toString()) + "}" , StandardCharsets.UTF_8);
            } catch (IOException ignored) {}
            throw new RuntimeException("BlueMap runtime smoke test failed", e);
        }
    }

    private static Map<String, String> snapshot(Path directory) throws Exception {
        if (!Files.exists(directory)) return Map.of();
        try (var files = Files.walk(directory)) {
            return files.filter(Files::isRegularFile).collect(Collectors.toMap(
                    path -> directory.relativize(path).toString(), RuntimeSmoke::sha256,
                    (left, right) -> left, TreeMap::new));
        }
    }

    private static String sha256(Path path) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path));
            StringBuilder result = new StringBuilder();
            for (byte value : digest) result.append(String.format("%02x", value));
            return result.toString();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
