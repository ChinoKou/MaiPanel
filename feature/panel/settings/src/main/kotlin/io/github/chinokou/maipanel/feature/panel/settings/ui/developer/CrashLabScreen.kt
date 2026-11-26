package io.github.chinokou.maipanel.feature.panel.settings.ui.developer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/** 崩溃与异常触发二级页 Route。 */
@Composable
internal fun CrashLabRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CrashLabScreen(
        onBack = onBack,
        onExecuteScenario = CrashLabExecutor::execute,
        modifier = modifier,
    )
}

/**
 * 崩溃与异常触发二级页。
 *
 * 所有操作均直接执行未捕获异常路径，点击任意项后经确认对话框提示后果再执行。
 */
@Composable
internal fun CrashLabScreen(
    onBack: () -> Unit,
    onExecuteScenario: (CrashScenario) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingScenario: CrashScenario? by remember { mutableStateOf(null) }
    var triggerCompositionCrash: Boolean by remember { mutableStateOf(false) }

    if (triggerCompositionCrash) {
        onExecuteScenario(CrashScenario.ComposeCompositionCrash)
    }

    pendingScenario?.let { scenario ->
        CrashConfirmDialog(
            scenario = scenario,
            onDismiss = { pendingScenario = null },
            onConfirm = {
                pendingScenario = null
                if (scenario == CrashScenario.ComposeCompositionCrash) {
                    triggerCompositionCrash = true
                } else {
                    onExecuteScenario(scenario)
                }
            },
        )
    }

    val mainScenarios: List<CrashScenario> =
        remember { CrashScenario.entries.filter { it.group == CrashScenarioGroup.MainThread } }
    val runtimeScenarios: List<CrashScenario> =
        remember { CrashScenario.entries.filter { it.group == CrashScenarioGroup.ConcurrencyAndRuntime } }
    val composeScenarios: List<CrashScenario> =
        remember { CrashScenario.entries.filter { it.group == CrashScenarioGroup.ComposeRendering } }

    MaiScaffold(
        modifier = modifier.testTag(SettingsTestTags.CRASH_LAB_ROOT),
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.dev_crash_lab_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "crash-group-main") {
                CrashScenarioGroupCard(
                    title = stringResource(R.string.dev_crash_group_main_title),
                    subtitle = stringResource(R.string.dev_crash_group_main_desc),
                    scenarios = mainScenarios,
                    onSelect = { pendingScenario = it },
                )
            }

            item(key = "crash-group-runtime") {
                CrashScenarioGroupCard(
                    title = stringResource(R.string.dev_crash_group_runtime_title),
                    subtitle = stringResource(R.string.dev_crash_group_runtime_desc),
                    scenarios = runtimeScenarios,
                    onSelect = { pendingScenario = it },
                )
            }

            item(key = "crash-group-compose") {
                CrashScenarioGroupCard(
                    title = stringResource(R.string.dev_crash_group_compose_title),
                    subtitle = stringResource(R.string.dev_crash_group_compose_desc),
                    scenarios = composeScenarios,
                    onSelect = { pendingScenario = it },
                )
            }
        }
    }
}

@Composable
private fun CrashScenarioGroupCard(
    title: String,
    subtitle: String,
    scenarios: List<CrashScenario>,
    onSelect: (CrashScenario) -> Unit,
) {
    MaiCard(
        title = title,
        subtitle = subtitle,
        accentColor = MaiColor.danger,
    ) {
        scenarios.forEachIndexed { index, scenario ->
            CrashScenarioRow(
                title = stringResource(scenarioTitleRes(scenario)),
                description = stringResource(scenarioDescRes(scenario)),
                exceptionTag = scenario.exceptionTag,
                onClick = { onSelect(scenario) },
                modifier = Modifier.testTag("crash-lab-${scenario.id}"),
            )
            if (index < scenarios.lastIndex) {
                MaiDivider()
            }
        }
    }
}

@Composable
private fun CrashScenarioRow(
    title: String,
    description: String,
    exceptionTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = MaiSize.touchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = MaiSpacing.listItem),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaiText(
            text = title,
            role = MaiTextRole.Body,
            tone = MaiTextTone.Content,
        )
        MaiTag(
            text = exceptionTag,
            tone = MaiTagTone.Status(MaiStatus.Danger),
        )
        MaiText(
            text = description,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun CrashConfirmDialog(
    scenario: CrashScenario,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scenarioTitle: String = stringResource(scenarioTitleRes(scenario))
    MaiDialogContent(
        title = stringResource(R.string.dev_crash_confirm_title),
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaiText(
                        text = scenarioTitle,
                        role = MaiTextRole.Subtitle,
                    )
                    MaiTag(
                        text = scenario.exceptionTag,
                        tone = MaiTagTone.Status(MaiStatus.Danger),
                    )
                }
                MaiText(
                    text = stringResource(R.string.dev_crash_confirm_body),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.storage_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            Spacer(modifier = Modifier.size(MaiSpacing.inline))
            MaiButton(
                text = stringResource(R.string.dev_crash_confirm_action),
                onClick = onConfirm,
                style = MaiButtonStyle.Danger,
            )
        },
    )
}

private fun scenarioTitleRes(scenario: CrashScenario): Int =
    when (scenario) {
        CrashScenario.MainThreadNullPointer -> R.string.dev_crash_main_npe_title
        CrashScenario.MainThreadIllegalState -> R.string.dev_crash_main_state_title
        CrashScenario.MainThreadUnsupportedOperation -> R.string.dev_crash_main_unsupported_title
        CrashScenario.NestedCauseChain -> R.string.dev_crash_nested_cause_title
        CrashScenario.BackgroundThreadUncaught -> R.string.dev_crash_worker_thread_title
        CrashScenario.UnsupervisedCoroutineUncaught -> R.string.dev_crash_coroutine_title
        CrashScenario.InfiniteRecursionError -> R.string.dev_crash_recursion_title
        CrashScenario.ComposeCompositionCrash -> R.string.dev_crash_compose_title
    }

private fun scenarioDescRes(scenario: CrashScenario): Int =
    when (scenario) {
        CrashScenario.MainThreadNullPointer -> R.string.dev_crash_main_npe_desc
        CrashScenario.MainThreadIllegalState -> R.string.dev_crash_main_state_desc
        CrashScenario.MainThreadUnsupportedOperation -> R.string.dev_crash_main_unsupported_desc
        CrashScenario.NestedCauseChain -> R.string.dev_crash_nested_cause_desc
        CrashScenario.BackgroundThreadUncaught -> R.string.dev_crash_worker_thread_desc
        CrashScenario.UnsupervisedCoroutineUncaught -> R.string.dev_crash_coroutine_desc
        CrashScenario.InfiniteRecursionError -> R.string.dev_crash_recursion_desc
        CrashScenario.ComposeCompositionCrash -> R.string.dev_crash_compose_desc
    }

@MaiPreviews
@Composable
private fun CrashLabScreenPreview() {
    MaiPreviewSurface {
        CrashLabScreen(onBack = {}, onExecuteScenario = {})
    }
}
