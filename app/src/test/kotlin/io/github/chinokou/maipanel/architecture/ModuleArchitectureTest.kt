package io.github.chinokou.maipanel.architecture

import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertNotEmpty
import io.github.chinokou.maipanel.architecture.SourceFiles.module
import io.github.chinokou.maipanel.architecture.SourceFiles.relativePath
import org.junit.Test

/**
 * 聊天与日志骨架的依赖边界（docs/ARCHITECTURE.md §10.2、§7.2）。
 *
 * 两个模块的骨架只有模块身份与页面骨架，实时数据在后续阶段接入。它们不引用会话与网络类型，
 * 因此也不会发起网络请求。
 */
class ModuleArchitectureTest {
    private val skeletonModules: List<String> = listOf("feature/chat", "feature/journal")

    private val sessionOrNetworkReference: Regex = Regex("\\bcore\\.(session|network)\\.")

    @Test
    fun skeletonModulesArePresent() {
        skeletonModules.forEach { modulePath ->
            SourceFiles.production.filter { file -> file.module == modulePath }.assertNotEmpty(
                additionalMessage = "$modulePath 的检查范围为空",
            )
        }
    }

    @Test
    fun chatAndJournalDoNotReferenceSessionOrNetworkTypes() {
        SourceFiles.production.assertFalse(
            strict = true,
            additionalMessage = "聊天与日志骨架不得引用会话与网络类型，也不发起网络请求",
        ) { file ->
            file.module in skeletonModules && sessionOrNetworkReference.containsMatchIn(file.text)
        }
    }

    @Test
    fun chatAndJournalDoNotDeclareNetworkEntryPoints() {
        SourceFiles.production.assertFalse(
            strict = true,
            additionalMessage = "聊天与日志骨架不得声明调用 contract 声明的 Repository 或 Api 入口",
        ) { file ->
            file.module.isSkeleton() &&
                (
                    file.relativePath.substringAfterLast('/').startsWith("Api") ||
                        file.relativePath.substringAfterLast('/').startsWith("Repository")
                )
        }
    }

    private fun String?.isSkeleton(): Boolean = this in skeletonModules
}
