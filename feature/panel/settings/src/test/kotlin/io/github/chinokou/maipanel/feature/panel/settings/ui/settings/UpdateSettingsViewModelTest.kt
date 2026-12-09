package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeAppUpdateChecker
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryUpdateMirrorStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [UpdateSettingsViewModel] 偏好修改、镜像增删改排序、测速自动淡出与重置测试。 */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateSettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun updatesPolicyMirrorsAndAutoClearsProbes() =
        runTest {
            val prefs = InMemoryPreferencesStore()
            val mirrors = InMemoryUpdateMirrorStore()
            val checker = FakeAppUpdateChecker()
            val vm =
                UpdateSettingsViewModel(
                    preferencesStore = prefs,
                    mirrorStore = mirrors,
                    checker = checker,
                    dispatchers =
                        FakeAppDispatchers(
                            io = mainDispatcherRule.testDispatcher,
                            default = mainDispatcherRule.testDispatcher,
                        ),
                )
            runCurrent()

            assertEquals(DefaultUpdateMirrors.BUILT_IN.size, vm.state.value.mirrors.size)
            assertFalse(vm.state.value.canResetMirrors)

            vm.setAutoCheckEnabled(false)
            vm.setChannel(AppUpdateChannel.Nightly)
            runCurrent()
            assertFalse(vm.state.value.autoCheckEnabled)
            assertEquals(AppUpdateChannel.Nightly, vm.state.value.channel)

            assertFalse(vm.saveMirror(existingId = null, name = "非法镜像", urlPrefix = "http://insecure.example/"))
            assertNotNull(vm.state.value.formError)

            assertTrue(vm.saveMirror(existingId = null, name = "proxy.example.com", urlPrefix = "https://proxy.example.com/"))
            runCurrent()
            assertTrue(vm.state.value.canResetMirrors)
            val custom: UpdateMirror =
                assertNotNull(
                    vm.state.value.mirrors
                        .firstOrNull { it.name == "proxy.example.com" },
                )

            vm.probeAllMirrors()
            runCurrent()
            assertTrue(
                vm.state.value.probingMirrorIds
                    .isEmpty(),
            )
            assertTrue(
                vm.state.value.probeResults[custom.id]
                    ?.reachable == true,
            )

            advanceTimeBy(UpdateSettingsViewModel.PROBE_RESULT_TIMEOUT_MS + 1L)
            runCurrent()
            assertNull(vm.state.value.probeResults[custom.id])

            vm.probeMirror(custom.id)
            runCurrent()
            assertTrue(
                vm.state.value.probeResults[custom.id]
                    ?.reachable == true,
            )
            advanceUntilIdle()
            assertNull(vm.state.value.probeResults[custom.id])

            val reversedIds: List<String> =
                vm.state.value.mirrors
                    .map(UpdateMirror::id)
                    .reversed()
            vm.reorderMirrors(reversedIds)
            runCurrent()
            assertEquals(
                reversedIds,
                vm.state.value.mirrors
                    .map(UpdateMirror::id),
            )

            vm.deleteMirror(custom.id)
            runCurrent()
            assertTrue(
                vm.state.value.mirrors
                    .none { it.id == custom.id },
            )

            vm.resetMirrorsToDefaults()
            runCurrent()
            assertFalse(vm.state.value.canResetMirrors)
        }
}
