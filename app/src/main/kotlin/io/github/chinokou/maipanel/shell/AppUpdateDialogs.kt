package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateCandidate
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.CoreCompatibilitySummary
import io.github.chinokou.maipanel.core.common.update.UpdateApkAsset
import io.github.chinokou.maipanel.core.common.update.UpdateDownloadState
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenSpecGrid
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenSpecItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown

/**
 * 连接到高于已验证上限的 Core 时弹出的提示与自动查新状态。
 */
internal data class UnverifiedCoreUpdatePrompt(
    val serverCoreVersion: String,
    val checking: Boolean = true,
    val checkResult: AppUpdateCheckResult? = null,
)

/**
 * 检测到 Core 版本高于已验证范围时弹出的提示框，同时展示自动检查新版 MaiPanel 的加载状态与结果
 * （docs/ARCHITECTURE.md §11.2、docs/construction/ui-design-guide.md §4.5）。
 */
@Composable
internal fun UnverifiedCoreCheckDialog(
    prompt: UnverifiedCoreUpdatePrompt,
    onDismiss: () -> Unit,
    onRetryCheck: () -> Unit,
    onStartUpdate: (AppUpdateCandidate) -> Unit,
) {
    val available: AppUpdateCandidate? = (prompt.checkResult as? AppUpdateCheckResult.UpdateAvailable)?.candidate
    val specItems: List<MaiScreenSpecItem> =
        listOf(
            MaiScreenSpecItem(
                label = stringResource(R.string.update_unverified_server_core_label),
                value = prompt.serverCoreVersion,
                valueTone = MaiTextTone.WarningText,
            ),
            MaiScreenSpecItem(
                label = stringResource(R.string.update_unverified_current_range_label),
                value = CoreCompatibility.RULE.rangeText(),
            ),
        )

    MaiDialogContent(
        title = stringResource(R.string.update_unverified_dialog_title),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiScreenSpecGrid(items = specItems)
                MaiText(
                    text =
                        stringResource(
                            R.string.update_unverified_dialog_intro,
                            prompt.serverCoreVersion,
                            CoreCompatibility.RULE.rangeText(),
                        ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                when {
                    prompt.checking -> {
                        MaiInlineFeedbackStrip(
                            text = stringResource(R.string.update_unverified_checking),
                            status = MaiStatus.Info,
                            highlight = MaiHighlightState.Running,
                            useStatusLed = true,
                            ledActive = true,
                        )
                    }

                    available != null -> {
                        val covers: Boolean = available.coversServerCoreVersion == true
                        MaiInlineFeedbackStrip(
                            text =
                                if (covers) {
                                    stringResource(R.string.update_unverified_found_compatible, available.versionName)
                                } else {
                                    stringResource(R.string.update_unverified_found_still_unverified, available.versionName)
                                },
                            status = if (covers) MaiStatus.Success else MaiStatus.Warning,
                            highlight = if (covers) MaiHighlightState.Success else MaiHighlightState.Modified,
                        )
                        MaiScreenSpecGrid(
                            items =
                                buildList {
                                    add(
                                        MaiScreenSpecItem(
                                            label = stringResource(R.string.update_dialog_core_range_label),
                                            value = available.coreCompatibility.rangeText(),
                                        ),
                                    )
                                    if (available.coreCompatibility.excludedVersions.isNotEmpty()) {
                                        add(
                                            MaiScreenSpecItem(
                                                label = stringResource(R.string.update_dialog_core_excluded_label),
                                                value = available.coreCompatibility.excludedVersions.joinToString(", "),
                                                valueTone = MaiTextTone.WarningText,
                                            ),
                                        )
                                    }
                                },
                        )
                    }

                    prompt.checkResult is AppUpdateCheckResult.UpToDate -> {
                        MaiInlineFeedbackStrip(
                            text = stringResource(R.string.update_unverified_already_latest),
                            status = MaiStatus.Info,
                        )
                    }

                    prompt.checkResult is AppUpdateCheckResult.Failed -> {
                        MaiInlineFeedbackStrip(
                            text = stringResource(R.string.update_unverified_check_failed),
                            status = MaiStatus.Warning,
                            highlight = MaiHighlightState.Error,
                            actionLabel = stringResource(R.string.shell_startup_retry),
                            onAction = onRetryCheck,
                        )
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.update_unverified_continue),
                onClick = onDismiss,
                style = if (available != null) MaiButtonStyle.Text else MaiButtonStyle.Primary,
            )
            if (available != null) {
                MaiButton(
                    text = stringResource(R.string.update_dialog_action_download),
                    onClick = { onStartUpdate(available) },
                )
            }
        },
    )
}

/**
 * 全局应用更新下载与安装弹窗（docs/ARCHITECTURE.md §11.2、docs/construction/ui-design-guide.md §4.5）。
 */
@Composable
internal fun AppUpdateDialog(
    candidate: AppUpdateCandidate,
    downloadState: UpdateDownloadState,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit,
    onStartDownload: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit,
) {
    val isDownloading: Boolean = downloadState is UpdateDownloadState.Downloading || downloadState is UpdateDownloadState.Verifying
    val specItems: List<MaiScreenSpecItem> =
        buildList {
            add(
                MaiScreenSpecItem(
                    label = stringResource(R.string.update_dialog_core_range_label),
                    value = candidate.coreCompatibility.rangeText(),
                ),
            )
            add(
                MaiScreenSpecItem(
                    label = stringResource(R.string.update_dialog_abi_label),
                    value = candidate.selectedAsset.abi,
                ),
            )
            if (candidate.selectedAsset.sizeBytes > 0L) {
                add(
                    MaiScreenSpecItem(
                        label = stringResource(R.string.update_dialog_size_label),
                        value = MaiFormatters.formatByteSize(candidate.selectedAsset.sizeBytes),
                    ),
                )
            }
            if (candidate.coreCompatibility.excludedVersions.isNotEmpty()) {
                add(
                    MaiScreenSpecItem(
                        label = stringResource(R.string.update_dialog_core_excluded_label),
                        value = candidate.coreCompatibility.excludedVersions.joinToString(", "),
                        valueTone = MaiTextTone.WarningText,
                    ),
                )
            }
        }

    MaiDialogContent(
        title = stringResource(R.string.update_dialog_title, candidate.versionName),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiTag(
                        text =
                            stringResource(
                                if (candidate.channel == AppUpdateChannel.Nightly) {
                                    R.string.update_dialog_channel_nightly
                                } else {
                                    R.string.update_dialog_channel_stable
                                },
                            ),
                        tone =
                            if (candidate.channel == AppUpdateChannel.Nightly) {
                                MaiTagTone.Status(MaiStatus.Warning)
                            } else {
                                MaiTagTone.Accent
                            },
                    )
                    if (candidate.commitSha.isNotBlank()) {
                        MaiTag(
                            text = candidate.commitSha.take(7),
                            tone = MaiTagTone.Neutral,
                        )
                    }
                }

                MaiScreenSpecGrid(items = specItems)

                if (candidate.releaseNotes.isNotBlank()) {
                    MaiMarkdown(
                        content = candidate.releaseNotes,
                        onLinkResult = {},
                        framed = true,
                        title = stringResource(R.string.update_dialog_release_notes_title),
                    )
                }

                UpdateDownloadStatusBlock(downloadState = downloadState)
            }
        },
        buttons = {
            if (!isDownloading) {
                MaiButton(
                    text = stringResource(R.string.update_dialog_action_ignore),
                    onClick = onIgnore,
                    style = MaiButtonStyle.Text,
                )
            }
            MaiButton(
                text = stringResource(R.string.update_dialog_action_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            when (downloadState) {
                is UpdateDownloadState.PermissionRequired -> {
                    MaiButton(
                        text = stringResource(R.string.update_dialog_action_grant_permission),
                        onClick = onOpenInstallPermission,
                        style = MaiButtonStyle.Secondary,
                    )
                    MaiButton(
                        text = stringResource(R.string.update_dialog_action_continue_install),
                        onClick = onRetryInstall,
                    )
                }

                is UpdateDownloadState.Downloading,
                is UpdateDownloadState.Verifying,
                -> {}

                else -> {
                    MaiButton(
                        text = stringResource(R.string.update_dialog_action_download),
                        onClick = onStartDownload,
                    )
                }
            }
        },
    )
}

