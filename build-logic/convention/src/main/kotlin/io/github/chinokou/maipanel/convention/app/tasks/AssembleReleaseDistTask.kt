package io.github.chinokou.maipanel.convention.app.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import javax.inject.Inject

/**
 * 汇总发布产物并调用 `ReleaseManifestGeneratorMain` 生成 `release-manifest.json`
 * 与 `SHA256SUMS.txt`，独占最终发布输出目录。
 */
public abstract class AssembleReleaseDistTask
    @Inject
    constructor(
        private val execOperations: ExecOperations,
    ) : DefaultTask() {
        /** 来自 `stageReleaseDist` 的中间产物目录。 */
        @get:InputDirectory
        @get:PathSensitive(PathSensitivity.RELATIVE)
        public abstract val stagedDistDir: DirectoryProperty

        /** 清单生成工具的类路径（`:core:contract`）。 */
        @get:Classpath
        public abstract val manifestToolClasspath: ConfigurableFileCollection

        @get:Input
        public abstract val releaseChannel: Property<String>

        @get:Input
        public abstract val appVersionName: Property<String>

        @get:Input
        public abstract val baseVersionCode: Property<Int>

        @get:Input
        public abstract val releaseTagName: Property<String>

        @get:Input
        public abstract val releaseRepository: Property<String>

        @get:Input
        public abstract val releaseCommitSha: Property<String>

        /** 最终发布输出目录（默认仓库根 `release-dist/`）。 */
        @get:OutputDirectory
        public abstract val outputDir: DirectoryProperty

        @TaskAction
        public fun assemble() {
            val outDir: File = outputDir.get().asFile
            if (outDir.exists()) {
                outDir.deleteRecursively()
            }
            outDir.mkdirs()

            val stagedRoot: File = stagedDistDir.get().asFile
            stagedRoot
                .listFiles()
                .orEmpty()
                .filter(File::isFile)
                .forEach { file ->
                    file.copyTo(File(outDir, file.name), overwrite = true)
                }

            val cliArgs: List<String> = buildGeneratorArgs(outDir)
            execOperations.javaexec {
                classpath = manifestToolClasspath
                mainClass.set(GENERATOR_MAIN_CLASS)
                args = cliArgs
            }
        }

        private fun buildGeneratorArgs(outDir: File): List<String> =
            buildList {
                add("--channel")
                add(releaseChannel.get())
                add("--version-name")
                add(appVersionName.get())
                add("--version-code")
                add(baseVersionCode.get().toString())
                add("--tag-name")
                add(releaseTagName.get())
                add("--repository")
                add(releaseRepository.get())
                add("--dist-dir")
                add(outDir.absolutePath)
                add("--output-manifest")
                add(File(outDir, "release-manifest.json").absolutePath)
                add("--output-sha256sums")
                add(File(outDir, "SHA256SUMS.txt").absolutePath)
                val commitSha: String = releaseCommitSha.get().trim()
                if (commitSha.isNotEmpty()) {
                    add("--commit-sha")
                    add(commitSha)
                }
            }

        private companion object {
            private const val GENERATOR_MAIN_CLASS: String =
                "io.github.chinokou.maipanel.core.contract.update.ReleaseManifestGeneratorMain"
        }
    }
