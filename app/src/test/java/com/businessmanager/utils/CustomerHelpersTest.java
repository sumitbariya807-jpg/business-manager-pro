package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class CustomerHelpersTest {

    @Test
    public void validation() {
        assertNotNull(CustomerValidator.validateName("  "));
        assertNull(CustomerValidator.validateName("Milan Tower"));
        assertNull(CustomerValidator.validatePhone(""));
        assertNull(CustomerValidator.validatePhone("98765 43210"));
        assertNull(CustomerValidator.validatePhone("+91 98765-43210"));
        assertNotNull(CustomerValidator.validatePhone("12345"));
        assertNotNull(CustomerValidator.validatePhone("98765abcde"));
        assertNull(CustomerValidator.validateEmail(""));
        assertNull(CustomerValidator.validateEmail("milan@tower.in"));
        assertNotNull(CustomerValidator.validateEmail("milan@tower"));
    }

    @Test
    public void whatsAppLinks() {
        assertEquals("919876543210", PhoneUtils.toWhatsAppNumber("98765 43210"));
        assertEquals("919876543210", PhoneUtils.toWhatsAppNumber("+91 98765 43210"));
        assertEquals("919876543210", PhoneUtils.toWhatsAppNumber("09876543210"));
        assertNull(PhoneUtils.toWhatsAppNumber(""));
        assertEquals("https://wa.me/919876543210?text=Hello%20Milan%20Tower",
                PhoneUtils.whatsAppLink("9876543210", "Hello Milan Tower"));
    }

    @Test
    public void initialsAndLabels() {
        assertEquals("MT", PhoneUtils.initials("Milan Tower (SAMPLE)"));
        assertEquals("R", PhoneUtils.initials("rahul"));
        assertEquals("?", PhoneUtils.initials("  "));
        assertEquals("Partially paid", Formatters.enumLabel("PARTIALLY_PAID"));
        assertEquals("UPI", Formatters.enumLabel("UPI"));
        assertEquals("16 Nov 2026", Formatters.date(java.time.LocalDate.of(2026, 11, 16).toEpochDay()));
    }
}
