package com.saiful.vipremote

import com.saiful.vipremote.data.firebase.UsernameValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UsernameValidatorTest {

    @Test
    fun `valid usernames normalize and pass`() {
        assertEquals("saiful_vip", UsernameValidator.normalize("  Saiful_VIP  "))
        assertNull(UsernameValidator.validateUsername("saiful_01"))
        assertNull(UsernameValidator.validateUsername("abc"))
        assertNull(UsernameValidator.validateUsername("user_123456789012345"))
        assertEquals("saiful_01@saifulvip.example", UsernameValidator.toSyntheticEmail("Saiful_01"))
    }

    @Test
    fun `invalid usernames are rejected`() {
        assertNotNull(UsernameValidator.validateUsername(""))
        assertNotNull(UsernameValidator.validateUsername("ab"))
        assertNotNull(UsernameValidator.validateUsername("a".repeat(21)))
        assertNotNull(UsernameValidator.validateUsername("bad-name"))
        assertNotNull(UsernameValidator.validateUsername("bad name"))
        assertNotNull(UsernameValidator.validateUsername("user@mail"))
    }

    @Test
    fun `password validation requires at least 8 chars`() {
        assertNotNull(UsernameValidator.validatePassword(""))
        assertNotNull(UsernameValidator.validatePassword("1234567"))
        assertNull(UsernameValidator.validatePassword("12345678"))
    }
}
