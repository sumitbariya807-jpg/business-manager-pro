package com.businessmanager.security;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PinHasherTest {

    private static final int FAST = 1000; // fewer iterations keep the test quick

    @Test
    public void validPins() {
        assertTrue(PinHasher.isValidPin("1234"));
        assertTrue(PinHasher.isValidPin("12345678"));
        assertFalse(PinHasher.isValidPin("123"));
        assertFalse(PinHasher.isValidPin("123456789"));
        assertFalse(PinHasher.isValidPin("12a4"));
        assertFalse(PinHasher.isValidPin(null));
    }

    @Test
    public void verifyCorrectAndWrongPin() {
        byte[] salt = PinHasher.newSalt();
        byte[] hash = PinHasher.hash("2580", salt, FAST);
        assertTrue(PinHasher.verify("2580", salt, FAST, hash));
        assertFalse(PinHasher.verify("2581", salt, FAST, hash));
        assertFalse(PinHasher.verify(null, salt, FAST, hash));
    }

    @Test
    public void saltMakesHashesDifferent() {
        byte[] a = PinHasher.hash("2580", PinHasher.newSalt(), FAST);
        byte[] b = PinHasher.hash("2580", PinHasher.newSalt(), FAST);
        assertNotEquals(PinHasher.toHex(a), PinHasher.toHex(b));
        assertEquals(32, a.length);
    }

    @Test
    public void hexRoundTrip() {
        byte[] salt = PinHasher.newSalt();
        assertArrayEquals(salt, PinHasher.fromHex(PinHasher.toHex(salt)));
        assertEquals(null, PinHasher.fromHex("abc"));
    }
}
