package io.github.chinokou.maipanel.core.navigation.diagnostics

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 固定负载仍通过 Navigation 3 保存与恢复目的地。 */
@Serializable
public data class BenchmarkPage(
    public val workloadId: String,
) : Destination

/** 使用生产底部面板场景的固定内容。 */
@Serializable
public data class BenchmarkWindowPage(
    public val workloadId: String,
) : Destination
