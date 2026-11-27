import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

val nativeSource = rootProject.layout.projectDirectory.dir("memory/sqlite-native/native")
val nativeHost = layout.buildDirectory.dir("native/host")
val hostLibraryName = System.mapLibraryName("kataribe_memory")
val buildHostSqlite by tasks.registering(Exec::class) {
    inputs.dir(nativeSource)
    outputs.file(nativeHost.map { it.file(hostLibraryName) })
    commandLine(
        "python3",
        nativeSource.file("build_native.py").asFile,
        "--target",
        "host",
        "--output",
        nativeHost.get().asFile,
    )
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        val output = layout.buildDirectory.dir("native/" + target.name)
        val buildNative =
            tasks.register<Exec>("buildSqlite" + target.name.replaceFirstChar { it.uppercase() }) {
                inputs.dir(nativeSource)
                outputs.file(output.map { it.file("libkataribe_memory.a") })
                commandLine(
                    "python3",
                    nativeSource.file("build_native.py").asFile,
                    "--target",
                    target.name,
                    "--output",
                    output.get().asFile,
                )
            }
        target.compilations.getByName("main").cinterops.create("memorySqlite") {
            definitionFile.set(project.file("src/nativeInterop/cinterop/memorySqlite.def"))
            includeDirs(nativeSource.asFile)
            extraOpts("-libraryPath", output.get().asFile.absolutePath)
        }
        tasks
            .matching { it.name == "cinteropMemorySqlite" + target.name.replaceFirstChar { it.uppercase() } }
            .configureEach { dependsOn(buildNative) }
    }
    androidLibrary {
        namespace = "dev.picon.mobile.ondevice.kataribenano.memory.runtime"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
        withHostTest { isIncludeAndroidResources = true }
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.memory.api)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.litertlm.android)
            implementation(projects.memory.sqliteNative)
        }
        commonTest.dependencies { implementation(libs.kotlin.test) }
        getByName("androidHostTest").dependencies {
            implementation(projects.memory.impl)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(buildHostSqlite)
    inputs
        .file(nativeHost.map { it.file(hostLibraryName) })
        .withPropertyName("memorySqliteLibrary")
        .withPathSensitivity(PathSensitivity.NONE)
    systemProperty(
        "kataribe.memory.library",
        nativeHost
            .get()
            .file(hostLibraryName)
            .asFile.absolutePath,
    )
}
