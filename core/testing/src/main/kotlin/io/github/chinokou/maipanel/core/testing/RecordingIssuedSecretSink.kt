package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink

/**
 * 记录收到的签发凭证的 [IssuedSecretSink] 替身（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 收到的值按到达顺序保存，供断言使用；原值不被改写。
 */
public class RecordingIssuedSecretSink : IssuedSecretSink {
    private val lock: Any = Any()
    private val mutableReceived: MutableList<Secret> = mutableListOf()

    /** 已收到的凭证，按到达顺序。 */
    public val received: List<Secret>
        get() = synchronized(lock) { mutableReceived.toList() }

    override fun accept(secret: Secret) {
        synchronized(lock) { mutableReceived += secret }
    }
}
