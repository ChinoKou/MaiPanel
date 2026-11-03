package io.github.chinokou.maipanel.core.ui.state

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.ui.businessError
import io.github.chinokou.maipanel.core.ui.contractError
import io.github.chinokou.maipanel.core.ui.networkError
import io.github.chinokou.maipanel.core.ui.rateLimitedError
import io.github.chinokou.maipanel.core.ui.sampleRequest
import io.github.chinokou.maipanel.core.ui.validationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration

/** `ApiError` 到界面文案的映射（docs/ARCHITECTURE.md §11.6 第 1 条）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class ErrorPresentationTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun networkShowsConnectionErrorWithRetry() {
        val presentation: ErrorPresentation = networkError.presentation(resources)

        assertEquals("无法连接", presentation.title)
        assertEquals("检查网络与实例地址后重试。", presentation.message)
        assertTrue(presentation.retryable)
        assertFalse(presentation.showsRawData)
    }

    @Test
    fun httpShowsStatusAndServerMessageWithoutRetry() {
        val withMessage: ErrorPresentation =
            ApiError.Http(request = sampleRequest, status = 503, message = "服务不可用").presentation(resources)
        val withoutMessage: ErrorPresentation =
            ApiError.Http(request = sampleRequest, status = 500, message = null).presentation(resources)

        assertEquals("请求失败", withMessage.title)
        assertEquals("状态码 503：服务不可用", withMessage.message)
        assertEquals("状态码 500", withoutMessage.message)
        // 架构 §11.6 的表格只要求显示状态码与服务端消息，重试操作只属于 Network 与 RateLimited。
        assertFalse(withMessage.retryable)
        assertFalse(withoutMessage.retryable)
    }

    @Test
    @Config(qualifiers = "en")
    fun validationUsesSingularFormInEnglish() {
        val error: ApiError =
            ApiError.Validation(
                request = sampleRequest,
                fieldErrors = listOf(FieldError(location = listOf("mode"), message = "required", type = null)),
                message = null,
            )
        val presentation: ErrorPresentation = error.presentation(resources)

        val message: String = checkNotNull(presentation.message)
        assertTrue(message, message.contains("1 field error"))
        assertFalse(message, message.contains("1 field errors"))
    }

    @Test
    fun validationShowsCountAndFieldErrors() {
        val presentation: ErrorPresentation = validationError.presentation(resources)

        assertEquals("输入有误", presentation.title)
        val message: String = checkNotNull(presentation.message)
        assertTrue(message, message.contains("共 2 项字段错误"))
        assertTrue(message, message.contains("mode：必填"))
        assertTrue(message, message.contains("整体无效"))
        assertFalse(presentation.retryable)
        assertFalse(presentation.showsRawData)
    }

    @Test
    fun businessShowsServerMessage() {
        val presentation: ErrorPresentation = businessError.presentation(resources)

        assertEquals("操作未完成", presentation.title)
        assertEquals("服务端拒绝了这次操作", presentation.message)
        assertFalse(presentation.retryable)
    }

    @Test
    fun unauthorizedShowsNothing() {
        val presentation: ErrorPresentation = ApiError.Unauthorized(request = sampleRequest).presentation(resources)

        assertEquals("", presentation.title)
        assertNull(presentation.message)
        assertFalse(presentation.retryable)
        assertFalse(presentation.showsRawData)
    }

    @Test
    fun rateLimitedShowsCountdownTitleAndRetry() {
        val presentation: ErrorPresentation = rateLimitedError(Duration.ofSeconds(30)).presentation(resources)

        assertEquals("请求过于频繁", presentation.title)
        assertNull(presentation.message)
        assertTrue(presentation.retryable)
        assertFalse(presentation.showsRawData)
    }

    @Test
    fun contractShowsMethodAndPathAndRawDataEntry() {
        val presentation: ErrorPresentation = contractError.presentation(resources)

        assertEquals("服务端响应与契约不符", presentation.title)
        assertEquals("GET /api/webui/health", presentation.message)
        assertFalse(presentation.retryable)
        assertTrue(presentation.showsRawData)
    }
}
