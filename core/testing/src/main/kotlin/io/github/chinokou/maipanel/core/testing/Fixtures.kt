package io.github.chinokou.maipanel.core.testing

import java.io.InputStream

/**
 * fixtures 读取器（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 资源放在本模块的 `src/main/resources/fixtures/<领域>/<名称>.json`，
 * 各模块的测试经 `testImplementation(project(":core:testing"))` 读取。
 */
public object Fixtures {
    /** 按 UTF-8 读出全部文本；资源不存在时抛出 [IllegalArgumentException]，信息含资源路径。 */
    public fun read(
        domain: String,
        name: String,
    ): String {
        val path: String = "/fixtures/$domain/$name.json"
        val stream: InputStream =
            Fixtures::class.java.getResourceAsStream(path)
                ?: throw IllegalArgumentException("fixtures 资源不存在：$path")
        return stream.bufferedReader(Charsets.UTF_8).use { reader -> reader.readText() }
    }
}
