package io.github.chinokou.maipanel.core.navigation.config

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 配置能力区域的导航键（docs/ARCHITECTURE.md §7.1、§10.2）。
 *
 * 只有两个页面级入口：麦麦设置与模型配置。分区、共享组、源文件编辑、提供商与模型编辑、
 * 任务详情、联网服务编辑与版本管理都是页内状态或浮层，不增加页面级导航记录。
 */
@Serializable
public sealed interface ConfigDestination : Destination {
    /** 麦麦设置：Bot 主配置的分区表单、共享组与源文件编辑。 */
    @Serializable
    public data object BotSettings : ConfigDestination

    /** 模型配置：任务分工、模型库、联网服务与配置副本。 */
    @Serializable
    public data object ModelConfig : ConfigDestination
}
