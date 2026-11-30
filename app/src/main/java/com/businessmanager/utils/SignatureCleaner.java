package com.businessmanager.utils;

import androidx.annotation.Nullable;

/**
 * Turns a photo of a signature on paper into a clean signature image: the paper becomes
 * transparent, faint shadows are dropped, and the picture is cropped to the ink.
 * Works on plain ARGB pixel arrays so it is unit-tested without Android.
 */
public final class SignatureCleaner {

    public static final class Result {
        public final int[] pixels;
        public final int width, height;

        Result(int[] pixels, int width, int height) {
            this.pixels = pixels;
            this.width = width;
            this.height = height;
        }
    }

    /** Darker than the paper by less than this = paper. */
    static final int START = 34;
    /** Darker than the paper by this or more = fully opaque ink. */
    static final int FULL = 90;
    private static final int PAD = 8;

    private SignatureCleaner() {
    }

    /** @return the cleaned, cropped signature, or null if no ink was found. */
    @Nullable
    public static Result clean(int[] argb, int w, int h) {
        if (argb == null || w <= 0 || h <= 0 || argb.length < w * h) return null;
        int[] lum = new int[w * h];
        int[] hist = new int[256];
        for (int i = 0; i < w * h; i++) {
            int c = argb[i];
            // Transparent areas (an already-cleaned PNG) count as white paper.
            int l = (c >>> 24) < 128 ? 255
                    : (299 * ((c >> 16) & 0xFF) + 587 * ((c >> 8) & 0xFF) + 114 * (c & 0xFF)) / 1000;
            lum[i] = l;
            hist[l]++;
        }
        int paper = percentile(hist, w * h, 0.85);

        // How dark the ink is: 80th percentile among pixels clearly darker than the paper.
        int[] darkHist = new int[256];
        int inkCount = 0;
        for (int i = 0; i < w * h; i++) {
            int d = paper - lum[i];
            if (d > START) {
                darkHist[Math.min(255, d)]++;
                inkCount++;
            }
        }
        if (inkCount < 8) return null; // nothing clearly darker than the paper
        int strongest = percentile(darkHist, inkCount, 0.80);
        if (strongest < START + 12) return null;
        // Faint pen on a grey photo still becomes solid: full opacity near the typical ink darkness.
        int full = Math.max(START + 12, Math.min(FULL, strongest * 85 / 100));

        // Ink strength 0..255 per pixel.
        int[] alpha = new int[w * h];
        int minX = w, minY = h, maxX = -1, maxY = -1;
        long sr = 0, sg = 0, sb = 0, n = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int d = paper - lum[i];
                int a = d <= START ? 0 : d >= full ? 255 : (d - START) * 255 / (full - START);
                alpha[i] = a;
                if (a >= 110) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
                if (a == 255) {
                    int c = argb[i];
                    sr += (c >> 16) & 0xFF;
                    sg += (c >> 8) & 0xFF;
                    sb += c & 0xFF;
                    n++;
                }
            }
        }
        if (maxX < 0 || n == 0) return null;
        // One even ink colour (the pen's average colour, made darker) so it prints crisply.
        int inkR = (int) (sr / n) * 45 / 100, inkG = (int) (sg / n) * 45 / 100, inkB = (int) (sb / n) * 70 / 100;
        int ink = (inkR << 16) | (inkG << 8) | inkB;
        minX = Math.max(0, minX - PAD);
        minY = Math.max(0, minY - PAD);
        maxX = Math.min(w - 1, maxX + PAD);
        maxY = Math.min(h - 1, maxY + PAD);
        int cw = maxX - minX + 1, ch = maxY - minY + 1;
        int[] out = new int[cw * ch];
        for (int y = 0; y < ch; y++) {
            for (int x = 0; x < cw; x++) {
                int a = alpha[(y + minY) * w + (x + minX)];
                if (a != 0) out[y * cw + x] = (a << 24) | ink;
            }
        }
        return new Result(out, cw, ch);
    }

    private static int percentile(int[] hist, int total, double p) {
        long target = (long) Math.ceil(total * p);
        long seen = 0;
        for (int v = 0; v < 256; v++) {
            seen += hist[v];
            if (seen >= target) return v;
        }
        return 255;
    }
}
