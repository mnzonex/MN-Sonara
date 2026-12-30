import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

group = "com.mnzonex.sonara"
val desktopVersionFile = file("src/main/resources/desktop-version.properties")
val desktopVersion = desktopVersionFile.readLines()
    .firstOrNull { it.startsWith("version=") }
    ?.substringAfter("version=")
    ?.trim()
    ?.takeIf { it.isNotBlank() }
    ?: error("Missing version in desktop/src/main/resources/desktop-version.properties")
version = desktopVersion

kotlin {
    jvmToolchain(21)
}

sourceSets {
    main {
        // Same Phosphor icons as the Android app.
        resources.srcDir("../app/src/main/res/drawable")
        kotlin {
            // Compile platform-neutral Android source files directly.
            // This keeps one implementation of the catalogue, stream resolver and lyric parsing.
            srcDir("../app/src/main/java")
            include(
                "com/mnzonex/sonara/desktop/**/*.kt",
                "com/mnzonex/sonara/domain/model/**/*.kt",
                "com/mnzonex/sonara/source/api/MusicCatalogProvider.kt",
                "com/mnzonex/sonara/source/youtube/**/*.kt",
                "com/mnzonex/sonara/feature/player/lyrics/Lrc.kt",
                "com/mnzonex/sonara/feature/player/lyrics/LyricsSource.kt",
                "com/mnzonex/sonara/feature/player/lyrics/LyricsLanguageMatcher.kt",
                "com/mnzonex/sonara/feature/player/lyrics/Providers.kt"
            )
        }
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.newpipe.extractor)
    implementation(libs.vlcj)
    implementation(libs.jaudiotagger)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        // Quicker start: light JIT, simple GC, small initial heap.
        jvmArgs += listOf("-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xms64m")
        mainClass = "com.mnzonex.sonara.desktop.MainKt"
        nativeDistributions {
            includeAllModules = true
            targetFormats(TargetFormat.Exe)
            packageName = "MN Sonara"
            packageVersion = desktopVersion
            description = "MN Sonara desktop music player"
            vendor = "MN ZONEX Dev"
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            windows {
                iconFile.set(project.file("src/main/resources/branding/sonara.ico"))
                perUserInstall = true
                menu = true
                menuGroup = "MN Sonara"
                shortcut = true
                dirChooser = true
                upgradeUuid = "ba7d1c5b-f4ac-4c85-b99d-5ab8a9451970"
            }
        }
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}
