package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CapturedMemoryTest {
    @Test
    fun decodesRealRuntimeAndSchemaFixtures() {
        val runtime =
            ContractJson.decodeFromString<MemoryRuntimeConfigResponseDto>(
                Fixtures.read("memory", "runtime-config-real"),
            )
        assertTrue(runtime.success)

        val schema =
            ContractJson.decodeFromString<MemoryConfigSchemaResponseDto>(
                Fixtures.read("memory", "config-schema-real"),
            )
        assertTrue(schema.success)
        assertNotNull(schema.schema)
        val spaces =
            ContractJson.decodeFromString<MemoryVectorSpacesResponseDto>(
                Fixtures.read("memory", "vector-spaces-real"),
            )
        assertTrue(spaces.success)
    }

    @Test
    fun decodesRealRecordsExploreImportAndTuningFixtures() {
        ContractJson.decodeFromString<MemorySourceListResponseDto>(
            Fixtures.read("memory", "sources-real"),
        )
        ContractJson.decodeFromString<MemoryGraphResponseDto>(
            Fixtures.read("memory", "graph-real"),
        )
        ContractJson.decodeFromString<MemoryProfileListResponseDto>(
            Fixtures.read("memory", "profiles-list-real"),
        )
        ContractJson.decodeFromString<MemoryEpisodeStatusResponseDto>(
            Fixtures.read("memory", "episodes-status-real"),
        )
        ContractJson.decodeFromString<MemoryImportSettingsResponseDto>(
            Fixtures.read("memory", "import-settings-real"),
        )
        ContractJson.decodeFromString<MemoryBundleListResponseDto>(
            Fixtures.read("memory", "bundles-list-real"),
        )
        ContractJson.decodeFromString<MemoryImageStatusResponseDto>(
            Fixtures.read("memory", "images-status-real"),
        )
        ContractJson.decodeFromString<MemoryTuningProfileResponseDto>(
            Fixtures.read("memory", "tuning-profile-real"),
        )
    }
}
