plugins {
    `java-library`
    `maven-publish`
}

group = "me.cedricrev.mseries"
// Manual CI runs pass -PdevBuild=<short-sha> to get a <version>-dev+<sha> test build.
version = "1.8.0" + (findProperty("devBuild")?.let { "-dev+$it" } ?: "")

repositories {
    mavenCentral()
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://hub.spigotmc.org/nexus/content/repositories/public/")
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://libraries.minecraft.net/")
    maven("https://repo.opencollab.dev/main/")
    maven("https://repo.codemc.org/repository/maven-public/") {
        content { includeGroup("net.milkbowl.vault") }
    }
    maven("https://repo.codemc.io/repository/maven-releases/") {
        content { includeGroup("com.github.retrooper") }
    }
    maven("https://jitpack.io") {
        content { includeGroup("com.github.GriefPrevention") }
    }
    maven("https://nexus.scarsz.me/content/groups/public/") {
        content { includeGroup("com.discordsrv") }
    }
}

java {
    // JDK 25 is only needed to read the Paper 26.x API class files; bytecode stays Java 21.
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    withSourcesJar()
}

// Two source sets enforce the "Spigot first" rule at compile time:
// - main only sees the Spigot API, so it cannot touch Paper or Folia classes.
// - paper sees the Paper API and is only loaded reflectively when Paper's command API exists.
// Both use the same packages so the Paper classes can stay package-private.
val paper: SourceSet = sourceSets.create("paper") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

// Minecraft 26.4 removed ArgumentTypeInfos, which cloud-bukkit 2.0.1 needs. src/cloud holds the files
// changed by the unmerged upstream fix (Incendo/cloud-minecraft pull request 177). The jar ships
// cloud-bukkit with those classes replaced, and the original is excluded from what plugins receive.
// Delete all of this once Cloud releases 26.4 support.
val cloudBukkit: Configuration by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

val cloud: SourceSet = sourceSets.create("cloud")

val replacedCloudClasses = file("src/cloud/java").let { root ->
    root.walk().filter { it.extension == "java" }.flatMap {
        val name = it.relativeTo(root).invariantSeparatorsPath.removeSuffix(".java")
        listOf("$name.class", "$name\$*.class")
    }.toList()
}

configurations.named(paper.compileOnlyConfigurationName) {
    extendsFrom(configurations.api.get())
}

// Paper 26.x publishes its API as Java 25 only, so this classpath must accept Java 25 variants.
configurations.named(paper.compileClasspathConfigurationName) {
    attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
}

dependencies {
    compileOnly(libs.spigot.api)
    compileOnly(libs.brigadier)
    compileOnly(libs.floodgate.api)
    compileOnly(libs.geyser.api)
    compileOnly(libs.cumulus)
    compileOnly(libs.vault.unlocked.api) { isTransitive = false }
    compileOnly(libs.griefprevention) { isTransitive = false }
    compileOnly(libs.discordsrv) { isTransitive = false }
    compileOnly(libs.packetevents.api) { isTransitive = false }

    // Exposed to plugins, which shade and relocate them together with core.
    api(libs.cloud.core)
    api(libs.cloud.annotations)
    api(libs.cloud.paper) {
        exclude(group = "org.incendo", module = "cloud-bukkit")
    }
    // Normally comes with cloud-bukkit, which is bundled in this jar instead.
    api(libs.cloud.brigadier)
    api(libs.adventure.api)
    api(libs.adventure.minimessage)
    api(libs.adventure.legacy)
    api(libs.adventure.plain)
    api(libs.adventure.gson)
    api(libs.adventure.platform.bukkit)
    api(libs.hikari)

    cloudBukkit(libs.cloud.bukkit)
    compileOnly(libs.cloud.bukkit) { isTransitive = false }
    "paperCompileOnly"(libs.cloud.bukkit) { isTransitive = false }
    "cloudCompileOnly"(libs.cloud.bukkit) { isTransitive = false }
    "cloudCompileOnly"(libs.cloud.core)
    "cloudCompileOnly"(libs.cloud.brigadier)
    "cloudCompileOnly"(libs.spigot.api)
    "cloudCompileOnly"(libs.brigadier)

    // Tests run the storage layer against a real SQLite file.
    testImplementation(libs.spigot.api)
    testImplementation(libs.brigadier)
    testImplementation(cloud.output)
    testImplementation(libs.cloud.bukkit) { isTransitive = false }
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
    testRuntimeOnly(libs.sqlite.jdbc)

    "paperCompileOnly"(libs.paper.api)
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    duplicatesStrategy = DuplicatesStrategy.FAIL
    from(paper.output)
    from(cloud.output)
    from(cloudBukkit.elements.map { jars -> jars.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF")
        exclude(replacedCloudClasses)
    }
}

tasks.named<Jar>("sourcesJar") {
    from(paper.allSource)
    from(cloud.allSource)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "mseries-core"
            from(components["java"])
        }
    }
}
