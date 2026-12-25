package app.magnet.chat.testutil

import java.io.File

/**
 * Gradle may put java.io.tmpdir inside app/build/tmp, which belongs to the
 * checkout and matches workspace ignore rules. Use the runner scratch directory
 * or a writable system temp directory instead for tests that require isolation.
 */
internal fun externalTestTempParent(): File {
    val candidates = listOfNotNull(
        System.getenv("RUNNER_TEMP"),
        System.getenv("TMPDIR"),
        System.getenv("TEMP"),
        "/tmp",
        System.getProperty("java.io.tmpdir"),
    )
    return candidates.asSequence().map(::File).firstOrNull { candidate ->
        candidate.isDirectory && candidate.canWrite() &&
            generateSequence(candidate.canonicalFile) { it.parentFile }
                .none { it.resolve(".git").exists() || it.name == "build" }
    } ?: error("No writable temporary directory outside the checkout")
}
