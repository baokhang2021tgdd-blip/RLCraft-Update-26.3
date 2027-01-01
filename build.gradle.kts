plugins {
    java
}

group = "dev.rlcraft"
version = "1.0.0"
description = "RLCraft - Extreme Survival for Paper 26.3"

val paperApiVersion = "26.3.build.278-stable"

repositories {
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
    mavenCentral()
}

dependencies {
    // Provided by the server at runtime; never shaded.
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")

    // Test-only: pure logic + SQLite migration tests. Not shipped in the plugin JAR.
    testImplementation("io.papermc.paper:paper-api:$paperApiVersion")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Same driver version that Paper 26.3 build 278 bundles (META-INF/libraries.list).
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
}

tasks.processResources {
    filteringCharset = "UTF-8"
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
    }
}

tasks.jar {
    archiveFileName.set("RLCraft-${project.version}.jar")
}
