package io.github.chinokou.maipanel.core.ui.json

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.chinokou.maipanel.core.common.json.MaiJsonNode
import io.github.chinokou.maipanel.core.common.json.PrimitiveKind
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * JSON 树（docs/ARCHITECTURE.md §7.4 第 2 条、§11.6 第 9 条）。
 *
 * 懒展开：只渲染当前展开路径下的节点；容器行可展开与收起。搜索键与值，搜索时自动展开命中节点的
 * 祖先。键名（忽略大小写）属于 [maskedKeys] 的值默认遮蔽，点按「显示」后可见；遮蔽值的复制按钮在
 * 显示之前不可用。复制经 `onCopy` 交给调用方的敏感剪贴板。
 *
 * @param root 根节点。
 * @param maskedKeys 需要遮蔽的键名集合。
 * @param modifier 修饰符。
 * @param onCopy 复制回调：第一个参数是剪贴板用途说明，第二个参数是复制的文字。
 */
@Composable
public fun MaiJsonTree(
    root: MaiJsonNode,
    maskedKeys: Set<String> = JsonMaskedKeys.default,
    modifier: Modifier = Modifier,
    onCopy: (label: String, text: String) -> Unit,
) {
    var query: String by rememberSaveable { mutableStateOf("") }
    var expandedPaths: Set<String> by rememberSaveable(stateSaver = PathSetSaver) { mutableStateOf(emptySet()) }
    // 响应换新后路径的“已显示”状态没有意义：以 root 为输入，重新从全部遮蔽开始。
    var revealedPaths: Set<String> by
        rememberSaveable(root, stateSaver = PathSetSaver) { mutableStateOf(emptySet()) }
    val rows: List<JsonTreeRow> =
        remember(root, query, expandedPaths, revealedPaths, maskedKeys) {
            visibleRows(
                root = root,
                query = query.trim(),
                expandedPaths = expandedPaths,
                revealedPaths = revealedPaths,
                maskedKeys = maskedKeys,
            )
        }
    val pathLabel: String = stringResource(R.string.mai_json_copy_path_label)
    val valueLabel: String = stringResource(R.string.mai_json_copy_value_label)
    Column(modifier = modifier.fillMaxWidth()) {
        MaiTextField(
            value = query,
            onValueChange = { value -> query = value },
            label = stringResource(R.string.mai_json_search_hint),
            modifier = Modifier.padding(MaiSpacing.page).testTag(MaiJsonTestTags.SEARCH),
        )
        if (rows.isEmpty()) {
            MaiText(
                text = stringResource(R.string.mai_json_search_empty),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.padding(MaiSpacing.page),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                items(items = rows, key = { row -> row.path }) { row ->
                    JsonTreeRowView(
                        row = row,
                        pathLabel = pathLabel,
                        valueLabel = valueLabel,
                        onToggle = { path -> expandedPaths = expandedPaths.toggle(path) },
                        onReveal = { path -> revealedPaths = revealedPaths + path },
                        onCopy = onCopy,
                    )
                }
            }
        }
    }
}

@Composable
private fun JsonTreeRowView(
    row: JsonTreeRow,
    pathLabel: String,
    valueLabel: String,
    onToggle: (String) -> Unit,
    onReveal: (String) -> Unit,
    onCopy: (label: String, text: String) -> Unit,
) {
    val valueText: String = row.displayText(maskedText = stringResource(R.string.mai_json_masked_value))
    val stateText: String? =
        if (row.hasChildren) {
            stringResource(if (row.expanded) R.string.mai_json_expanded else R.string.mai_json_collapsed)
        } else {
            null
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = row.hasChildren && !row.masked, role = Role.Button) { onToggle(row.path) }
                .then(
                    if (stateText != null) {
                        Modifier.semantics { stateDescription = stateText }
                    } else {
                        Modifier
                    },
                ).testTag(MaiJsonTestTags.node(row.path)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(MaiSpacing.inline * row.depth))
        if (row.hasChildren) {
            MaiIcon(
                ref = if (row.expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                contentDescription = null,
            )
        }
        MaiText(
            text = row.labelText() + valueText,
            role = MaiTextRole.Code,
            modifier = Modifier.weight(1f),
        )
        if (row.masked) {
            MaiIconButton(
                icon = MaiIcons.Status.info,
                contentDescription = stringResource(R.string.mai_json_reveal),
                onClick = { onReveal(row.path) },
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                modifier = Modifier.testTag(MaiJsonTestTags.reveal(row.path)),
            )
        }
        MaiIconButton(
            icon = MaiIcons.Action.copy,
            contentDescription = stringResource(R.string.mai_json_copy_path_description, row.path),
            onClick = { onCopy(pathLabel, row.path) },
            size = MaiButtonSize.Small,
            style = MaiButtonStyle.Text,
            modifier = Modifier.testTag(MaiJsonTestTags.copyPath(row.path)),
        )
        val primitive: MaiJsonNode.Primitive? = row.node as? MaiJsonNode.Primitive
        if (primitive != null) {
            MaiIconButton(
                icon = MaiIcons.Action.copy,
                contentDescription = stringResource(R.string.mai_json_copy_value_description, row.path),
                onClick = { onCopy(valueLabel, primitive.text) },
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
                enabled = !row.masked,
                modifier = Modifier.testTag(MaiJsonTestTags.copyValue(row.path)),
            )
        }
    }
}

