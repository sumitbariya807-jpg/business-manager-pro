package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SignatureCleanerTest {

    private static final int PAPER = 0xFFEDEBE6, INK = 0xFF2A3A9A;

    @Test
    public void paperBecomesTransparentAndImageIsCropped() {
        int w = 100, h = 60;
        int[] px = new int[w * h];
        java.util.Arrays.fill(px, PAPER);
        for (int x = 30; x < 70; x++) px[30 * w + x] = INK;        // a horizontal stroke
        for (int y = 20; y < 40; y++) px[y * w + 50] = INK;        // and a vertical one
        SignatureCleaner.Result r = SignatureCleaner.clean(px, w, h);
        // Ink spans x 30..69, y 20..39, plus 8px padding.
        assertEquals(40 + 16, r.width);
        assertEquals(20 + 16, r.height);
        assertEquals(0, r.pixels[0] >>> 24);                         // corner: transparent paper
        int ink = r.pixels[(30 - 20 + 8) * r.width + (40 - 30 + 8)];
        assertEquals(255, ink >>> 24);                               // stroke: fully opaque
        assertTrue((ink & 0xFF) < (INK & 0xFF));                      // darker than the photo
        assertEquals(ink, r.pixels[(30 - 20 + 8) * r.width + (60 - 30 + 8)]); // one even ink colour
    }

    @Test
    public void blankPaperHasNoSignature() {
        int[] px = new int[50 * 50];
        java.util.Arrays.fill(px, PAPER);
        px[10] = 0xFFE0DED9; // a faint speck is not ink
        assertNull(SignatureCleaner.clean(px, 50, 50));
        assertNull(SignatureCleaner.clean(null, 0, 0));
    }

    @Test
    public void alreadyTransparentSignatureStillWorks() {
        int w = 60, h = 30;
        int[] px = new int[w * h]; // all 0x00000000 = transparent
        for (int x = 10; x < 50; x++) px[15 * w + x] = 0xFF1A2370;
        SignatureCleaner.Result r = SignatureCleaner.clean(px, w, h);
        org.junit.Assert.assertNotNull(r);
        assertEquals(40 + 16, r.width);
        assertEquals(0, r.pixels[0] >>> 24);
    }
}
