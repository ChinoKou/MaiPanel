package io.github.chinokou.maipanel.diagnostics

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCompletion
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkController
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenarioProvider
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkWorkloadSource
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import javax.inject.Inject

/** 当前页面的场景登记；后续功能独立提供 BenchmarkScenarioProvider。 */
internal class BuiltinBenchmarkScenarios
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        source: BenchmarkWorkloadSource,
    ) : BenchmarkScenarioProvider {
        override val scenarios: List<BenchmarkScenario> =
            buildList {
                BenchmarkScope.entries.forEach { scope ->
                    val prefix: String = if (scope == BenchmarkScope.UiWorkload) "ui" else "live"
                    val workload: String = if (scope == BenchmarkScope.UiWorkload) source.contentId else "live-current-session"

                    fun scenario(
                        id: String,
                        title: String,
                        prepare: List<BenchmarkStep>,
                        measured: List<BenchmarkStep>,
                        preconditions: List<String> = emptyList(),
                    ) {
                        add(
                            BenchmarkScenario(
                                id = "$prefix.$id",
                                version = 1,
                                workloadId = workload,
                                scope = scope,
                                prepareSteps = prepare,
                                measureSteps = measured,
                                title = title,
                                preconditions = preconditions,
                            ),
                        )
                    }
                    scenario(
                        id = "settings.return",
                        title = context.getString(R.string.benchmark_scenario_settings_return),
                        prepare = listOf(navigate("prepare-home", "home")),
                        measured =
                            listOf(
                                navigate("open-settings", "settings"),
                                back("return-home", "home"),
                            ),
                    )
                    scenario(
                        id = "settings.scroll",
                        title = context.getString(R.string.benchmark_scenario_settings_scroll),
                        prepare = listOf(navigate("prepare-settings", "settings")),
                        measured =
                            listOf(
                                scroll("scroll-down", "settings", 900f),
                                restoreScroll("scroll-restore", "settings"),
                            ),
                    )
                    scenario(
                        id = "top-level",
                        title = context.getString(R.string.benchmark_scenario_top_level),
                        preconditions = listOf("top-level:home,chat,journal"),
                        prepare = listOf(navigate("prepare-home", "home")),
                        measured =
                            listOf(
                                navigate("switch-chat", "chat"),
                                navigate("switch-journal", "journal"),
                                navigate("switch-home", "home"),
                            ),
                    )
                    scenario(
                        id = "instances",
                        title = context.getString(R.string.benchmark_scenario_instances),
                        prepare = listOf(navigate("prepare-home", "home")),
                        measured =
                            listOf(
                                BenchmarkStep(
                                    id = "open-panel",
                                    actionId = "nav.instances",
                                    parameter = BenchmarkActionParameter.Window(targetId = "instances", open = true),
                                    completion = BenchmarkCompletion(targetId = "instances"),
                                ),
                                BenchmarkStep(
                                    id = "close-panel",
                                    actionId = "nav.back",
                                    parameter = BenchmarkActionParameter.Window(targetId = "home", open = false),
                                    completion = BenchmarkCompletion(targetId = "home"),
                                ),
                            ),
                    )
                    scenario(
                        id = "menu.toggle",
                        title = context.getString(R.string.benchmark_scenario_menu_toggle),
                        prepare = listOf(navigate("prepare-home", "home")),
                        measured =
                            listOf(
                                menu("open-menu", open = true),
                                menu("close-menu", open = false),
                            ),
                    )
                    scenario(
                        id = "instance.edit",
                        title = context.getString(R.string.benchmark_scenario_instance_edit),
                        prepare = listOf(navigate("prepare-home", "home")),
                        measured =
                            listOf(
                                navigate("open-instances", "instance-edit"),
                                back("return-home", "home"),
                            ),
                    )
                    scenario(
                        id = "page.back",
                        title = context.getString(R.string.benchmark_scenario_page_back),
                        prepare = listOf(navigate("prepare-settings", "settings")),
                        measured =
                            listOf(
                                navigate("open-license", "license"),
                                back("back-settings", "settings"),
                            ),
                    )
                    listOf(
                        "system-edge-back" to context.getString(R.string.benchmark_scenario_system_back),
                        "cold-start" to context.getString(R.string.benchmark_scenario_cold_start),
                    ).forEach { (id, title) ->
                        add(
                            BenchmarkScenario(
                                id = "$prefix.external.$id",
                                version = 1,
                                workloadId = workload,
                                scope = scope,
                                measureSteps =
                                    listOf(
                                        BenchmarkStep(
                                            id = "external-input",
                                            actionId = "external.$id",
                                            parameter = BenchmarkActionParameter.Wait(targetId = "application"),
                                            completion = BenchmarkCompletion(targetId = "application"),
                                        ),
                                    ),
                                title = title,
                                externalDriverRequired = true,
                            ),
                        )
                    }
                }
                listOf("Original", "Millennium").forEach { theme ->
                    add(
                        BenchmarkScenario(
                            id = "ui.components.${theme.lowercase()}",
                            version = 1,
                            workloadId = source.contentId,
                            scope = BenchmarkScope.UiWorkload,
                            prepareSteps =
                                listOf(
                                    navigate("prepare-components", "components"),
                                    themeStep(theme),
                                ),
                            measureSteps =
                                listOf(
                                    scroll("scroll-down", "components", 1200f),
                                    restoreScroll("scroll-restore", "components"),
                                ),
                            title = context.getString(R.string.benchmark_scenario_components, theme),
                        ),
                    )
                }
                listOf(false, true).forEach { enabled ->
                    add(
                        BenchmarkScenario(
                            id = "ui.collection.$enabled",
                            version = 1,
                            workloadId = source.contentId,
                            scope = BenchmarkScope.UiWorkload,
                            prepareSteps =
                                listOf(
                                    navigate("prepare-components", "components"),
                                    themeStep("Original"),
                                ),
                            measureSteps =
                                listOf(
                                    scroll("scroll-down", "components", 1200f),
                                    restoreScroll("scroll-restore", "components"),
                                ),
                            title =
                                context.getString(
                                    if (enabled) {
                                        R.string.benchmark_scenario_collection_on
                                    } else {
                                        R.string.benchmark_scenario_collection_off
                                    },
                                ),
                            collectionEnabled = enabled,
                        ),
                    )
                }
            }
    }

