package io.github.chinokou.maipanel.core.contract.compat

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** [classifyCoreVersion] 与三个兼容常量的用例（docs/ARCHITECTURE.md §3）。 */
class CoreCompatibilityTest {
    private val min: CoreVersion = version("1.0")
    private val max: CoreVersion = version("2.0")

    @Test
    fun constantsAreOrdered() {
        assertTrue(CoreCompatibility.MIN_SUPPORTED <= CoreCompatibility.MAX_SUPPORTED)
        assertTrue(CoreCompatibility.LIVE_TEST_TARGET >= CoreCompatibility.MIN_SUPPORTED)
        assertTrue(CoreCompatibility.LIVE_TEST_TARGET <= CoreCompatibility.MAX_SUPPORTED)
    }

    @Test
    fun belowMinimum() {
        assertEquals(CoreSupport.BelowMinimum, classifyCoreVersion(version("0.9"), min, max))
    }

    @Test
    fun atMinimum() {
        assertEquals(CoreSupport.Supported, classifyCoreVersion(version("1.0"), min, max))
    }

    @Test
    fun withinRange() {
        assertEquals(CoreSupport.Supported, classifyCoreVersion(version("1.5"), min, max))
    }

    @Test
    fun atMaximum() {
        assertEquals(CoreSupport.Supported, classifyCoreVersion(version("2.0"), min, max))
    }

    @Test
    fun aboveMaximum() {
        assertEquals(CoreSupport.Unverified, classifyCoreVersion(version("2.1"), min, max))
    }

    @Test
    fun unparseableIsUnverified() {
        assertEquals(CoreSupport.Unverified, classifyCoreVersion(null, min, max))
    }

    @Test
    fun classifyUsesConstants() {
        assertEquals(CoreSupport.Unverified, CoreCompatibility.classify(null))

        val minimumCopy: CoreVersion =
            requireNotNull(CoreVersion.parse(CoreCompatibility.MIN_SUPPORTED.toString())) {
                "常量 MIN_SUPPORTED 的规范化结果无法解析"
            }
        assertEquals(CoreSupport.Supported, CoreCompatibility.classify(minimumCopy))
    }

    private fun version(text: String): CoreVersion = requireNotNull(CoreVersion.parse(text)) { "无法解析：$text" }
}
