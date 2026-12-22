package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IpAddressValidatorTest {

    @Test
    fun acceptsValidIpv4Addresses() {
        assertTrue(IpAddressValidator.isValidIpv4("192.168.1.105"))
        assertTrue(IpAddressValidator.isValidIpv4(" 10.0.0.1 "))
        assertTrue(IpAddressValidator.isValidIpv4("0.0.0.0"))
        assertTrue(IpAddressValidator.isValidIpv4("255.255.255.255"))
    }

    @Test
    fun rejectsInvalidIpv4Addresses() {
        assertFalse(IpAddressValidator.isValidIpv4(null))
        assertFalse(IpAddressValidator.isValidIpv4(""))
        assertFalse(IpAddressValidator.isValidIpv4("192.168.1"))
        assertFalse(IpAddressValidator.isValidIpv4("192.168.1.256"))
        assertFalse(IpAddressValidator.isValidIpv4("192.168.1.105:5555"))
        assertFalse(IpAddressValidator.isValidIpv4("localhost"))
        assertFalse(IpAddressValidator.isValidIpv4("192.168.1.10a"))
    }

    @Test
    fun normalizesBlankInputToNull() {
        assertEquals("192.168.0.12", IpAddressValidator.normalize(" 192.168.0.12 "))
        assertNull(IpAddressValidator.normalize("   "))
        assertNull(IpAddressValidator.normalize(null))
    }
}
