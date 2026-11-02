plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.android.gradleApi)
    compileOnly(libs.kotlin.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "maipanel.android.application"
            implementationClass = "io.github.chinokou.maipanel.convention.AndroidApplicationConventionPlugin"
        }
        register("jvmLibrary") {
            id = "maipanel.jvm.library"
            implementationClass = "io.github.chinokou.maipanel.convention.JvmLibraryConventionPlugin"
        }
        register("jvmTool") {
            id = "maipanel.jvm.tool"
            implementationClass = "io.github.chinokou.maipanel.convention.JvmToolConventionPlugin"
        }
    }
}
