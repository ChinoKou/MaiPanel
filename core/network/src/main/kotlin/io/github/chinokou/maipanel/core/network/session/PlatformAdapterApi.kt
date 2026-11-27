package io.github.chinokou.maipanel.core.network.session

import okhttp3.Call

/**
 * 标记仅供 `app/platform` 平台适配层使用的底层网络出口（docs/ARCHITECTURE.md §12）。
 *
 * 业务模块与共享界面不得引用此注解或相关成员，架构测试会拒绝在 `core/network` 与 `app/platform` 之外出现。
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.ERROR,
    message = "仅限 app/platform 平台适配层复用会话 OkHttp 能力",
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
public annotation class PlatformAdapterApi

/** 内部能力接口，由 [BackendSessionImpl] 实现，避免破坏测试替身对 [BackendSession] 的直接实现。 */
internal interface PlatformCallFactoryOwner {
    fun callFactoryForPlatform(): Call.Factory
}

/**
 * 返回当前会话共用的 OkHttp [Call.Factory]，继承会话的 Cookie、同源检查、证书固定与代理策略。
 *
 * 仅供 `app/platform/image` 构建按会话鉴权的图片加载器使用（docs/ARCHITECTURE.md §12 第 1 条）。
 */
@PlatformAdapterApi
public fun BackendSession.platformCallFactory(): Call.Factory {
    val owner: PlatformCallFactoryOwner =
        this as? PlatformCallFactoryOwner
            ?: error("当前 BackendSession 实现未提供平台 Call.Factory")
    return owner.callFactoryForPlatform()
}
