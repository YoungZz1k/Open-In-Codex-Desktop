plugins {
    java
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "youngzz1k.codex"
version = "0.6.1"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

val localIde = providers.gradleProperty("localIde")

dependencies {
    intellijPlatform {
        if (localIde.isPresent) local(localIde.get()) else create("IU", "2025.3")
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(if (localIde.isPresent) JavaVersion.current().majorVersion.toInt() else 21)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
    options.encoding = "UTF-8"
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "253"
            untilBuild = provider { null }
        }
    }
}

tasks.withType<AbstractArchiveTask>().configureEach {
    archiveBaseName.set("Open-In-Codex-Desktop")
}

tasks {
    buildSearchableOptions {
        enabled = false
    }
}
