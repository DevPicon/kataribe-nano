import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    alias(libs.plugins.androidLibrary)
}

abstract class BuildMemorySqlite : DefaultTask() {
    @get:InputDirectory
    abstract val sourceDirectory: DirectoryProperty

    @get:Input
    abstract val ndkPath: Property<String>

    @get:OutputDirectory
    abstract val jniDirectory: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun build() {
        execOperations.exec {
            commandLine(
                "python3",
                sourceDirectory.file("build_native.py").get().asFile,
                "--target",
                "android",
                "--output",
                jniDirectory.get().asFile.parentFile,
                "--ndk",
                ndkPath.get(),
            )
        }
    }
}

val buildSqlite by tasks.registering(BuildMemorySqlite::class) {
    sourceDirectory.set(layout.projectDirectory.dir("native"))
    jniDirectory.set(layout.buildDirectory.dir("native/jniLibs"))
    val sdk =
        System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
            ?: System.getProperty("user.home") + "/Library/Android/sdk"
    ndkPath.set(sdk + "/ndk/29.0.14206865")
}

android {
    namespace = "dev.picon.mobile.ondevice.kataribenano.memory.sqlite"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()
    defaultConfig {
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
    }
}
androidComponents.onVariants { variant ->
    variant.sources.jniLibs?.addGeneratedSourceDirectory(buildSqlite) { it.jniDirectory }
}
