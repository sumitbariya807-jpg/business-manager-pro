package com.businessmanager.pdf;

import java.util.ArrayList;
import java.util.List;

/** All drawing instructions for one A4 page. */
public final class PdfPage {

    /** A4 in PDF points (1/72 inch). */
    public static final float WIDTH = 595f;
    public static final float HEIGHT = 842f;

    public final List<PdfOp> ops = new ArrayList<>();

    /** All text on the page, joined — handy for tests. */
    public String allText() {
        StringBuilder sb = new StringBuilder();
        for (PdfOp op : ops) {
            if (op instanceof PdfOp.Text) sb.append(((PdfOp.Text) op).text).append('\n');
        }
        return sb.toString();
    }
}
