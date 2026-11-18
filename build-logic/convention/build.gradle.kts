plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.classgraph)
    compileOnly(libs.android.gradleApi)
    compileOnly(libs.kotlin.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "maipanel.android.application"
            implementationClass = "io.github.chinokou.maipanel.convention.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "maipanel.android.library"
            implementationClass = "io.github.chinokou.maipanel.convention.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "maipanel.android.compose"
            implementationClass = "io.github.chinokou.maipanel.convention.AndroidComposeConventionPlugin"
        }
        register("androidFeature") {
            id = "maipanel.android.feature"
            implementationClass = "io.github.chinokou.maipanel.convention.AndroidFeatureConventionPlugin"
        }
        register("hilt") {
            id = "maipanel.hilt"
            implementationClass = "io.github.chinokou.maipanel.convention.HiltConventionPlugin"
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
