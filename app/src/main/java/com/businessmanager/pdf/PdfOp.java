package com.businessmanager.pdf;

/** One drawing instruction on a PDF page (text, line, rectangle or the logo). */
public abstract class PdfOp {

    public enum Align { LEFT, RIGHT, CENTER }

    public static final class Text extends PdfOp {
        public final float x, baseline;
        public final String text;
        public final PdfStyle style;
        public final Align align;

        public Text(float x, float baseline, String text, PdfStyle style, Align align) {
            this.x = x;
            this.baseline = baseline;
            this.text = text;
            this.style = style;
            this.align = align;
        }
    }

    public static final class Line extends PdfOp {
        public final float x1, y1, x2, y2, width;
        public final int color;

        public Line(float x1, float y1, float x2, float y2, float width, int color) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.width = width;
            this.color = color;
        }
    }

    public static final class Rect extends PdfOp {
        public final float x, y, w, h;
        /** 0 = no fill / no stroke. */
        public final int fill, stroke;

        public Rect(float x, float y, float w, float h, int fill, int stroke) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.fill = fill;
            this.stroke = stroke;
        }
    }

    /** Placeholder for the business logo; the renderer draws the bitmap inside this box. */
    public static final class Logo extends PdfOp {
        public final float x, y, w, h;

        public Logo(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    /** Placeholder for the signature image; the renderer fits it inside this box (right-aligned). */
    public static final class Signature extends PdfOp {
        public final float x, y, w, h;

        public Signature(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }
}
