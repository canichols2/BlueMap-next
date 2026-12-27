plugins {
    id("net.minecraftforge.gradle") version "5.1.+"
    id("com.github.johnrengelman.shadow") version "7.1.2"
    java
}

val repo = rootProject.projectDir.parentFile.parentFile
version = "1.0.0"
group = "de.bluecolored.bluemap"

repositories {
    mavenCentral()
    maven("https://maven.minecraftforge.net")
    maven("https://repo.bluecolored.de/releases")
    maven("https://jitpack.io")
}

minecraft {
    mappings("official", "1.18.2")
    runs {
        create("server") {
            workingDirectory(project.file("run"))
            property("forge.logging.console.level", "info")
            mods {
                create("bluemap") {
                    source(sourceSets.main.get())
                }
            }
        }
    }
}

val shadowInclude = configurations.create("shadowInclude")
configurations.named("implementation") { extendsFrom(shadowInclude) }

dependencies {
    minecraft("net.minecraftforge:forge:1.18.2-40.2.17")
    minecraftLibrary("com.github.ben-manes.caffeine:caffeine:3.1.8")
    minecraftLibrary("org.spongepowered:configurate-hocon:4.1.2")
    minecraftLibrary("org.spongepowered:configurate-gson:4.1.2")
    minecraftLibrary("de.bluecolored.bluenbt:BlueNBT:2.3.0")
    minecraftLibrary("com.github.Querz:NBT:4.0")
    minecraftLibrary("com.flowpowered:flow-math:1.0.3")
    minecraftLibrary("io.airlift:aircompressor:0.24")
    minecraftLibrary("org.apache.commons:commons-dbcp2:2.9.0")
    minecraftLibrary("org.lz4:lz4-java:1.8.0")
    implementation("com.flowpowered:flow-math:1.0.3")
    implementation("com.google.code.gson:gson:2.8.9")
    implementation("org.jetbrains:annotations:26.1.0")
    implementation("io.airlift:aircompressor:0.24")
    implementation("com.github.ben-manes.caffeine:caffeine:3.1.8")
    implementation("org.apache.commons:commons-dbcp2:2.9.0")
    implementation("org.spongepowered:configurate-hocon:4.1.2")
    implementation("org.spongepowered:configurate-gson:4.1.2")
    implementation("org.lz4:lz4-java:1.8.0")
    implementation("de.bluecolored.bluenbt:BlueNBT:2.3.0")
    implementation("com.github.Querz:NBT:4.0")
    implementation("com.mojang:brigadier:1.0.17")
    shadowInclude("com.flowpowered:flow-math:1.0.3")
    shadowInclude("com.github.ben-manes.caffeine:caffeine:3.1.8")
    shadowInclude("io.airlift:aircompressor:0.24")
    shadowInclude("org.apache.commons:commons-dbcp2:2.9.0")
    shadowInclude("org.spongepowered:configurate-hocon:4.1.2")
    shadowInclude("org.spongepowered:configurate-gson:4.1.2")
    shadowInclude("org.lz4:lz4-java:1.8.0")
    shadowInclude("de.bluecolored.bluenbt:BlueNBT:2.3.0")
    shadowInclude("com.github.Querz:NBT:4.0")
    compileOnly("org.projectlombok:lombok:1.18.30")
    annotationProcessor("org.projectlombok:lombok:1.18.30")
}

sourceSets.main {
    java.srcDirs(
        repo.resolve("compatibility/legacy-1.18/BlueMapAPI/src/main/java"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCore/src/main/java"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCommon/src/main/java"),
        repo.resolve("compatibility/legacy-1.18/implementations/forge-1.18.1/src/main/java"),
    )
    resources.srcDirs(
        repo.resolve("compatibility/legacy-1.18/BlueMapAPI/src/main/resources"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCore/src/main/resources"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCommon/src/main/resources"),
        repo.resolve("compatibility/legacy-1.18/implementations/forge-1.18.1/src/main/resources"),
    )
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(17))

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
    options.encoding = "UTF-8"
}

tasks.named("compileJava") {
    doLast { println("Forge 1.18.2 compatibility source set compiled") }
}


tasks.processResources {
    filesMatching("META-INF/mods.toml") {
        expand(mapOf("version" to project.version.toString()))
    }
}


val buildNumber = System.getenv("GITHUB_RUN_NUMBER") ?: "dev"
tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    configurations = listOf(shadowInclude)
    archiveFileName.set("BlueMap-${project.version}-forge-1.18.2-${buildNumber}.jar")
    // Forge 1.18.2 places Gson on the module path; relocate the bundled copy.
    relocate("com.github.benmanes.caffeine", "de.bluecolored.shadow.caffeine")
    relocate("com.google.gson", "de.bluecolored.shadow.gson")
    relocate("org.apache.commons.logging", "de.bluecolored.shadow.commons.logging")
    relocate("de.bluecolored.bluenbt", "de.bluecolored.shadow.bluenbt")
    relocate("org.spongepowered.configurate", "de.bluecolored.shadow.configurate")
    relocate("io.airlift", "de.bluecolored.shadow.airlift")
    relocate("net.jpountz", "de.bluecolored.shadow.jpountz")
}

// Reobfuscate the shadowed jar (official -> SRG names) so it runs on a production
// Forge 1.18.2 server (production runtime exposes SRG names, not Mojang names).
@Suppress("UNCHECKED_CAST")
val reobfContainer = extensions.getByName("reobf")
        as org.gradle.api.NamedDomainObjectContainer<Any>
reobfContainer.create("shadowJar")

// The reobfuscated shadow-jar is the shippable artifact; copy it over the numbered
// jar name in build/libs so only the production-ready jar is published.
val releaseJar = tasks.register<Copy>("releaseJar") {
    group = "release"
    dependsOn("reobfShadowJar")
    from(layout.buildDirectory.file("reobfShadowJar/output.jar"))
    into(layout.buildDirectory.dir("libs"))
    rename { "BlueMap-${project.version}-forge-1.18.2-${buildNumber}.jar" }
}

tasks.named("build") { dependsOn(releaseJar) }
