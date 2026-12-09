package io.github.chinokou.maipanel.convention.app

import com.android.build.api.dsl.ApplicationExtension
import io.github.chinokou.maipanel.convention.externalSetting
import io.github.chinokou.maipanel.convention.resolvePathFromRoot
import org.gradle.api.Project
import java.io.File

/**
 * 负责解析 release 签名材料并在 `androidComponents.finalizeDsl` 阶段装配 `signingConfigs`。
 *
 * 签名材料按 `-P` 属性、环境变量与 `local.properties` 顺序读取；四项齐全时挂载 release 签名配置。
 */
internal fun Project.configureReleaseSigning(extension: ApplicationExtension) {
    val storeFileRaw: String? = externalSetting("maipanel.releaseStoreFile", "MAIPANEL_RELEASE_STORE_FILE").orNull
    val storePasswordValue: String? =
        externalSetting("maipanel.releaseStorePassword", "MAIPANEL_RELEASE_STORE_PASSWORD").orNull
    val keyAliasValue: String? = externalSetting("maipanel.releaseKeyAlias", "MAIPANEL_RELEASE_KEY_ALIAS").orNull
    val keyPasswordValue: String? =
        externalSetting("maipanel.releaseKeyPassword", "MAIPANEL_RELEASE_KEY_PASSWORD").orNull

    val missingKeys: List<String> =
        buildList {
            if (storeFileRaw == null) add("maipanel.releaseStoreFile")
            if (storePasswordValue == null) add("maipanel.releaseStorePassword")
            if (keyAliasValue == null) add("maipanel.releaseKeyAlias")
            if (keyPasswordValue == null) add("maipanel.releaseKeyPassword")
        }

    if (missingKeys.isNotEmpty()) {
        logger.lifecycle("release 未签名：缺少 ${missingKeys.joinToString()}。")
        return
    }

    val resolvedStoreFile: File = resolvePathFromRoot(checkNotNull(storeFileRaw))
    val releaseSigning =
        extension.signingConfigs.maybeCreate("release").apply {
            storeFile = resolvedStoreFile
            storePassword = checkNotNull(storePasswordValue)
            keyAlias = checkNotNull(keyAliasValue)
            keyPassword = checkNotNull(keyPasswordValue)
        }
    extension.buildTypes.getByName("release").signingConfig = releaseSigning
}
