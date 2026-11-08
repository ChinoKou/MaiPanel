package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphSearchItemDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphSearchItemKind
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleItemDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleState
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorPoolMode
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorPoolsDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorSpaceDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorSpaceState
import io.github.chinokou.maipanel.core.contract.memory.configuredModeKind
import io.github.chinokou.maipanel.core.contract.memory.effectiveModeKind
import io.github.chinokou.maipanel.core.contract.memory.kind
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryGraphSearchItemKind
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryLifecycleState
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryVectorPoolMode
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryVectorSpaceState
import io.github.chinokou.maipanel.core.contract.memory.stateKind
import org.junit.Test
import kotlin.test.assertEquals

/** 记忆域第二组枚举归一用例（docs/ARCHITECTURE.md §2 第 6 条）。 */
class MemoryGraphParserTest {
    @Test
    fun graphSearchItemKindKnownValues() {
        assertEquals(MemoryGraphSearchItemKind.Entity, parseMemoryGraphSearchItemKind("entity"))
        assertEquals(MemoryGraphSearchItemKind.Relation, parseMemoryGraphSearchItemKind("relation"))
        assertEquals(MemoryGraphSearchItemKind.Entity, parseMemoryGraphSearchItemKind("ENTITY"))
        assertEquals(MemoryGraphSearchItemKind.Relation, parseMemoryGraphSearchItemKind("Relation"))
        assertEquals(
            MemoryGraphSearchItemKind.Entity,
            MemoryGraphSearchItemDto(type = "entity").kind(),
        )
    }

    @Test
    fun graphSearchItemKindUnknownValues() {
        assertEquals(MemoryGraphSearchItemKind.Unknown, parseMemoryGraphSearchItemKind(null))
        assertEquals(MemoryGraphSearchItemKind.Unknown, parseMemoryGraphSearchItemKind(""))
        assertEquals(MemoryGraphSearchItemKind.Unknown, parseMemoryGraphSearchItemKind("episode"))
        assertEquals(MemoryGraphSearchItemKind.Unknown, MemoryGraphSearchItemDto().kind())
    }

    @Test
    fun vectorSpaceStateKnownValues() {
        assertEquals(MemoryVectorSpaceState.Active, parseMemoryVectorSpaceState("active"))
        assertEquals(MemoryVectorSpaceState.Syncing, parseMemoryVectorSpaceState("Syncing"))
        assertEquals(MemoryVectorSpaceState.Saved, parseMemoryVectorSpaceState("saved"))
        assertEquals(MemoryVectorSpaceState.Saved, MemoryVectorSpaceDto(state = "saved").stateKind())
    }

    @Test
    fun vectorSpaceStateUnknownValues() {
        assertEquals(MemoryVectorSpaceState.Unknown, parseMemoryVectorSpaceState(null))
        assertEquals(MemoryVectorSpaceState.Unknown, parseMemoryVectorSpaceState("archived"))
        assertEquals(MemoryVectorSpaceState.Unknown, MemoryVectorSpaceDto().stateKind())
    }

    @Test
    fun lifecycleStateKnownValues() {
        assertEquals(MemoryLifecycleState.Active, parseMemoryLifecycleState("active"))
        assertEquals(MemoryLifecycleState.Inactive, parseMemoryLifecycleState("INACTIVE"))
        assertEquals(MemoryLifecycleState.Deleted, parseMemoryLifecycleState("deleted"))
        assertEquals(MemoryLifecycleState.Deleted, MemoryLifecycleItemDto(state = "deleted").stateKind())
    }

    @Test
    fun lifecycleStateUnknownValues() {
        assertEquals(MemoryLifecycleState.Unknown, parseMemoryLifecycleState(null))
        assertEquals(MemoryLifecycleState.Unknown, parseMemoryLifecycleState("archived"))
        assertEquals(MemoryLifecycleState.Unknown, MemoryLifecycleItemDto().stateKind())
    }

    @Test
    fun vectorPoolModeKnownValues() {
        assertEquals(MemoryVectorPoolMode.Single, parseMemoryVectorPoolMode("single"))
        assertEquals(MemoryVectorPoolMode.Dual, parseMemoryVectorPoolMode("DUAL"))
        val pools = MemoryVectorPoolsDto(configuredMode = "dual", effectiveMode = "single")
        assertEquals(MemoryVectorPoolMode.Dual, pools.configuredModeKind())
        assertEquals(MemoryVectorPoolMode.Single, pools.effectiveModeKind())
    }

    @Test
    fun vectorPoolModeUnknownValues() {
        assertEquals(MemoryVectorPoolMode.Unknown, parseMemoryVectorPoolMode(null))
        assertEquals(MemoryVectorPoolMode.Unknown, parseMemoryVectorPoolMode("triple"))
        assertEquals(MemoryVectorPoolMode.Unknown, MemoryVectorPoolsDto().configuredModeKind())
        assertEquals(MemoryVectorPoolMode.Unknown, MemoryVectorPoolsDto().effectiveModeKind())
    }
}
