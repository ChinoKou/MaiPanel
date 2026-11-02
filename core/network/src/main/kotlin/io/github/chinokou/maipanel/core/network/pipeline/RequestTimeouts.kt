package io.github.chinokou.maipanel.core.network.pipeline

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** 普通请求的超时（docs/ARCHITECTURE.md §6.4 第 5 条）；流式读取不设读取超时，属于后续阶段。 */
internal val CONNECT_TIMEOUT: Duration = 10.seconds

/** 读取超时。 */
internal val READ_TIMEOUT: Duration = 30.seconds

/** 写入超时。 */
internal val WRITE_TIMEOUT: Duration = 30.seconds
