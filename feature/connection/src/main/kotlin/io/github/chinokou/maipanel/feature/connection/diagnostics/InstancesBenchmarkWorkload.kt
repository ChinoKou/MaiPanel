package io.github.chinokou.maipanel.feature.connection.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileStatusUi
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherScreen
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherUiState

/** 固定档案仅供生产切换面板呈现，不创建真实会话。 */
internal class InstancesBenchmarkWorkload : BenchmarkWorkload {
    override val id: String = "instances"
    override val contentMetadata: Map<String, String> = mapOf("profileCount" to "2", "content" to "anonymous-profiles-v1")

    @Composable
    override fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    ) {
        ProfileSwitcherScreen(
            state =
                ProfileSwitcherUiState(
                    items =
                        listOf(
                            ProfileListItem(
                                "benchmark-1",
                                stringResource(R.string.connection_benchmark_profile_one),
                                "https://one.example.com",
                                true,
                                ProfileStatusUi.Ready,
                            ),
                            ProfileListItem(
                                "benchmark-2",
                                stringResource(R.string.connection_benchmark_profile_two),
                                "https://two.example.com",
                                false,
                                ProfileStatusUi.NotCurrent,
                            ),
                        ),
                ),
            onSelectProfile = { onBack() },
            onAddProfile = onBack,
            onManageProfiles = {},
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object InstancesBenchmarkModule {
    @Provides
    @IntoSet
    fun workload(): BenchmarkWorkload = InstancesBenchmarkWorkload()
}
