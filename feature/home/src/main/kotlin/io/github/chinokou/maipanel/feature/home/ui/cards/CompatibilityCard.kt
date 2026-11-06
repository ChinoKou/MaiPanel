package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.home.R
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 版本兼容卡片的 ViewModel（docs/ARCHITECTURE.md §3 第 2 条）。
 *
 * 结论来自会话状态，不随卡片刷新；未验证提示由外壳的提示条负责，卡片只显示支持范围与结论。
 */
@HiltViewModel
internal class CompatibilityCardViewModel
    @Inject
    constructor(
        sessionController: SessionController,
    ) : ViewModel() {
        /** 卡片状态；会话不在就绪状态时为 null。 */
        val state: StateFlow<CompatibilityCardState?> =
            sessionController.state
                .map { session -> session.toCardState() }
                .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)
    }

/** 版本兼容的显示数据。 */
internal data class CompatibilityCardState(
    val verified: Boolean,
    val minSupported: String,
    val maxSupported: String,
)

private fun SessionState.toCardState(): CompatibilityCardState? {
    val ready: SessionState.Ready = this as? SessionState.Ready ?: return null
    val verified: Boolean =
        when (ready.compatibility) {
            CoreSupport.Supported -> {
                true
            }

            CoreSupport.Unverified -> {
                false
            }

            CoreSupport.BelowMinimum -> {
                throw IllegalStateException("Ready 的兼容结论不能是 BelowMinimum（docs/ARCHITECTURE.md §6.2）")
            }
        }
    return CompatibilityCardState(
        verified = verified,
        minSupported = CoreCompatibility.MIN_SUPPORTED.toString(),
        maxSupported = CoreCompatibility.MAX_SUPPORTED.toString(),
    )
}

/**
 * 版本兼容卡片。
 *
 * @param modifier 修饰符。
 * @param viewModel 卡片自己的 ViewModel。
 */
@Composable
internal fun CompatibilityCard(
    modifier: Modifier = Modifier,
    viewModel: CompatibilityCardViewModel = hiltViewModel(key = "compatibility"),
) {
    val state: CompatibilityCardState? by viewModel.state.collectAsStateWithLifecycle()
    CompatibilityCardContent(state = state, modifier = modifier)
}

/** 版本兼容卡片的内容；状态由调用方给出，便于预览与截图测试。 */
@Composable
internal fun CompatibilityCardContent(
    state: CompatibilityCardState?,
    modifier: Modifier = Modifier,
) {
    MaiCard(title = stringResource(R.string.home_compatibility_title), modifier = modifier) {
        val compatibility: CompatibilityCardState? = state
        if (compatibility == null) {
            MaiLoadingState()
            return@MaiCard
        }
        MaiStatusPill(
            text =
                stringResource(
                    if (compatibility.verified) {
                        R.string.home_compatibility_verified
                    } else {
                        R.string.home_compatibility_unverified
                    },
                ),
            status = if (compatibility.verified) MaiStatus.Success else MaiStatus.Warning,
        )
        MaiText(
            text =
                stringResource(
                    if (compatibility.verified) {
                        R.string.home_compatibility_supported_message
                    } else {
                        R.string.home_compatibility_unverified_message
                    },
                ),
            role = MaiTextRole.Body,
        )
        MaiText(
            text = stringResource(R.string.home_compatibility_range, compatibility.minSupported, compatibility.maxSupported),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}
