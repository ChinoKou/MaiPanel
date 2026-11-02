plugins {
    id("maipanel.jvm.library")
}

dependencies {
    // 每个 Api 方法与 Parser 的公开签名含 ApiResult。
    api(project(":core:common"))
    // 请求体 DTO 以 Secret 为字段类型。
    api(project(":core:security"))
    // Retrofit 注解写在公开接口的方法上，属于公开 API 的一部分。
    api(libs.retrofit)
    // @Serializable DTO 生成的序列化器出现在公开签名中；约定插件已用 implementation 引入同一构件。
    api(libs.kotlinx.serialization.json)
    testImplementation(project(":core:testing"))
}
