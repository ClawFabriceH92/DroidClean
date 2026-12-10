package com.fabrice.droidclean.clean

import java.io.File

/**
 * Politique de suppression, sans aucune dépendance Android.
 *
 * Extraite de [Cleaner] pour que la règle la plus dangereuse du dépôt — « un
 * document n'est jamais supprimé définitivement quand la corbeille est
 * promise » — soit couverte par des tests unitaires, avec une corbeille et un
 * suppresseur injectés.
 */
internal class CleanExecutor(
    private val trashEnabled: Boolean,
    private val trashSupported: Boolean,
    private val trash: (List<File>) -> Set<String>,
    private val delete: (List<JunkItem>, Set<String>) -> FileDeleter.Outcome,
) {

    data class Result(
        val freedBytes: Long,
        val trashedBytes: Long,
        val deletedFiles: Int,
        val trashedFiles: Int,
        val failed: Int,
        val deletedPaths: List<String>,
        val trashedPaths: Set<String>,
    )

    fun run(items: List<JunkItem>, protectedPaths: Set<String>): Result {
        val (userContent, regenerable) = items.partition { !it.category.isSafe }
        // Un document protégé ne doit atteindre ni la corbeille ni le suppresseur.
        val (allowedContent, protectedContent) = userContent.partition {
            !FileDeleter.isProtected(it.file, protectedPaths)
        }

        var failed = protectedContent.size
        var trashedBytes = 0L
        var trashedFiles = 0
        val trashed = HashSet<String>()
        var definitelyDeletable = regenerable

        if (allowedContent.isNotEmpty()) {
            when {
                // L'utilisateur a explicitement renoncé à la corbeille : la
                // suppression définitive est le comportement annoncé.
                !trashEnabled -> definitelyDeletable = regenerable + allowedContent

                // Corbeille promise mais indisponible : on ne supprime RIEN.
                !trashSupported -> failed += allowedContent.size

                else -> {
                    val filesByItem = allowedContent.map { item -> item to filesUnder(item.file) }
                    val candidates = filesByItem.flatMap { (_, files) -> files }
                    val sizes = candidates.associate { it.absolutePath to it.length() }
                    trashed += trash(candidates)
                    trashedFiles = trashed.size
                    trashedBytes = trashed.sumOf { sizes[it] ?: 0L }
                    // Un élément n'est traité que si TOUS ses fichiers sont
                    // récupérables. Les fichiers restants ne sont pas supprimés.
                    filesByItem.forEach { (_, files) ->
                        val complete = files.isEmpty() || files.all { it.absolutePath in trashed }
                        if (!complete) failed++
                    }
                }
            }
        }

        // Seuls les éléments non traités par la corbeille arrivent ici : renvoyer
        // un dossier dont les fichiers viennent d'être mis à la corbeille
        // supprimerait leurs copies `.trashed-…` et viderait la corbeille.
        val outcome = delete(definitelyDeletable, protectedPaths)
        return Result(
            freedBytes = outcome.freedBytes,
            trashedBytes = trashedBytes,
            deletedFiles = outcome.deletedFiles,
            trashedFiles = trashedFiles,
            failed = failed + outcome.failed,
            deletedPaths = outcome.deletedPaths,
            trashedPaths = trashed,
        )
    }

    /** Fichiers ordinaires contenus dans [root] (lui-même s'il n'est pas un dossier). */
    private fun filesUnder(root: File): List<File> {
        if (!root.exists() || FileTree.isSymlink(root)) return emptyList()
        if (!root.isDirectory) return listOf(root)
        val out = ArrayList<File>()
        FileTree.walk(listOf(root)) { out.add(it) }
        return out
    }
}
