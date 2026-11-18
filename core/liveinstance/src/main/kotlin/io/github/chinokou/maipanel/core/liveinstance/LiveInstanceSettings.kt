package io.github.chinokou.maipanel.core.liveinstance

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/**
 * 本机实例工作流的两个路径：MaiBot 源码根与实例目录（docs/ARCHITECTURE.md §13 第 3 条）。
 *
 * 两个路径都来自仓库根 `local.properties`，只在任务执行时读取；缺失时直接失败，不使用默认值。
 */
internal data class LiveInstanceSettings(
    val repositoryRoot: Path,
    val sourceRoot: Path,
    val instanceDirectory: Path,
) {
    internal companion object {
        /**
         * 实例目录在 `local.properties` 中的键。
         */
        const val INSTANCE_DIRECTORY_KEY: String = "maipanel.liveTest.instance"

        /** 源码根在 `local.properties` 中的键。 */
        const val SOURCE_ROOT_KEY: String = "maipanel.liveTest.source"

        /** 读取两个路径并解析为绝对路径。 */
        fun load(repositoryRoot: Path): LiveInstanceSettings {
            val normalizedRepositoryRoot: Path = repositoryRoot.toAbsolutePath().normalize()
            val properties: Properties = readLocalProperties(normalizedRepositoryRoot)
            return LiveInstanceSettings(
                repositoryRoot = normalizedRepositoryRoot,
                sourceRoot = resolve(normalizedRepositoryRoot, properties, SOURCE_ROOT_KEY),
                instanceDirectory = resolve(normalizedRepositoryRoot, properties, INSTANCE_DIRECTORY_KEY),
            )
        }

        /** 只读取实例目录；停止任务不需要源码根。 */
        fun loadInstanceDirectory(repositoryRoot: Path): Path {
            val properties: Properties = readLocalProperties(repositoryRoot)
            return LiveInstanceLayout.checkedInstanceDirectory(repositoryRoot, resolve(repositoryRoot, properties, INSTANCE_DIRECTORY_KEY))
        }

        /** 把键值按仓库根解析为绝对路径；缺失或空白时抛出带键名的错误。 */
        fun resolve(
            repositoryRoot: Path,
            properties: Properties,
            key: String,
        ): Path {
            val value: String = properties.getProperty(key)?.trim().orEmpty()
            check(value.isNotEmpty()) {
                "local.properties 缺少键 $key，文件位置：${repositoryRoot.resolve(LOCAL_PROPERTIES_FILE)}"
            }
            return repositoryRoot.resolve(value).toAbsolutePath().normalize()
        }

        private fun readLocalProperties(repositoryRoot: Path): Properties {
            val file: Path = repositoryRoot.resolve(LOCAL_PROPERTIES_FILE)
            check(Files.isRegularFile(file)) { "找不到 local.properties：$file" }
            return Properties().apply {
                try {
                    Files.newBufferedReader(file).use { reader -> load(reader) }
                } catch (error: IOException) {
                    throw IllegalStateException("读取 local.properties 失败：$file", error)
                }
            }
        }
    }
}

private const val LOCAL_PROPERTIES_FILE: String = "local.properties"

/**
 * 读取仓库根 `local.properties` 指定的 MaiBot 源码根。
 *
 * 工具与 Gradle 任务共用这一份解析：缺键或文件缺失时抛出错误，不使用默认路径。
 */
public fun liveInstanceSourceRoot(repositoryRoot: Path): Path = LiveInstanceSettings.load(repositoryRoot).sourceRoot

/** 读取仓库根 `local.properties` 指定的实例目录。 */
public fun liveInstanceDirectory(repositoryRoot: Path): Path = LiveInstanceSettings.loadInstanceDirectory(repositoryRoot)

/** 返回源码根下 `.venv` 对应的 Python 解释器路径。 */
public fun liveInstancePythonExecutable(sourceRoot: Path): Path = LiveInstanceLayout.pythonExecutable(sourceRoot)
