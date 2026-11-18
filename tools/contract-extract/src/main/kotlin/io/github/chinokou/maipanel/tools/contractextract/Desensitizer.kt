package io.github.chinokou.maipanel.tools.contractextract

import java.nio.file.Path
import java.nio.file.Paths

/**
 * 比对产物的脱敏：抹掉本机绝对路径、凭证形态的字符串与访问令牌取值。
 *
 * 产出的 schema 与 fixture 只保留占位值；写出前用 [findSensitiveMarkers] 再核对一次，
 * 仍能匹配到凭证形态时直接失败。
 */
internal object Desensitizer {
    private const val PLACEHOLDER: String = "<已脱敏>"

    private val HEX_TOKEN: Regex = Regex("\\b[0-9a-fA-F]{64}\\b")
    private val ACCESS_TOKEN_VALUE: Regex = Regex("(\"access_token\"\\s*:\\s*\")[^\"]*(\")")

    fun apply(
        text: String,
        forbiddenPaths: List<Path>,
    ): String {
        var result: String = text
        val userHome: String? = System.getProperty("user.home")
        val paths: Set<String> =
            (forbiddenPaths.map { path -> path.toString() } + listOfNotNull(userHome))
                .flatMap { path -> listOf(path, path.replace('\\', '/'), path.replace("\\", "\\\\")) }
                .filter { path -> path.isNotBlank() }
                .toSet()
        for (path in paths) {
            result = result.replace(path, PLACEHOLDER)
        }
        result = HEX_TOKEN.replace(result, PLACEHOLDER)
        result =
            ACCESS_TOKEN_VALUE.replace(result) { match ->
                match.groupValues[1] + PLACEHOLDER + match.groupValues[2]
            }
        return result
    }

    /** 仍可识别的敏感形态；为空表示脱敏完成。 */
    fun findSensitiveMarkers(text: String): List<String> {
        val markers: MutableList<String> = mutableListOf()
        if (HEX_TOKEN.containsMatchIn(text)) markers += "64 位十六进制串"
        if (text.contains("maibot_session")) markers += "maibot_session"
        val userHome: String? = System.getProperty("user.home")
        if (userHome != null && userHome.isNotBlank() && text.contains(userHome)) markers += "用户主目录路径"
        val accessTokenPattern: Regex = Regex("\"access_token\"\\s*:\\s*\"(?!<)[^\"]+\"")
        if (accessTokenPattern.containsMatchIn(text)) markers += "access_token 取值"
        return markers
    }

    /** 用于报表与测试的本机路径列表；没有用户主目录时只返回传入的路径。 */
    fun commonPaths(): List<Path> = listOfNotNull(System.getProperty("user.home")?.let { home -> Paths.get(home) })
}
