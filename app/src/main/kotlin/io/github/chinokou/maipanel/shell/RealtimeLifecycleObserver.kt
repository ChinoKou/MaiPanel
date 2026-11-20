package io.github.chinokou.maipanel.shell

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 进程前后台切换观察者：向 [RealtimeCoordinator] 报告前后台可见状态（docs/ARCHITECTURE.md §6.5）。
 */
@Singleton
public class RealtimeLifecycleObserver
    @Inject
    constructor(
        private val realtimeCoordinator: RealtimeCoordinator,
    ) : DefaultLifecycleObserver {
        private var started: Boolean = false

        /** 注册进程生命周期观察者；应在 `Application.onCreate` 调用。 */
        public fun start() {
            if (started) {
                return
            }
            started = true
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        }

        override fun onStart(owner: LifecycleOwner) {
            realtimeCoordinator.setForeground(true)
        }

        override fun onStop(owner: LifecycleOwner) {
            realtimeCoordinator.setForeground(false)
        }
    }