/** 一条可见的树行。 */
private data class JsonTreeRow(
    val path: String,
    val key: String?,
    val node: MaiJsonNode,
    val depth: Int,
    val expanded: Boolean,
    val masked: Boolean,
    val hasChildren: Boolean,
) {
    /** 键与值的显示文字；根节点没有键。 */
    fun labelText(): String = if (key == null) "" else "$key: "

    /** 值一侧的显示文字。 */
    fun displayText(maskedText: String): String =
        when (node) {
            is MaiJsonNode.Object -> {
                if (masked) maskedText else "{ ${node.entries.size} 项 }"
            }

            is MaiJsonNode.Array -> {
                if (masked) maskedText else "[ ${node.items.size} 项 ]"
            }

            is MaiJsonNode.Primitive -> {
                when {
                    masked -> maskedText
                    node.kind == PrimitiveKind.String -> "\"${node.text}\""
                    else -> node.text
                }
            }
        }
}

/** 展开或收起一个路径。 */
private fun Set<String>.toggle(path: String): Set<String> = if (path in this) this - path else this + path

/** 路径集合在进程重建后恢复；Bundle 只保存字符串列表。 */
private val PathSetSaver: Saver<Set<String>, Any> =
    listSaver(
        save = { paths -> paths.toList() },
        restore = { saved -> saved.toSet() },
    )

/** 打开 JSON 树测试用的节点标记。 */
internal object MaiJsonTestTags {
    /** 搜索框。 */
    const val SEARCH: String = "mai-json-search"

    /** 一个节点的行。 */
    fun node(path: String): String = "mai-json-node-$path"

    /** 复制路径的按钮。 */
    fun copyPath(path: String): String = "mai-json-copy-path-$path"

    /** 复制值的按钮。 */
    fun copyValue(path: String): String = "mai-json-copy-value-$path"

    /** 显示遮蔽值的按钮。 */
    fun reveal(path: String): String = "mai-json-reveal-$path"
}

/**
 * 计算当前可见的行。
 *
 * 搜索时只保留命中节点与它们的祖先，容器因此自动展开；没有搜索时按展开路径生成。
 */
private fun visibleRows(
    root: MaiJsonNode,
    query: String,
    expandedPaths: Set<String>,
    revealedPaths: Set<String>,
    maskedKeys: Set<String>,
): List<JsonTreeRow> {
    val rows: MutableList<JsonTreeRow> = mutableListOf()
    if (query.isNotEmpty()) {
        val visiblePaths: Set<String> =
            searchVisiblePaths(root = root, query = query, revealedPaths = revealedPaths, maskedKeys = maskedKeys)
        collectRows(
            node = root,
            path = JSON_ROOT_PATH,
            key = null,
            depth = 0,
            expandedPaths = visiblePaths,
            visiblePaths = visiblePaths,
            revealedPaths = revealedPaths,
            maskedKeys = maskedKeys,
            rows = rows,
        )
        return rows
    }
    collectRows(
        node = root,
        path = JSON_ROOT_PATH,
        key = null,
        depth = 0,
        expandedPaths = expandedPaths,
        visiblePaths = null,
        revealedPaths = revealedPaths,
        maskedKeys = maskedKeys,
        rows = rows,
    )
    return rows
}

private fun collectRows(
    node: MaiJsonNode,
    path: String,
    key: String?,
    depth: Int,
    expandedPaths: Set<String>,
    visiblePaths: Set<String>?,
    revealedPaths: Set<String>,
    maskedKeys: Set<String>,
    rows: MutableList<JsonTreeRow>,
) {
    if (visiblePaths != null && path !in visiblePaths) {
        return
    }
    val masked: Boolean = key != null && key.isMasked(maskedKeys) && path !in revealedPaths
    val hasChildren: Boolean = node.hasChildren() && !masked
    val expanded: Boolean =
        hasChildren &&
            ((visiblePaths == null && path in expandedPaths) || (visiblePaths != null && path in visiblePaths))
    rows +=
        JsonTreeRow(
            path = path,
            key = key,
            node = node,
            depth = depth,
            expanded = expanded,
            masked = masked,
            hasChildren = hasChildren,
        )
    if (!expanded) {
        return
    }
    if (node is MaiJsonNode.Object) {
        node.entries.forEach { entry ->
            collectRows(
                node = entry.value,
                path = objectChildPath(parent = path, key = entry.key),
                key = entry.key,
                depth = depth + 1,
                expandedPaths = expandedPaths,
                visiblePaths = visiblePaths,
                revealedPaths = revealedPaths,
                maskedKeys = maskedKeys,
                rows = rows,
            )
        }
    } else if (node is MaiJsonNode.Array) {
        node.items.forEachIndexed { index, item ->
            collectRows(
                node = item,
                path = path + "[" + index + "]",
                key = null,
                depth = depth + 1,
                expandedPaths = expandedPaths,
                visiblePaths = visiblePaths,
                revealedPaths = revealedPaths,
                maskedKeys = maskedKeys,
                rows = rows,
            )
        }
    }
}

