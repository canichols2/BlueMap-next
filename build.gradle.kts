// adding this helps intellij with resolving repositories to be able to download library docs and sources
plugins {
    bluemap.base
}


// Prints the compatibility contract without silently publishing unsupported jars.
tasks.register("versionMatrix") {
    group = "verification"
    description = "Print the Minecraft/loader compatibility matrix."
    doLast {
        println(file("gradle/minecraft-version-matrix.json").readText())
    }
}


// Isolated loader-era builds use their own Gradle/plugin versions and Java 17 toolchain.
tasks.register("compatibility1182") {
    group = "verification"
    description = "Compile the isolated Fabric and Forge 1.18.2 compatibility builds."
    doLast {
        listOf("fabric-1.18.2", "forge-1.18.2").forEach { profile ->
            val directory = rootDir.resolve("compatibility/$profile")
            val process = ProcessBuilder(
                "${directory}/gradlew", "compileJava", "--no-daemon"
            ).directory(directory).inheritIO().apply {
                environment()["JAVA_HOME"] = "/usr/lib/jvm/temurin-17-jdk"
            }.start()
            check(process.waitFor() == 0) { "$profile compatibility build failed" }
        }
    }
}


tasks.register("runtimeSmoke1182") {
    group = "verification"
    description = "Run dedicated Fabric and Forge 1.18.2 generator/no-write smoke tests."
    doLast {
        listOf("fabric-1.18.2", "forge-1.18.2").forEach { profile ->
            val directory = rootDir.resolve("compatibility/$profile")
            val report = directory.resolve("run/build/smoke-report.json")
            report.delete()
            val process = ProcessBuilder("${directory}/gradlew", "runServer", "--no-daemon")
                .directory(directory).inheritIO().apply {
                    environment()["JAVA_HOME"] = "/usr/lib/jvm/temurin-17-jdk"
                    environment()["BLUEMAP_SMOKE_TEST"] = "true"
                }.start()
            val exitCode = process.waitFor()
            check(report.isFile && report.readText().contains("\"status\":\"passed\"")) {
                "$profile runtime smoke test failed (exit=$exitCode)"
            }
            println("$profile runtime smoke report: ${report.readText()}")
        }
    }
}
