package com.snapmedia.app

import com.snapmedia.app.core.util.SecurityUtils
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityUtilsTest {

    @Test
    fun hashAndVerifyPin_succeedsForMatchingPin() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPin("1234", salt)
        assertTrue(SecurityUtils.verifyPin("1234", hash, salt))
        assertFalse(SecurityUtils.verifyPin("9999", hash, salt))
    }

    @Test
    fun generateSalt_producesUniqueValues() {
        assertNotEquals(SecurityUtils.generateSalt(), SecurityUtils.generateSalt())
    }
}
