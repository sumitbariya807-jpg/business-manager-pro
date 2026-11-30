package com.businessmanager.pdf;

/** Font size, weight and colour for PDF text. Colours are ARGB ints. */
public final class PdfStyle {

    public static final int NAVY = 0xFF0B2545;
    public static final int GREEN = 0xFF2E9E6B;
    public static final int AMBER = 0xFFB86E00;
    public static final int AMBER_LIGHT = 0xFFFFF4E0;
    public static final int TEXT = 0xFF14213D;
    public static final int GREY = 0xFF5C6B80;
    public static final int BORDER = 0xFFD5DCE6;
    public static final int LIGHT = 0xFFF3F6FA;
    public static final int WHITE = 0xFFFFFFFF;

    public static final PdfStyle TITLE = new PdfStyle(20f, true, NAVY);
    public static final PdfStyle BUSINESS = new PdfStyle(15f, true, NAVY);
    public static final PdfStyle HEADING = new PdfStyle(10f, true, NAVY);
    public static final PdfStyle BODY = new PdfStyle(9f, false, TEXT);
    public static final PdfStyle BODY_BOLD = new PdfStyle(9f, true, TEXT);
    public static final PdfStyle SMALL = new PdfStyle(7.5f, false, GREY);
    public static final PdfStyle TABLE_HEAD = new PdfStyle(8.5f, true, WHITE);
    public static final PdfStyle GRAND = new PdfStyle(10.5f, true, WHITE);
    public static final PdfStyle OPTIONAL_HEAD = new PdfStyle(10f, true, AMBER);
    public static final PdfStyle FOOTER = new PdfStyle(7f, false, GREY);

    public final float size;
    public final boolean bold;
    public final int color;

    public PdfStyle(float size, boolean bold, int color) {
        this.size = size;
        this.bold = bold;
        this.color = color;
    }

    public float lineHeight() {
        return size * 1.35f;
    }

    /** Distance from the top of a line to its baseline. */
    public float ascent() {
        return size * 0.95f;
    }
}
