plugins {
    java
    id("org.jetbrains.intellij.platform") version "2.7.1"
}

group = "youngzz1k.codex"
version = "0.5.4"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        create("IU", "2025.3")
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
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
