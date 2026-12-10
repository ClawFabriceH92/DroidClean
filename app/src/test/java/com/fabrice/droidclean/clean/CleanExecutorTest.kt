package com.fabrice.droidclean.clean

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Verrouille l'invariant central : quand la corbeille est demandée, un document
 * est soit récupérable, soit intact — jamais supprimé définitivement.
 */
class CleanExecutorTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val deleteCalls = ArrayList<List<JunkItem>>()

    private fun item(file: File, category: JunkCategory = JunkCategory.DOWNLOADS) = JunkItem(
        file = file,
        category = category,
        sizeBytes = FileTree.sizeOf(file),
        lastModified = file.lastModified(),
        isDirectory = file.isDirectory,
    )

    private fun file(parent: File, name: String, bytes: Int): File =
        File(parent, name).apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(bytes) { 7 })
        }

    private fun executor(
        useTrash: Boolean,
        supported: Boolean = true,
        trash: (List<File>) -> Set<String> = { emptySet() },
        deleteResult: (List<JunkItem>) -> FileDeleter.Outcome = { FileDeleter.Outcome.EMPTY },
    ) = CleanExecutor(
        trashEnabled = useTrash,
        trashSupported = supported,
        trash = trash,
        delete = { items, _ ->
            deleteCalls.add(items)
            deleteResult(items)
        },
    )

    @Test
    fun `corbeille indisponible - aucun document n'est supprimé`() {
        val doc = file(temp.root, "doc.bin", 10)

        val outcome = executor(useTrash = true, supported = false)
            .run(listOf(item(doc)), emptySet())

        assertEquals(1, outcome.failed)
        assertEquals(0L, outcome.freedBytes)
        assertTrue(deleteCalls.flatten().isEmpty())
    }

    @Test
    fun `corbeille en échec - aucun document n'est supprimé`() {
        val doc = file(temp.root, "doc.bin", 10)

        val outcome = executor(useTrash = true, trash = { emptySet() })
            .run(listOf(item(doc)), emptySet())

        assertEquals(1, outcome.failed)
        assertEquals(0L, outcome.trashedBytes)
        assertTrue(deleteCalls.flatten().isEmpty())
    }

    @Test
    fun `corbeille réussie - l'élément n'est pas repassé au suppresseur`() {
        val doc = file(temp.root, "doc.bin", 10)

        val outcome = executor(
            useTrash = true,
            trash = { files -> files.mapTo(HashSet()) { it.absolutePath } },
        ).run(listOf(item(doc)), emptySet())

        assertEquals(0, outcome.failed)
        assertEquals(10L, outcome.trashedBytes)
        assertEquals(1, outcome.trashedFiles)
        assertTrue("un fichier en corbeille ne doit pas être supprimé", deleteCalls.flatten().isEmpty())
    }

    @Test
    fun `corbeille partielle - l'élément est laissé en place et compté en échec`() {
        val dir = temp.newFolder("dossier")
        val a = file(dir, "a.bin", 10)
        val b = file(dir, "b.bin", 20)

        val outcome = executor(
            useTrash = true,
            trash = { files ->
                files.filter { it.name == "a.bin" }.mapTo(HashSet()) { it.absolutePath }
            },
        ).run(listOf(item(dir)), emptySet())

        assertEquals(1, outcome.failed)
        assertEquals(10L, outcome.trashedBytes)
        assertEquals(0L, outcome.freedBytes)
        assertTrue("le fichier non mis à la corbeille doit survivre", b.exists())
        assertTrue(deleteCalls.flatten().isEmpty())
    }

    @Test
    fun `option corbeille désactivée - suppression définitive assumée`() {
        val doc = file(temp.root, "doc.bin", 10)

        val outcome = executor(
            useTrash = false,
            deleteResult = { items -> FileDeleter.Outcome(10L, items.size, 0, 0, emptyList()) },
        ).run(listOf(item(doc)), emptySet())

        assertEquals(10L, outcome.freedBytes)
        assertEquals(0, outcome.failed)
        assertEquals(doc, deleteCalls.single().single().file)
    }

    @Test
    fun `chemin protégé - jamais mis à la corbeille ni supprimé`() {
        val parent = temp.newFolder("parent")
        val protege = File(parent, "donnees").apply { mkdirs() }
        val precieux = file(protege, "precieux.bin", 5)

        val outcome = executor(
            useTrash = true,
            trash = { files -> files.mapTo(HashSet()) { it.absolutePath } },
        ).run(listOf(item(parent)), setOf(protege.absolutePath))

        assertEquals(1, outcome.failed)
        assertEquals(0L, outcome.trashedBytes)
        assertTrue(precieux.exists())
        assertTrue(deleteCalls.flatten().isEmpty())
    }
}
