package com.businessmanager.utils;

import com.businessmanager.data.entity.TransportType;

/**
 * Transport charge rules.
 *  ONE_WAY   — the entered amount, once.
 *  BOTH_WAYS — the entered one-way amount x 2 (delivery + pickup).
 *  CUSTOM    — the entered amount exactly.
 *  NONE      — 0.
 */
public final class TransportCalc {

    private TransportCalc() {
    }

    public static long total(TransportType type, long enteredPaise) {
        if (enteredPaise < 0) throw new IllegalArgumentException("Transport charge cannot be negative");
        switch (type) {
            case NONE: return 0;
            case BOTH_WAYS: return Math.multiplyExact(enteredPaise, 2L);
            case ONE_WAY:
            case CUSTOM:
            default: return enteredPaise;
        }
    }

    /** Reverse of {@link #total}, used to fill the amount field when editing. */
    public static long entered(TransportType type, long totalPaise) {
        switch (type) {
            case NONE: return 0;
            case BOTH_WAYS: return totalPaise / 2;
            default: return totalPaise;
        }
    }

    /** Label printed on PDFs. */
    public static String label(TransportType type) {
        switch (type) {
            case ONE_WAY: return "Transport (one way)";
            case BOTH_WAYS: return "Transport (both ways)";
            case CUSTOM: return "Transport";
            case NONE:
            default: return "Transport";
        }
    }
}
