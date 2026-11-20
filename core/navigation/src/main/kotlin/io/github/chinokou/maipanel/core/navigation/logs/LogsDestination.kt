package io.github.chinokou.maipanel.core.navigation.logs

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 日志模块下的页面入口（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public sealed interface LogsDestination : Destination {
    /** 实时日志主界面。 */
    @Serializable
    public data object Console : LogsDestination
}
