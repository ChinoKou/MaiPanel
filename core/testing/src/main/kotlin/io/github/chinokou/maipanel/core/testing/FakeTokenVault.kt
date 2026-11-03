package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.TokenVault
import java.io.IOException

/** 内存实现的 [TokenVault]（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class FakeTokenVault : TokenVault {
    private val lock: Any = Any()
    private val stored: MutableMap<CredentialRef, Secret> = mutableMapOf()

    /**
     * 非空时 [delete] 抛出该异常且不移除条目，用于验证调用方对凭证删除失败的边界处理。
     *
     * 只注入文件系统故障一类的 [IOException]；密钥失效一类的平台异常由真实实现在设备上抛出。
     */
    public var deleteFailure: IOException? = null

    /** 非空时 [write] 抛出该异常且不写入，用于验证调用方对凭证保存失败的边界处理。 */
    public var writeFailure: IOException? = null

    /**
     * 写入条目之前调用，用来观察写入顺序。
     *
     * 调用方在回调里读取自己的内存缓存，可以断言"先写内存缓存、再写本机存储"的次序。
     */
    public var onWrite: ((CredentialRef) -> Unit)? = null

    override suspend fun read(ref: CredentialRef): Secret? = synchronized(lock) { stored[ref] }

    override suspend fun write(
        ref: CredentialRef,
        secret: Secret,
    ) {
        writeFailure?.let { failure -> throw failure }
        onWrite?.invoke(ref)
        synchronized(lock) { stored[ref] = secret }
    }

    override suspend fun delete(ref: CredentialRef) {
        deleteFailure?.let { failure -> throw failure }
        synchronized(lock) { stored.remove(ref) }
    }

    /** 当前全部条目，供断言使用。 */
    public fun entries(): Map<CredentialRef, Secret> = synchronized(lock) { stored.toMap() }
}
