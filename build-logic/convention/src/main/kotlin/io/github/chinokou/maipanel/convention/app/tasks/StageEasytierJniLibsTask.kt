package io.github.chinokou.maipanel.convention.app.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * 按需将外部目录中的 `libeasytier_android_jni.so` 整理至构建目录作为变体 `jniLibs` 输入，
 * 避免在源码树提交或复制原生二进制，同时过滤构建产物目录内的多余中间库。
 */
public abstract class StageEasytierJniLibsTask : DefaultTask() {
    /** 参与增量检查的原生库输入文件集合（仅匹配各目标 ABI 下的 `libeasytier_android_jni.so`）。 */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val inputNativeLibraries: ConfigurableFileCollection

    /** 期望支持的全部目标 ABI 列表。 */
    @get:Input
    public abstract val targetAbis: ListProperty<String>

    /** 是否强制要求全部目标 ABI 均齐备（发布构建开启）。 */
    @get:Input
    public abstract val requireAllAbis: Property<Boolean>

    /** 配置的外部原生库根目录描述，仅用于诊断提示。 */
    @get:Input
    public abstract val configuredRootHint: Property<String>

    /** 整理后的变体 `jniLibs` 输出目录。 */
    @get:OutputDirectory
    public abstract val outputDir: DirectoryProperty

    @TaskAction
    public fun stage() {
        val outRoot: File = outputDir.get().asFile
        if (outRoot.exists()) {
            outRoot.deleteRecursively()
        }
        outRoot.mkdirs()

        val abis: List<String> = targetAbis.get()
        val foundByAbi: MutableMap<String, File> = linkedMapOf()
        inputNativeLibraries.files
            .filter { file -> file.isFile && file.name == SO_NAME }
            .forEach { file ->
                val abi: String? = file.parentFile?.name
                if (abi != null && abi in abis) {
                    foundByAbi[abi] = file
                }
            }

        val missingAbis: List<String> = abis.filterNot { abi -> abi in foundByAbi }
        if (requireAllAbis.getOrElse(false) && missingAbis.isNotEmpty()) {
            throw GradleException(
                "缺少 EasyTier JNI 原生库，缺失 ABI：$missingAbis；" +
                    "当前配置目录：${configuredRootHint.get().ifBlank { "未配置" }}。" +
                    "请通过 -Pmaipanel.easytierJniLibsDir、环境变量 MAIPANEL_EASYTIER_JNILIBS_DIR " +
                    "或 local.properties 的 maipanel.easytierJniLibsDir 提供全部目标 ABI 的 $SO_NAME。",
            )
        }

        foundByAbi.forEach { (abi, sourceFile) ->
            val abiDir = File(outRoot, abi)
            abiDir.mkdirs()
            sourceFile.copyTo(File(abiDir, SO_NAME), overwrite = true)
        }

        if (foundByAbi.isEmpty()) {
            logger.lifecycle("未注入 EasyTier JNI 原生库（当前目录：${configuredRootHint.get().ifBlank { "未配置" }}），仅影响远程隧道运行期能力。")
        } else {
            logger.lifecycle("已注入 EasyTier JNI 原生库 ABI：${foundByAbi.keys.sorted()}（缺失：$missingAbis）")
        }
    }

    public companion object {
        public const val SO_NAME: String = "libeasytier_android_jni.so"
    }
}