private fun navigate(
    id: String,
    target: String,
): BenchmarkStep =
    BenchmarkStep(
        id = id,
        actionId = "nav.$target",
        parameter = BenchmarkActionParameter.Navigate(targetId = target),
        completion = BenchmarkCompletion(targetId = target),
    )

private fun back(
    id: String,
    target: String,
): BenchmarkStep =
    BenchmarkStep(
        id = id,
        actionId = "nav.back",
        parameter = BenchmarkActionParameter.Navigate(targetId = target),
        completion = BenchmarkCompletion(targetId = target),
    )

/** 菜单开关：动作由应用菜单外壳登记，抽屉收束后发出场景就绪信号。 */
private fun menu(
    id: String,
    open: Boolean,
): BenchmarkStep =
    BenchmarkStep(
        id = id,
        actionId = "menu.toggle",
        parameter = BenchmarkActionParameter.Window(targetId = "menu", open = open),
        completion = BenchmarkCompletion(targetId = "menu"),
    )

private fun scroll(
    id: String,
    target: String,
    distance: Float,
): BenchmarkStep =
    BenchmarkStep(
        id = id,
        actionId = "$target.scroll",
        parameter =
            BenchmarkActionParameter.Scroll(
                targetId = target,
                distancePx = distance,
                durationMillis = 600,
            ),
        completion = BenchmarkCompletion(targetId = target),
    )

private fun themeStep(theme: String): BenchmarkStep =
    BenchmarkStep(
        id = "theme-${theme.lowercase()}",
        actionId = "theme.$theme",
        parameter = BenchmarkActionParameter.Click(targetId = "components"),
        completion = BenchmarkCompletion(targetId = "components"),
    )

private fun restoreScroll(
    id: String,
    target: String,
): BenchmarkStep =
    BenchmarkStep(
        id = id,
        actionId = "$target.scroll",
        parameter = BenchmarkActionParameter.RestoreScroll(targetId = target),
        completion = BenchmarkCompletion(targetId = target),
    )

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DiagnosticsRuntimeModule {
    @Binds
    abstract fun controller(runner: BenchmarkRunner): BenchmarkController

    @Binds
    @IntoSet
    abstract fun scenarios(scenarios: BuiltinBenchmarkScenarios): BenchmarkScenarioProvider

    companion object {
        @Provides
        @IntoSet
        fun components(): BenchmarkWorkload = ComponentsBenchmarkWorkload()
    }
}
