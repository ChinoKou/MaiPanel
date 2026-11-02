plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "maipanel.android.application"
            implementationClass = "io.github.chinokou.maipanel.convention.AndroidApplicationConventionPlugin"
        }
    }
}
