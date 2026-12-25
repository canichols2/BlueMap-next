plugins {
    id("fabric-loom") version "1.3.9"
    java
}

val repo = rootProject.projectDir.parentFile.parentFile
version = "compatibility"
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

dependencies {
    minecraft("com.mojang:minecraft:1.18.2")
    mappings("net.fabricmc:yarn:1.18.2+build.4:v2")
    modImplementation("net.fabricmc:fabric-loader:0.14.24")
    modImplementation("net.fabricmc.fabric-api:fabric-api:0.77.0+1.18.2")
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
