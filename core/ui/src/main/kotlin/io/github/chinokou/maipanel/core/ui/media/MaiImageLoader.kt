package io.github.chinokou.maipanel.core.ui.media

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.request.bitmapConfig

/**
 * 图片加载器（docs/ARCHITECTURE.md §11.6 第 11 条、§12）。
 *
 * 包一层 Coil 的 [ImageLoader]：`Mai*` 组件的公开签名只使用 Compose 基础类型与本项目类型（R10），
 * 构造只允许 `core:ui` 内部与 `rememberMaiImageLoader`，测试经 [LocalMaiImageLoader] 注入替身。
 */
public class MaiImageLoader internal constructor(
    internal val imageLoader: ImageLoader,
)

/**
 * 当前组合的图片加载器。
 *
 * 由页面在组合中提供；没有提供时读取默认值属于装配缺陷，抛出 `IllegalStateException`。
 */
public val LocalMaiImageLoader: ProvidableCompositionLocal<MaiImageLoader> =
    staticCompositionLocalOf {
        throw IllegalStateException("页面必须提供 MaiImageLoader（docs/ARCHITECTURE.md §11.6）")
    }

private val sharedLock: Any = Any()

private var sharedImageLoader: MaiImageLoader? = null

/**
 * 取得进程内共享的图片加载器（docs/ARCHITECTURE.md §11.6 第 11 条）。
 *
 * 内联字节只需要 `coil-compose`，不引入网络构件。当前 Coil 版本的 `ImageLoader.Builder` 没有
 * `allowHardware`；API 26 及以上的默认位图配置是 `HARDWARE`，这里改为 `ARGB_8888`，Roborazzi 的
 * 软件画布才能绘制解码结果。生产代码不读 Coil 的单例加载器。
 */
@Composable
public fun rememberMaiImageLoader(): MaiImageLoader {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        synchronized(sharedLock) {
            sharedImageLoader ?: MaiImageLoader(
                imageLoader =
                    ImageLoader
                        .Builder(context)
                        .bitmapConfig(Bitmap.Config.ARGB_8888)
                        .build(),
            ).also { loader -> sharedImageLoader = loader }
        }
    }
}
