plugins {
    id("fabric-loom") version "1.3.9"
    id("com.github.johnrengelman.shadow") version "7.1.2"
    java
}

val repo = rootProject.projectDir.parentFile.parentFile
version = "1.0.0"
group = "de.bluecolored.bluemap"

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://repo.bluecolored.de/releases")
    maven("https://jitpack.io")
}

loom {
    splitEnvironmentSourceSets()
}

val shadowInclude = configurations.create("shadowInclude")
configurations.named("implementation") { extendsFrom(shadowInclude) }

dependencies {
    minecraft("com.mojang:minecraft:1.18.2")
    mappings("net.fabricmc:yarn:1.18.2+build.4:v2")
    modImplementation("net.fabricmc:fabric-loader:0.14.24")
    modImplementation("net.fabricmc.fabric-api:fabric-api:0.77.0+1.18.2")
    shadowInclude("com.flowpowered:flow-math:1.0.3")
    shadowInclude("com.google.code.gson:gson:2.8.9")
    shadowInclude("io.airlift:aircompressor:0.24")
    shadowInclude("com.github.ben-manes.caffeine:caffeine:3.1.8")
    shadowInclude("org.apache.commons:commons-dbcp2:2.9.0")
    shadowInclude("org.spongepowered:configurate-hocon:4.1.2")
    shadowInclude("org.spongepowered:configurate-gson:4.1.2")
    shadowInclude("org.lz4:lz4-java:1.8.0")
    shadowInclude("de.bluecolored.bluenbt:BlueNBT:2.3.0")
    shadowInclude("com.github.Querz:NBT:4.0")
    implementation("org.jetbrains:annotations:26.1.0")
    implementation("com.mojang:brigadier:1.0.17")
    compileOnly("org.projectlombok:lombok:1.18.30")
    annotationProcessor("org.projectlombok:lombok:1.18.30")
}

sourceSets.main {
    java.srcDirs(
        repo.resolve("compatibility/legacy-1.18/BlueMapAPI/src/main/java"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCore/src/main/java"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCommon/src/main/java"),
        repo.resolve("compatibility/legacy-1.18/implementations/fabric-1.18/src/main/java"),
    )
    resources.srcDirs(
        repo.resolve("compatibility/legacy-1.18/BlueMapAPI/src/main/resources"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCore/src/main/resources"),
        repo.resolve("compatibility/legacy-1.18/BlueMapCommon/src/main/resources"),
        repo.resolve("compatibility/legacy-1.18/implementations/fabric-1.18/src/main/resources"),
    )
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(17))

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
    options.encoding = "UTF-8"
}

tasks.named("compileJava") {
    doLast { println("Fabric 1.18.2 compatibility source set compiled") }
}

val buildNumber = System.getenv("GITHUB_RUN_NUMBER") ?: "dev"

// Bundle and relocate the non-Minecraft dependencies so the jar is self-contained.
tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    configurations = listOf(shadowInclude)
    archiveClassifier.set("shadow")
    relocate("com.github.benmanes.caffeine", "de.bluecolored.shadow.caffeine")
    relocate("com.google.gson", "de.bluecolored.shadow.gson")
    relocate("org.apache.commons.logging", "de.bluecolored.shadow.commons.logging")
    relocate("de.bluecolored.bluenbt", "de.bluecolored.shadow.bluenbt")
    relocate("org.spongepowered.configurate", "de.bluecolored.shadow.configurate")
    relocate("io.airlift", "de.bluecolored.shadow.airlift")
    relocate("net.jpountz", "de.bluecolored.shadow.jpountz")
}

// Remap the shadowed jar (yarn -> intermediary) so it runs on a production
// Fabric loader; the remapped jar is the shippable artifact.
tasks.named("remapJar", net.fabricmc.loom.task.RemapJarTask::class) {
    dependsOn("shadowJar")
    input.set(tasks.named<Jar>("shadowJar").get().archiveFile)
    archiveFileName.set("BlueMap-${project.version}-fabric-1.18.2-${buildNumber}.jar")
}

tasks.named("build") { dependsOn("remapJar") }
