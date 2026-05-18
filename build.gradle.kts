plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.16.0"
}

group = "com.devpassa"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdea("2026.1.1")
        pluginVerifier()
        zipSigner()
    }

    implementation("com.cronutils:cron-utils:9.2.0")
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
    options.encoding = "UTF-8"
}

intellijPlatform {
    instrumentCode.set(false)
    buildSearchableOptions.set(false)

    pluginConfiguration {
        id = "com.devpassa.intellij"
        name = "Dev Passa (Dev Buddy)"

        description = """
            A compact IntelliJ IDEA developer toolbox for screenshots, JSON formatting,
            JWT encoding and decoding, and timestamp conversion.
        """.trimIndent()

        changeNotes = """
            Initial IntelliJ IDEA plugin version with Screenshot, JSON, JWT, and Timestamp tools.
        """.trimIndent()

        ideaVersion {
            sinceBuild = "261"
        }
    }
}
