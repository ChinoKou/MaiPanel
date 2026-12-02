package io.github.chinokou.maipanel.core.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.ui.NavDisplay

public enum class PageChange { Enter, Return, Replace }

public fun interface PageTransitionPolicy {
    public fun transform(change: PageChange): ContentTransform
}

public val LocalPageTransitions: androidx.compose.runtime.ProvidableCompositionLocal<PageTransitionPolicy> =
    staticCompositionLocalOf { PageTransitionPolicy { EnterTransition.None togetherWith ExitTransition.None } }

@Composable
public fun MaiNavDisplay(
    entries: List<NavEntry<NavKey>>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sceneStrategies: List<SceneStrategy<NavKey>> = rememberMaiSceneStrategies(),
) {
    val policy = LocalPageTransitions.current
    NavDisplay(
        entries = entries,
        onBack = onBack,
        sceneStrategies = sceneStrategies,
        modifier = modifier,
        transitionSpec = { policy.transform(PageChange.Enter) },
        popTransitionSpec = { policy.transform(PageChange.Return) },
        predictivePopTransitionSpec = { policy.transform(PageChange.Return) },
    )
}

@Composable
public fun <Page> MaiPageHost(
    targetState: Page,
    label: String,
    direction: (Page, Page) -> PageChange = { _, _ -> PageChange.Replace },
    content: @Composable (Page) -> Unit,
) {
    MaiPageHost(targetState, label, { it }, direction, content)
}

@Composable
public fun <Page, Key> MaiPageHost(
    targetState: Page,
    label: String,
    keyOf: (Page) -> Key,
    direction: (Page, Page) -> PageChange = { _, _ -> PageChange.Replace },
    content: @Composable (Page) -> Unit,
) {
    val policy = LocalPageTransitions.current
    AnimatedContent(
        targetState = targetState,
        contentKey = keyOf,
        transitionSpec = { policy.transform(direction(initialState, targetState)) },
        label = label,
    ) { page ->
        content(page)
    }
}
