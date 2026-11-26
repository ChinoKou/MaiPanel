package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.dispositions.assetsStatisticsPageDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.authDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.avatarEmojiDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.chatDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.computerDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.configDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.corpusDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.dataTransferDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.desktopPetDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.filesDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryGraphDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryImportDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryLegacyDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryRecordDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.modelsDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.reasoningDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.statisticsDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.systemDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.websocketDispositions
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 已判定端点的处置（docs/ARCHITECTURE.md §2 第 2 条）。 */
public sealed interface EndpointDisposition {
    /** 由 `core:contract` 中的一个类型化声明实现，业务代码经该声明调用。 */
    public data object Typed : EndpointDisposition

    /** 面板明确不接入的端点（如服务端静态页、旧前缀剩余端点或尚未规划接入的端点）。 */
    public data object Ignored : EndpointDisposition

    /** 旧路径别名，指向一个 `Typed` 主端点；客户端统一调用主端点。 */
    public data class Alias(
        val primaryMethod: EndpointMethod,
        val primaryPathTemplate: String,
    ) : EndpointDisposition
}

/** 一个端点的处置登记。 */
public data class DispositionEntry(
    val method: EndpointMethod,
    val pathTemplate: String,
    val disposition: EndpointDisposition,
)

/**
 * 已判定端点的处置登记表（docs/ARCHITECTURE.md §2 第 2 条）。
 *
 * 每个领域一份列表文件（`dispositions/` 包，文件名与 `EndpointDomain` 对应），施工一个领域只改
 * 对应文件；记忆按施工单元拆成四份。重复登记由契约覆盖测试报告，这里不去重。
 */
public object EndpointDispositions {
    /** 全部领域登记的依次连接结果。 */
    public val entries: List<DispositionEntry> =
        assetsStatisticsPageDispositions +
            authDispositions +
            avatarEmojiDispositions +
            chatDispositions +
            computerDispositions +
            configDispositions +
            corpusDispositions +
            dataTransferDispositions +
            desktopPetDispositions +
            filesDispositions +
            memoryRecordDispositions +
            memoryGraphDispositions +
            memoryImportDispositions +
            memoryLegacyDispositions +
            modelsDispositions +
            reasoningDispositions +
            statisticsDispositions +
            systemDispositions +
            websocketDispositions
}
