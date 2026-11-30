package com.businessmanager.utils;

/**
 * Customer field rules, shared by the edit screen (to show errors under each field)
 * and CustomerRepository (so invalid data can never reach the database).
 * Each method returns null when valid, or an error message.
 */
public final class CustomerValidator {

    private CustomerValidator() {
    }

    public static String validateName(String name) {
        return name == null || name.trim().isEmpty() ? "Customer name is required" : null;
    }

    /** Empty is allowed. Otherwise 10-13 digits, optional leading +. */
    public static String validatePhone(String phone) {
        String p = normalisePhone(phone);
        if (p.isEmpty()) return null;
        return p.matches("\\+?\\d{10,13}") ? null : "Phone number must have 10 to 13 digits";
    }

    /** Empty is allowed. */
    public static String validateEmail(String email) {
        if (email == null || email.trim().isEmpty()) return null;
        return email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") ? null : "Email address is not valid";
    }

    /** Removes spaces, dashes and brackets: "98765 43210" -> "9876543210". */
    public static String normalisePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("[\\s\\-()]", "");
    }
}
