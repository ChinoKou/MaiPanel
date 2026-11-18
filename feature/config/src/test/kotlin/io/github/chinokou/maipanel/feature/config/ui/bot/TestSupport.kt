package io.github.chinokou.maipanel.feature.config.ui.bot

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.BotConfigDto
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaResponseDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.feature.config.domain.ConfigRepository
import io.github.chinokou.maipanel.feature.config.ui.bot.presentation.SettingsCatalog
import io.github.chinokou.maipanel.feature.config.ui.bot.presentation.SettingsCatalogBuilder
import io.github.chinokou.maipanel.feature.config.ui.bot.presentation.SettingsCatalogRules
import io.github.chinokou.maipanel.feature.config.ui.bot.presentation.SettingsTab
import io.github.chinokou.maipanel.feature.config.ui.bot.scope.EditScopeId
import io.github.chinokou.maipanel.feature.config.ui.bot.scope.EditScopeKind
import io.github.chinokou.maipanel.feature.config.ui.bot.scope.EditScopeSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject

/** 测试用真实 schema；读取失败按测试失败处理。 */
internal fun testSchema(): ConfigSchemaDto =
    ContractJson.decodeFromString(ConfigSchemaResponseDto.serializer(), Fixtures.read("config", "bot-schema-real")).schema

/** 测试用完整主配置。 */
internal fun testConfig(): JsonObject =
    ContractJson.decodeFromString(BotConfigDto.serializer(), Fixtures.read("config", "bot-config-full")).config

/** 由真实 schema 生成的目录。 */
internal val testCatalog: SettingsCatalog by lazy {
    SettingsCatalogBuilder.build(schema = testSchema(), rules = SettingsCatalogRules.Default)
}

/** 按页签标识取编辑域的静态结构。 */
internal fun specOf(tabId: String): EditScopeSpec {
    val tab: SettingsTab = requireNotNull(testCatalog.tab(tabId)) { "目录中没有页签：$tabId" }
    val kind: EditScopeKind = requireNotNull(tab.scopeKind) { "页签不构成编辑域：$tabId" }
    return EditScopeSpec(
        id = EditScopeId(tab.id),
        kind = kind,
        tree = tab.tree,
        sections = tab.tree.sectionOrder().toSet(),
        writeScopes = tab.writeScopes,
    )
}

/** 一个测试内的协程作用域；测试结束时取消。 */
internal fun testScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** 字段路径解析。 */
internal fun field(path: String): FieldPath = FieldPath.parse(path)

/** 等待条件成立；超时按测试失败处理。 */
internal fun <T : Any> await(
    description: String,
    timeoutMillis: Long = 5_000,
    condition: () -> T?,
): T {
    val deadline: Long = System.currentTimeMillis() + timeoutMillis
    while (System.currentTimeMillis() < deadline) {
        condition()?.let { value -> return value }
        Thread.sleep(10)
    }
    error("等待超时：$description")
}

/** 建立带基础路由的测试环境：握手、档案、schema、主配置与原文读取。 */
internal fun withConfigEnvironment(
    configBodies: List<String>? = null,
    block: suspend (TestSessionEnvironment) -> Unit,
) = runBlocking {
    val environment = TestSessionEnvironment()
    try {
        environment.routeHandshake()
        environment.seedProfile()
        environment.controller.connect()
        environment.routeBotSchema(body = Fixtures.read("config", "bot-schema-real"))
        if (configBodies == null) {
            environment.routeBotConfig(body = Fixtures.read("config", "bot-config-full"))
        } else {
            environment.routeBotConfigSequence(bodies = configBodies)
        }
        environment.routeBotRaw(body = Fixtures.read("config", "bot-raw"))
        block(environment)
    } finally {
        environment.close()
    }
}

/** 新建一个指向测试环境的仓库。 */
internal fun repositoryOf(environment: TestSessionEnvironment): ConfigRepository = ConfigRepository(environment.controller)
