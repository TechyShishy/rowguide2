package com.techyshishy.rowguide2

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildVariantTest {
    @Test
    fun aDebugBuildInstallsBesideTheReleaseApp() =
        assertEquals("com.techyshishy.rowguide2.debug", BuildConfig.APPLICATION_ID)
}
