package io.github.chinokou.maipanel.feature.apps.logs.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.logs.LogsDestination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.PanelApplication
import io.github.chinokou.maipanel.core.navigation.module.panelApplication
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import io.github.chinokou.maipanel.feature.apps.logs.R
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsAlertFormatter
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsCollector
import io.github.chinokou.maipanel.feature.apps.logs.ui.LogsRoute
import javax.inject.Singleton

/**
 * 实时日志模块的依赖注入（docs/ARCHITECTURE.md §7.2、§10.2）。
 */
@Module
@InstallIn(SingletonComponent::class)
public object LogsModule {
    /** 向模块注册表提供“实时日志”应用与默认底栏固定位。 */
    @Provides
    @IntoSet
    public fun logsApplication(): PanelApplication = logsPanelApplication

    /** 向会话实时协调器登记 `logs` 域采集器。 */
    @Provides
    @IntoSet
    public fun logsBackgroundCollector(collector: LogsCollector): SessionBackgroundCollector = collector

    /** 提供基于应用多语言资源的错误通知文案格式化器。 */
    @Provides
    @Singleton
    public fun logsAlertFormatter(
        @ApplicationContext context: Context,
    ): LogsAlertFormatter =
        object : LogsAlertFormatter {
            override fun formatTitle(instanceName: String): String = context.getString(R.string.logs_alert_error_title, instanceName)

            override fun formatSummary(
                level: String,
                moduleDisplayName: String,
                message: String,
                extraErrorCount: Int,
            ): String =
                if (extraErrorCount > 0) {
                    context.getString(
                        R.string.logs_alert_error_summary,
                        level,
                        moduleDisplayName,
                        message,
                        extraErrorCount,
                    )
                } else {
                    context.getString(
                        R.string.logs_alert_error_single,
                        level,
                        moduleDisplayName,
                        message,
                    )
                }
        }
}

private val logsPanelApplication: PanelApplication =
    panelApplication<LogsDestination.Console>(
        ModuleDescriptor(
            id = "logs",
            group = AreaGroup.Run,
            title = R.string.logs_title,
            shortTitle = R.string.logs_short_title,
            icon = MaiIcons.Domain.logs,
            keywords = R.array.logs_keywords,
            entry = LogsDestination.Console,
            defaultHomeVisible = true,
            defaultNavPinned = true,
        ),
    ) { onBack -> LogsRoute(onBack = onBack) }
