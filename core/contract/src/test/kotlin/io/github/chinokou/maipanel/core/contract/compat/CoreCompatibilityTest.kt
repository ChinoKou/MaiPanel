package io.github.chinokou.maipanel.core.contract.compat

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** [classifyCoreVersion] 与兼容范围的用例。 */
class CoreCompatibilityTest {
    private val min: CoreVersion = version("1.0")
    private val max: CoreVersion = version("2.0")

    @Test
    fun constantsAreOrdered() {
        assertTrue(CoreCompatibility.MIN_SUPPORTED <= CoreCompatibility.MAX_SUPPORTED)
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
    fun excludedMiddleVersion() {
        val excluded: Set<CoreVersion> = setOf(version("1.4.2"))
        assertEquals(CoreSupport.Excluded, classifyCoreVersion(version("1.4.2"), min, max, excluded))
        assertEquals(CoreSupport.Supported, classifyCoreVersion(version("1.4.1"), min, max, excluded))
        assertEquals(CoreSupport.Supported, classifyCoreVersion(version("1.4.3"), min, max, excluded))
    }

    @Test
    fun ruleFormattingAndClassification() {
        val rule =
            CoreCompatibilityRule(
                minSupported = version("1.3.19"),
                maxSupported = version("1.4.5"),
                excludedVersions = setOf(version("1.4.2"), version("1.4.0")),
            )
        assertEquals("1.3.19 – 1.4.5", rule.rangeText())
        assertEquals(listOf("1.4.0", "1.4.2"), rule.sortedExcludedTexts())
        assertEquals(CoreSupport.Excluded, rule.classify(version("1.4.2")))
        assertEquals(CoreSupport.BelowMinimum, rule.classify(version("1.3.18")))
        assertEquals(CoreSupport.Unverified, rule.classify(version("1.5.0")))
        assertTrue(rule.isSupported(version("1.4.3")))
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
