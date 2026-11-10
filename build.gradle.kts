plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "dev.xpchurch"
version = "1.0.0"

// The server runs Paper 26.3 build 211 (Justice, 2026-10-22 logs). Compile against that build
// so we can't accidentally use API added after it.
val paperApi = "26.3.build.211-stable"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.opencollab.dev/main/") // Floodgate API + Cumulus forms
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApi")
    // Soft dependency. Only classes under ui/bedrock touch it, and they're loaded only when
    // Floodgate is enabled (see BedrockSupport).
    compileOnly("org.geysermc.floodgate:api:2.2.5-SNAPSHOT")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("io.papermc.paper:paper-api:$paperApi")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.120.0")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-processing", "-Xlint:-serial"))
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.runServer {
    minecraftVersion("26.3")
}
