package com.techyshishy.rowguide2

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildVariantTest {
    @Test
    fun aDebugBuildInstallsBesideTheReleaseApp() =
        assertEquals("com.techyshishy.rowguide2.debug", BuildConfig.APPLICATION_ID)

    /** Play refuses a version code it has seen, so each commit gets a higher one. */
    @Test
    fun theVersionCodeCountsCommits() {
        val git = ProcessBuilder("git", "rev-list", "--count", "HEAD").start()
        val commits = git.inputStream.bufferedReader().readText().trim().toInt()
        assertEquals(commits, BuildConfig.VERSION_CODE)
    }

    /** "2.0.1" on the tag v2.0.1; later commits add their distance and hash. */
    @Test
    fun theVersionNameFollowsTheTag() {
        val git = ProcessBuilder("git", "describe", "--tags", "--match", "v[0-9]*", "--always").start()
        val described = git.inputStream.bufferedReader().readText().trim()
        assertEquals(described.removePrefix("v"), BuildConfig.VERSION_NAME)
    }
}
