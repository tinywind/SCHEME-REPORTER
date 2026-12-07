package org.tinywind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.URLClassLoader
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

class DriverClassLoaderTest {
    @Rule
    @JvmField
    val temporary = TemporaryFolder()

    @Test
    fun `driver class loader releases its JAR on success and failure`() {
        val marker = File(temporary.root, "private-driver.jar")
        val resource = "driver-lifecycle.marker"
        JarOutputStream(marker.outputStream()).use { jar ->
            jar.putNextEntry(JarEntry(resource))
            jar.closeEntry()
        }

        lateinit var owner: URLClassLoader
        fun openMarker(loader: URLClassLoader) {
            owner = loader
            assertNotNull(loader.findResource(resource))
        }

        withDriverClassLoader(listOf(marker), ::openMarker)
        assertNull(owner.findResource(resource))
        val failure = IllegalStateException("generation failed")
        val thrown = assertThrows(IllegalStateException::class.java) {
            withDriverClassLoader(listOf(marker)) { loader ->
                openMarker(loader)
                throw failure
            }
        }
        assertEquals(failure, thrown)
        assertNull(owner.findResource(resource))

        val descriptors = File("/proc/self/fd")
        if (descriptors.isDirectory) {
            assertTrue(descriptors.listFiles()!!.none { it.canonicalFile == marker.canonicalFile })
        }
        assertTrue("Cannot delete the JDBC driver JAR", marker.delete())
    }
}
