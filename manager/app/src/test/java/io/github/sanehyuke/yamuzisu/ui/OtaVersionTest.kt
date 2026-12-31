package io.github.sanehyuke.yamuzisu.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaVersionTest {
    @Test fun comparesNumericVersions() {
        assertTrue(isNewerVersion("2.3.1", "v2.3.2"))
        assertTrue(isNewerVersion("2.9.9", "v2.10.0"))
        assertFalse(isNewerVersion("2.3.2", "v2.3.1"))
        assertFalse(isNewerVersion("2.3.2", "v2.3.2"))
    }

    @Test fun rejectsMalformedTags() {
        assertFalse(isNewerVersion("2.3.1", "v2.3.2-beta"))
        assertFalse(isNewerVersion("2.3.1", "v2.3"))
        assertFalse(isNewerVersion("2.3.1", "v99999999999.0.0"))
        assertFalse(isNewerVersion("unknown", "v2.3.2"))
    }
}
