package io.github.chinokou.maipanel.core.ui.json

/** 默认遮蔽的凭证类键（docs/ARCHITECTURE.md §11.6 第 9 条）。 */
public object JsonMaskedKeys {
    /** 常见的凭证字段名；键名比较忽略大小写。 */
    public val default: Set<String> =
        setOf(
            "token",
            "access_token",
            "api_key",
            "password",
            "secret",
            "cookie",
            "authorization",
            "new_token",
        )
}
