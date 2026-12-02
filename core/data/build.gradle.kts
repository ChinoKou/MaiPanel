import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room3)
}

val configuredJavaVersion: Int =
    libs.versions.javaVersion
        .get()
        .toInt()

@OptIn(ExperimentalKotlinGradlePluginApi::class)
kotlin {
    explicitApi()
    jvmToolchain(configuredJavaVersion)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        freeCompilerArgs.add("-Xwarning-level=UNUSED_EXPRESSION:error")
    }

    applyDefaultHierarchyTemplate {
        common {
            group("jvmCommon") {
                withJvm()
                withCompilations { compilation ->
                    compilation.target.name == "android"
                }
            }
        }
    }

    android {
        namespace = "io.github.chinokou.maipanel.core.data"
        compileSdk {
            version =
                release(
                    libs.versions.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.compileSdkMinor
                            .get()
                            .toInt()
                }
        }
        minSdk =
            libs.versions.minSdk
                .get()
                .toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(configuredJavaVersion.toString()))
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(configuredJavaVersion.toString()))
        }
    }

    sourceSets.named("jvmCommonMain") {
        dependencies {
            // BackendProfile 与 ProfileStore 的公开签名含 ServerEndpoint、TrustPolicy 与 Secret。
            api(project(":core:common"))
            api(project(":core:network"))
            implementation(libs.androidx.room3.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
    }

    sourceSets.named("jvmTest") {
        dependencies {
            implementation(project(":core:testing"))
            implementation(libs.androidx.room3.testing)
            implementation(libs.kotlin.test)
            implementation(libs.junit)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.androidx.room3.compiler)
    add("kspJvm", libs.androidx.room3.compiler)
}

val testLauncher =
    javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.current())
    }

tasks.withType<Test>().configureEach {
    useJUnit()
    javaLauncher.set(testLauncher)
    if (JavaLanguageVersion.current().asInt() >= 24) {
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }
}

tasks.register("lintDebug") {
    group = "verification"
    dependsOn("lintAndroidMain")
}

tasks.register("pureJvmTest") {
    group = "verification"
    description = "运行 JVM 单元测试（Room 3 + BundledSQLiteDriver）"
    dependsOn("jvmTest")
}

tasks.register("testDebugUnitTest") {
    group = "verification"
    dependsOn("jvmTest")
}
