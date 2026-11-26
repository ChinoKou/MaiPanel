package io.github.chinokou.maipanel.shell

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.platform.background.AppForegroundTracker
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 进程前后台切换观察者：同时同步给 [RealtimeCoordinator] 与 [AppForegroundTracker]（docs/ARCHITECTURE.md §6.5、§12）。
 */
@Singleton
public class RealtimeLifecycleObserver
    @Inject
    internal constructor(
        private val realtimeCoordinator: RealtimeCoordinator,
        private val foregroundTracker: AppForegroundTracker,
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
            foregroundTracker.setForeground(true)
            realtimeCoordinator.setForeground(true)
        }

        override fun onStop(owner: LifecycleOwner) {
            foregroundTracker.setForeground(false)
            realtimeCoordinator.setForeground(false)
        }
    }
