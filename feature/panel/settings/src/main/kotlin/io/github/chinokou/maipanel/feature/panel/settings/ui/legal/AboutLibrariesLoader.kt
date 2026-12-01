package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import android.content.Context
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import com.mikepenz.aboutlibraries.util.withContext

/**
 * 读取并缓存由 AboutLibraries 构建插件随包生成的开源许可清单（docs/ARCHITECTURE.md §11.5）。
 */
internal object AboutLibrariesLoader {
    @Volatile
    private var cached: Libs? = null

    /** 从应用 raw 资源读取开源许可清单；首次读取后缓存于内存。 */
    fun load(context: Context): Libs {
        cached?.let { existing -> return existing }
        val loaded: Libs = Libs.Builder().withContext(context).build()
        cached = loaded
        return loaded
    }

    /** 将 AboutLibraries 模型按资产资源、原生组件与运行时开源库整理为列表状态。 */
    fun toPageState(
        libs: Libs,
        unknownLicenseLabel: String,
    ): LicensePageUiState {
        val assets: MutableList<LegalEntryUi> = mutableListOf()
        val nativeLibs: MutableList<LegalEntryUi> = mutableListOf()
        val runtime: MutableList<LegalEntryUi> = mutableListOf()

        libs.libraries.forEach { library ->
            val entry: LegalEntryUi = library.toEntryUi(unknownLicenseLabel)
            when {
                library.uniqueId.startsWith(ASSET_PREFIX) ||
                    library.uniqueId.startsWith(FONT_PREFIX) ||
                    library.uniqueId.startsWith(ICON_PREFIX) -> {
                    assets += entry
                }

                library.uniqueId.startsWith(NATIVE_PREFIX) -> {
                    nativeLibs += entry
                }

                else -> {
                    runtime += entry
                }
            }
        }

        return LicensePageUiState(
            assets = assets.sortedBy { item -> item.name.lowercase() },
            nativeLibs = nativeLibs.sortedBy { item -> item.name.lowercase() },
            runtime = runtime.sortedBy { item -> item.name.lowercase() },
        )
    }

    /** 根据条目唯一标识构造许可详情状态；找不到对应条目时返回 [LicenseTextUiState.Missing]。 */
    fun toDetailState(
        libs: Libs,
        libraryId: String,
    ): LicenseTextUiState {
        val library: Library =
            libs.libraries.firstOrNull { candidate -> candidate.uniqueId == libraryId }
                ?: return LicenseTextUiState.Missing(libraryId = libraryId)

        val developers: String? =
            library.developers
                .mapNotNull { developer -> developer.name?.trim()?.takeIf { name -> name.isNotEmpty() } }
                .distinct()
                .joinToString(separator = " / ")
                .ifEmpty {
                    library.organization
                        ?.name
                        ?.trim()
                        ?.takeIf { name -> name.isNotEmpty() }
                }

        val documents: List<LicenseDocumentUi> =
            library.licenses.map { license: License ->
                LicenseDocumentUi(
                    name = license.name,
                    spdxId = license.spdxId?.takeIf { id -> id.isNotBlank() },
                    url = license.url?.takeIf { link -> link.isNotBlank() },
                    content = license.licenseContent?.trim()?.takeIf { text -> text.isNotEmpty() },
                )
            }

        return LicenseTextUiState.Content(
            libraryId = library.uniqueId,
            name = library.name,
            version = library.artifactVersion?.trim()?.takeIf { ver -> ver.isNotEmpty() },
            author = developers,
            description = library.description?.trim()?.takeIf { desc -> desc.isNotEmpty() },
            website = library.website?.trim()?.takeIf { link -> link.isNotEmpty() },
            documents = documents,
        )
    }

    private fun Library.toEntryUi(unknownLicenseLabel: String): LegalEntryUi {
        val licenseNames: String =
            licenses
                .map { license -> license.name.trim() }
                .filter { label -> label.isNotEmpty() }
                .distinct()
                .joinToString(separator = " · ")
                .ifEmpty { unknownLicenseLabel }
        val version: String? = artifactVersion?.trim()?.takeIf { value -> value.isNotEmpty() }
        val author: String? =
            developers
                .firstOrNull { developer -> !developer.name.isNullOrBlank() }
                ?.name
                ?.trim()
                ?: organization?.name?.trim()?.takeIf { value -> value.isNotEmpty() }
        return LegalEntryUi(
            libraryId = uniqueId,
            name = name,
            version = version,
            author = author,
            licenseName = licenseNames,
        )
    }

    private const val ASSET_PREFIX: String = "maipanel.asset:"
    private const val FONT_PREFIX: String = "maipanel.font:"
    private const val ICON_PREFIX: String = "maipanel.icon:"
    private const val NATIVE_PREFIX: String = "maipanel.native:"
}
