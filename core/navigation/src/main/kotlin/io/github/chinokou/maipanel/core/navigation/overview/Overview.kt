package io.github.chinokou.maipanel.core.navigation.overview

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 概览目的地（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 概览是顶层目的地，不进入功能目录，不提供 `AreaDescriptor`。
 */
@Serializable
public data object Overview : Destination