/** 搜索命中的路径集合：命中节点与祖先；遮蔽的容器不遍历子节点。 */
private fun searchVisiblePaths(
    root: MaiJsonNode,
    query: String,
    revealedPaths: Set<String>,
    maskedKeys: Set<String>,
): Set<String> {
    val visible: MutableSet<String> = mutableSetOf()

    fun visit(
        node: MaiJsonNode,
        path: String,
        key: String?,
    ): Boolean {
        val masked: Boolean = key != null && key.isMasked(maskedKeys) && path !in revealedPaths
        val matches: Boolean =
            key?.contains(query, ignoreCase = true) == true ||
                (node is MaiJsonNode.Primitive && node.text.contains(query, ignoreCase = true))
        var childMatches: Boolean = false
        if (!masked) {
            if (node is MaiJsonNode.Object) {
                node.entries.forEach { entry ->
                    if (visit(node = entry.value, path = objectChildPath(parent = path, key = entry.key), key = entry.key)) {
                        childMatches = true
                    }
                }
            } else if (node is MaiJsonNode.Array) {
                node.items.forEachIndexed { index, item ->
                    if (visit(node = item, path = path + "[" + index + "]", key = null)) {
                        childMatches = true
                    }
                }
            }
        }
        if (matches || childMatches) {
            visible += path
        }
        return matches || childMatches
    }
    visit(node = root, path = JSON_ROOT_PATH, key = null)
    return visible
}

private fun MaiJsonNode.hasChildren(): Boolean =
    when (this) {
        is MaiJsonNode.Object -> entries.isNotEmpty()
        is MaiJsonNode.Array -> items.isNotEmpty()
        is MaiJsonNode.Primitive -> false
    }

private fun String.isMasked(maskedKeys: Set<String>): Boolean = maskedKeys.any { maskedKey -> maskedKey.equals(this, ignoreCase = true) }

/**
 * 对象子节点的路径：标识符写成 `.key`，其余写成 `["key"]`（JSON 字符串转义）。
 *
 * 路径同时是 `LazyColumn` 的键，必须唯一：键名本身带点号或方括号时，点号形式会与嵌套路径重合。
 */
private fun objectChildPath(
    parent: String,
    key: String,
): String = if (JSON_PATH_IDENTIFIER.matches(key)) "$parent.$key" else "$parent[${quotedKey(key)}]"

/** 把键名写成 JSON 字符串字面量；控制字符写成 `\u` 转义。 */
private fun quotedKey(key: String): String =
    buildString {
        append('"')
        key.forEach { character ->
            when (character) {
                '\\' -> {
                    append("\\\\")
                }

                '"' -> {
                    append("\\\"")
                }

                '\n' -> {
                    append("\\n")
                }

                '\r' -> {
                    append("\\r")
                }

                '\t' -> {
                    append("\\t")
                }

                else -> {
                    if (character < ' ') {
                        append("\\u")
                        append(character.code.toString(16).padStart(4, '0'))
                    } else {
                        append(character)
                    }
                }
            }
        }
        append('"')
    }

/** 可以写成 JSONPath 点号形式的键名。 */
private val JSON_PATH_IDENTIFIER: Regex = Regex("[A-Za-z_][A-Za-z0-9_]*")

/** 根节点的路径。 */
internal const val JSON_ROOT_PATH: String = "\$"

@MaiPreviews
@Composable
private fun MaiJsonTreePreview() {
    MaiPreviewSurface {
        MaiJsonTree(
            root =
                MaiJsonNode.Object(
                    entries =
                        listOf(
                            MaiJsonNode.Object.Entry(
                                key = "token",
                                value = MaiJsonNode.Primitive(text = "secret-value", kind = PrimitiveKind.String),
                            ),
                            MaiJsonNode.Object.Entry(
                                key = "model.name",
                                value = MaiJsonNode.Primitive(text = "gpt-4.1", kind = PrimitiveKind.String),
                            ),
                            MaiJsonNode.Object.Entry(
                                key = "usage",
                                value =
                                    MaiJsonNode.Object(
                                        entries =
                                            listOf(
                                                MaiJsonNode.Object.Entry(
                                                    key = "total",
                                                    value = MaiJsonNode.Primitive(text = "1024", kind = PrimitiveKind.Number),
                                                ),
                                            ),
                                    ),
                            ),
                        ),
                ),
            onCopy = { _, _ -> },
        )
    }
}
