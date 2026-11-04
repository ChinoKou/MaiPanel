package io.github.chinokou.maipanel.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

/**
 * 按会话 id 持有条目级 ViewModel 的存储（docs/ARCHITECTURE.md §10.3 第 5 条）。
 *
 * Activity 级 ViewModel：旋转、深色模式与语言切换都会重建 Activity，`remember` 里的存储会随之丢失，
 * 条目级 ViewModel 全部重建；本类跨 Activity 重建存活。会话 id 改变时清除旧会话的存储，旧会话的
 * 状态不进入新会话。
 */
internal class AppViewModel : ViewModel() {
    private val stores: MutableMap<String, ViewModelStore> = mutableMapOf()

    private var currentKey: String? = null

    /** 取得 [key] 对应的存储；key 改变时清除上一个存储。 */
    fun storeFor(key: String): ViewModelStore {
        if (currentKey != key) {
            currentKey?.let { previous -> stores.remove(previous)?.clear() }
            currentKey = key
        }
        return stores.getOrPut(key) { ViewModelStore() }
    }

    override fun onCleared() {
        stores.values.forEach { store -> store.clear() }
        stores.clear()
        currentKey = null
    }
}
