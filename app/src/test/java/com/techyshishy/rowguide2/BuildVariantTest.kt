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
}
