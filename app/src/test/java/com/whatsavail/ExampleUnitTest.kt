package com.whatsavail

import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun applicationId_isStable() {
        assertEquals("com.whatsavail", BuildConfig.APPLICATION_ID)
    }
}
