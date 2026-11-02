package io.github.chinokou.maipanel.core.security

/**
 * 读取凭证原值的准入注解（docs/ARCHITECTURE.md R5、§5.4 第 3 条）。
 *
 * 标注读取凭证原值的函数。准入只允许出现在 `core:security`、`core:network`、`core:session`、
 * `app/platform/security` 与 §9.2 的凭证展示页面，由架构测试检查。
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
public annotation class ExposedSecretApi
