package io.github.chinokou.maipanel.convention.app.tasks

import com.android.build.api.variant.BuiltArtifact
import com.android.build.api.variant.BuiltArtifacts
import com.android.build.api.variant.BuiltArtifactsLoader
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * 归集发布安装包与原生库校验文件至独立中间目录（供 `:app:assembleReleaseDist` 消费）。
 *
 * 与最终 `release-dist/` 目录隔离，避免下游任务写入清单与校验和时污染本任务输出目录。
 */
public abstract class StageReleaseDistTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val releaseApkDir: DirectoryProperty

    @get:Internal
    public abstract val builtArtifactsLoader: Property<BuiltArtifactsLoader>

    /** 来自 `stageEasytierJniLibsRelease` 任务的整理结果目录，自动串联任务图依赖。 */
    @get:Optional
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val stagedEasytierDir: DirectoryProperty

    @get:Input
    public abstract val targetAbis: ListProperty<String>

    @get:Input
    public abstract val apkFilePrefix: Property<String>

    @get:OutputDirectory
    public abstract val outputDir: DirectoryProperty

    @TaskAction
    public fun stage() {
        val outDir: File = outputDir.get().asFile
        if (outDir.exists()) {
            outDir.deleteRecursively()
        }
        outDir.mkdirs()

        val loaded: BuiltArtifacts =
            builtArtifactsLoader.get().load(releaseApkDir.get())
                ?: throw GradleException("无法从 ${releaseApkDir.get().asFile.absolutePath} 加载 release APK 元数据")
        val artifactsByTarget: Map<String, BuiltArtifact> =
            loaded.elements
                .mapNotNull { artifact ->
                    artifact.resolveAbiTarget()?.let { target -> target to artifact }
                }.toMap()

        val prefix: String = apkFilePrefix.get()
        val orderedTargets: List<String> = targetAbis.get() + UNIVERSAL_ABI_KEY

        orderedTargets.forEach { target ->
            val artifact: BuiltArtifact =
                artifactsByTarget[target]
                    ?: throw GradleException("未在 ${releaseApkDir.get().asFile.absolutePath} 中找到 $target 的 release APK")
            val src = File(artifact.outputFile)
            if (!src.isFile) {
                throw GradleException("release APK 文件不存在：${src.absolutePath}")
            }
            val isUnsigned: Boolean = src.name.endsWith("-unsigned.apk")
            val destName: String =
                if (isUnsigned) {
                    "$prefix-$target-unsigned.apk"
                } else {
                    "$prefix-$target.apk"
                }
            src.copyTo(File(outDir, destName), overwrite = true)
        }

        val jniRoot: File? = stagedEasytierDir.orNull?.asFile
        if (jniRoot != null && jniRoot.isDirectory) {
            val lines: List<String> =
                targetAbis.get().mapNotNull { abi ->
                    val soFile = File(File(jniRoot, abi), StageEasytierJniLibsTask.SO_NAME)
                    if (soFile.isFile) {
                        "${sha256Hex(soFile)}  $abi/${StageEasytierJniLibsTask.SO_NAME}"
                    } else {
                        null
                    }
                }
            if (lines.isNotEmpty()) {
                File(outDir, "EASYTIER_SHA256SUMS.txt").writeText(lines.joinToString("\n", postfix = "\n"))
            }
        }
        logger.lifecycle("已归集 ${orderedTargets.size} 个 release APK 至 ${outDir.absolutePath}")
    }
}
