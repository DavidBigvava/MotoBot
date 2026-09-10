import java.io.File

plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

// Keep Gradle outputs off OneDrive — it turns files into placeholders and breaks incremental builds.
val localBuildRoot = File(System.getProperty("user.home"), ".ridevolume-build")
layout.buildDirectory.set(File(localBuildRoot, "root"))
subprojects {
    layout.buildDirectory.set(File(localBuildRoot, name))
}
