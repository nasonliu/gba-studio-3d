plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
}

allprojects {
    val externalBuildRoot = System.getenv("GBA_BUILD_DIR")
    if (!externalBuildRoot.isNullOrBlank()) {
        layout.buildDirectory.set(file("$externalBuildRoot/${project.name}"))
    }
}
