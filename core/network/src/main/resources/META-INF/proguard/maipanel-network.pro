# ApiResultCallAdapterFactory 反射读取 suspend 返回值内的 ApiResult<T>。
# R8 full mode 需要精确保留这个容器的泛型声明，才能继续取得实际 DTO 类型。
-keep,allowoptimization,allowobfuscation,allowshrinking interface io.github.chinokou.maipanel.core.common.result.ApiResult