@Composable
private fun UpdateDownloadStatusBlock(downloadState: UpdateDownloadState) {
    when (downloadState) {
        UpdateDownloadState.Idle -> {}

        is UpdateDownloadState.Downloading -> {
            val hasTotal: Boolean = downloadState.totalBytes > 0L
            val fraction: Float =
                if (hasTotal) {
                    (downloadState.downloadedBytes.toFloat() / downloadState.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
            MaiRecessedCard(highlight = MaiHighlightState.Running) {
                if (hasTotal) {
                    MaiMeter(
                        fraction = fraction,
                        label = stringResource(R.string.update_dialog_downloading),
                        valueText =
                            stringResource(
                                R.string.update_dialog_downloading_bytes,
                                MaiFormatters.formatByteSize(downloadState.downloadedBytes),
                                MaiFormatters.formatByteSize(downloadState.totalBytes),
                            ),
                        status = MaiStatus.Info,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiStatusLed(active = true, activeColor = MaiColor.info)
                        MaiText(
                            text = stringResource(R.string.update_dialog_downloading),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.InfoText,
                            modifier = Modifier.weight(1f),
                        )
                        MaiText(
                            text = MaiFormatters.formatByteSize(downloadState.downloadedBytes),
                            role = MaiTextRole.Number,
                            tone = MaiTextTone.InfoText,
                        )
                    }
                }
            }
        }

        is UpdateDownloadState.Verifying -> {
            MaiInlineFeedbackStrip(
                text = stringResource(R.string.update_dialog_verifying_sha),
                status = MaiStatus.Info,
                highlight = MaiHighlightState.Running,
                useStatusLed = true,
                ledActive = true,
            )
        }

        is UpdateDownloadState.PermissionRequired -> {
            MaiInlineFeedbackStrip(
                text = stringResource(R.string.update_dialog_permission_required),
                status = MaiStatus.Warning,
                highlight = MaiHighlightState.Modified,
            )
        }

        is UpdateDownloadState.InstallerLaunched -> {
            MaiInlineFeedbackStrip(
                text = stringResource(R.string.update_dialog_installer_launched),
                status = MaiStatus.Success,
                highlight = MaiHighlightState.Success,
            )
        }

        is UpdateDownloadState.Failed -> {
            MaiInlineFeedbackStrip(
                text = stringResource(R.string.update_dialog_download_failed, downloadState.message),
                status = MaiStatus.Danger,
                highlight = MaiHighlightState.Error,
            )
        }
    }
}

@MaiPreviews
@Composable
private fun UnverifiedCoreCheckDialogPreview() {
    MaiPreviewSurface {
        UnverifiedCoreCheckDialog(
            prompt =
                UnverifiedCoreUpdatePrompt(
                    serverCoreVersion = "1.5.0",
                    checking = true,
                ),
            onDismiss = {},
            onRetryCheck = {},
            onStartUpdate = {},
        )
    }
}

@MaiPreviews
@Composable
private fun AppUpdateDialogDownloadingPreview() {
    val opener: LinkOpener = remember { LinkOpener { LinkResult.Opened } }
    CompositionLocalProvider(LocalLinkOpener provides opener) {
        MaiPreviewSurface {
            AppUpdateDialog(
                candidate = PreviewUpdateCandidate,
                downloadState =
                    UpdateDownloadState.Downloading(
                        versionName = PreviewUpdateCandidate.versionName,
                        downloadedBytes = 7_600_000L,
                        totalBytes = PreviewUpdateCandidate.selectedAsset.sizeBytes,
                    ),
                onDismiss = {},
                onIgnore = {},
                onStartDownload = {},
                onOpenInstallPermission = {},
                onRetryInstall = {},
            )
        }
    }
}

private val PreviewUpdateCandidate: AppUpdateCandidate =
    AppUpdateCandidate(
        channel = AppUpdateChannel.Stable,
        versionName = "0.2.0",
        versionCode = 2_000_002L,
        tagName = "v0.2.0",
        commitSha = "0c9d4b7",
        publishedAt = "",
        releaseUrl = "https://github.com/ChinoKou/MaiPanel/releases/tag/v0.2.0",
        releaseNotes = "",
        coreCompatibility =
            CoreCompatibilitySummary(
                minSupported = "1.3.19",
                maxSupported = "1.5.0",
                excludedVersions = listOf("1.4.2"),
            ),
        selectedAsset =
            UpdateApkAsset(
                abi = "arm64-v8a",
                fileName = "MaiPanel-v0.2.0-arm64-v8a.apk",
                sha256 = "0".repeat(64),
                sizeBytes = 12_450_000L,
                versionCode = 2_000_002L,
            ),
        downloadUrl = "https://ghfast.top/https://github.com/ChinoKou/MaiPanel/releases/download/v0.2.0/MaiPanel-v0.2.0-arm64-v8a.apk",
        officialDownloadUrl = "https://github.com/ChinoKou/MaiPanel/releases/download/v0.2.0/MaiPanel-v0.2.0-arm64-v8a.apk",
        sourceMirrorId = "ghfast-top",
        sourceMirrorName = "ghfast.top",
    )
