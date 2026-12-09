package io.github.chinokou.maipanel.convention.app

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty

/**
 * `:app` 模块的声明式打包、校验与发布分发配置扩展。
 *
 * 约定插件在应用阶段注册此扩展并填充默认策略，`:app` 构建脚本只需声明策略取值即可。
 */
public abstract class MaiPanelAppExtension {
    /** 全部变体共同要求的混淆规则文件，默认 `proguard-rules.pro`。 */
    public abstract val commonProguardFile: RegularFileProperty

    /** 按 buildType 附加要求的混淆规则文件名列表（相对模块目录），例如 `debug -> [proguard-debug.pro]`。 */
    public abstract val extraProguardFilesByBuildType: MapProperty<String, List<String>>

    /** 期望校验的构建变体名称集合，默认 `["debug", "release"]`。 */
    public abstract val expectedVariants: SetProperty<String>

    /** 允许保留的资源语言主标签集合，默认 `["zh", "en"]`。 */
    public abstract val allowedLocaleLanguages: SetProperty<String>

    /** 单 ABI release 安装包体积上限（单位 MiB），默认 `16.0`。 */
    public abstract val releaseAbiSizeLimitMiB: Property<Double>

    /** universal release 安装包体积上限（单位 MiB），默认 `52.0`。 */
    public abstract val releaseUniversalSizeLimitMiB: Property<Double>

    /** 最终发布分发产物输出目录，默认仓库根 `release-dist/`。 */
    public abstract val releaseDistDir: DirectoryProperty
}
