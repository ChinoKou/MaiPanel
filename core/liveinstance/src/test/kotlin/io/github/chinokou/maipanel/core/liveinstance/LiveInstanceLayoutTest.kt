package io.github.chinokou.maipanel.core.liveinstance

import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class LiveInstanceLayoutTest {
    @get:Rule
    val folder = TemporaryFolder(File("build"))

    @Test
    fun onlyDedicatedInstanceCanBePrepared() {
        val root = folder.root.toPath().toRealPath()
        val local = Files.createDirectory(root.resolve(".local"))
        val source = Files.createDirectory(local.resolve("maibot-src"))
        val instance = Files.createDirectory(local.resolve("maibot-instance"))
        LiveInstanceLayout.validateInstanceDirectory(instance, source, root)
        for (invalid in listOf(root, local, source, Files.createDirectory(local.resolve("research")))) {
            assertThrows(IllegalStateException::class.java) {
                LiveInstanceLayout.validateInstanceDirectory(invalid, source, root)
            }
        }
        assertThrows(IllegalStateException::class.java) {
            LiveInstanceLayout.validateInstanceDirectory(instance, Files.createDirectory(instance.resolve("source")), root)
        }
    }
}
