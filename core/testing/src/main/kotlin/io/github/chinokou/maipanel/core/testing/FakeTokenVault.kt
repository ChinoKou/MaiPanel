package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.TokenVault
import java.io.IOException
import java.security.GeneralSecurityException

/** 内存实现的 [TokenVault]（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class FakeTokenVault : TokenVault {
    private val lock: Any = Any()
    private val stored: MutableMap<CredentialRef, Secret> = mutableMapOf()

    /**
     * 非空时 [delete] 抛出该异常且不移除条目，用于验证调用方对凭证删除失败的边界处理。
     *
     * 文件系统故障用本项注入，密钥失效一类的平台异常用 [deleteSecurityFailure] 注入。
     */
    public var deleteFailure: IOException? = null

    /** 非空时 [read] 在返回条目之前调用；用于在测试里暂停读取，观察关闭与握手的交错。 */
    public var readBeforeReturn: (suspend () -> Unit)? = null

    /**
     * 非空时 [delete] 抛出该平台异常且不移除条目，用于验证调用方对密钥失效一类失败的边界处理。
     *
     * 与 [deleteFailure] 同时设置时本项优先。
     */
    public var deleteSecurityFailure: GeneralSecurityException? = null

    /** 非空时 [write] 抛出该异常且不写入，用于验证调用方对凭证保存失败的边界处理。 */
    public var writeFailure: IOException? = null

    /**
     * 非空时 [write] 抛出该平台异常且不写入，用于验证调用方对密钥失效一类失败的边界处理。
     *
     * 与 [writeFailure] 同时设置时本项优先。
     */
    public var writeSecurityFailure: GeneralSecurityException? = null

    /**
     * 写入条目之前调用，用来观察写入顺序。
     *
     * 调用方在回调里读取自己的内存缓存，可以断言"先写内存缓存、再写本机存储"的次序。
     */
    public var onWrite: ((CredentialRef) -> Unit)? = null

    override suspend fun read(ref: CredentialRef): Secret? {
        readBeforeReturn?.invoke()
        return synchronized(lock) { stored[ref] }
    }

    override suspend fun write(
        ref: CredentialRef,
        secret: Secret,
    ) {
        writeSecurityFailure?.let { failure -> throw failure }
        writeFailure?.let { failure -> throw failure }
        onWrite?.invoke(ref)
        synchronized(lock) { stored[ref] = secret }
    }

    override suspend fun delete(ref: CredentialRef) {
        deleteSecurityFailure?.let { failure -> throw failure }
        deleteFailure?.let { failure -> throw failure }
        synchronized(lock) { stored.remove(ref) }
    }

    /** 当前全部条目，供断言使用。 */
    public fun entries(): Map<CredentialRef, Secret> = synchronized(lock) { stored.toMap() }
}
