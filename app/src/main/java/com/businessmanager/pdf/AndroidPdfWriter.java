package com.businessmanager.pdf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws DocumentLayout pages into a real PDF file with Android's PdfDocument.
 * Also supplies the Paint-based TextMeasurer, so layout and drawing use identical fonts.
 */
public final class AndroidPdfWriter implements TextMeasurer {

    private final Map<String, Paint> paints = new HashMap<>();

    private Paint paint(PdfStyle s) {
        String key = s.size + "/" + s.bold + "/" + s.color;
        Paint p = paints.get(key);
        if (p == null) {
            p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(s.size);
            p.setColor(s.color);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, s.bold ? Typeface.BOLD : Typeface.NORMAL));
            paints.put(key, p);
        }
        return p;
    }

    @Override
    public float width(String text, PdfStyle style) {
        return paint(style).measureText(text);
    }

    @Nullable
    private Bitmap signature;

    /** The signature image drawn in the signatory box (null = empty box to sign by hand). */
    public AndroidPdfWriter signature(@Nullable Bitmap sig) {
        signature = sig;
        return this;
    }

    /** Lays out {@code data} and writes it to {@code out}. Returns the number of pages. */
    public int write(DocumentData data, @Nullable Bitmap logo, File out) throws IOException {
        List<PdfPage> pages = new DocumentLayout(this).layout(data);
        PdfDocument pdf = new PdfDocument();
        try {
            for (int i = 0; i < pages.size(); i++) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(
                        (int) PdfPage.WIDTH, (int) PdfPage.HEIGHT, i + 1).create();
                PdfDocument.Page page = pdf.startPage(info);
                draw(page.getCanvas(), pages.get(i), logo);
                pdf.finishPage(page);
            }
            File parent = out.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IOException("Cannot create folder " + parent);
            }
            try (FileOutputStream fos = new FileOutputStream(out)) {
                pdf.writeTo(fos);
            }
        } finally {
            pdf.close();
        }
        return pages.size();
    }

    private void draw(Canvas c, PdfPage page, @Nullable Bitmap logo) {
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        for (PdfOp op : page.ops) {
            if (op instanceof PdfOp.Rect) {
                PdfOp.Rect r = (PdfOp.Rect) op;
                if (r.fill != 0) {
                    fill.setColor(r.fill);
                    c.drawRect(r.x, r.y, r.x + r.w, r.y + r.h, fill);
                }
                if (r.stroke != 0) {
                    stroke.setColor(r.stroke);
                    stroke.setStrokeWidth(0.6f);
                    c.drawRect(r.x, r.y, r.x + r.w, r.y + r.h, stroke);
                }
            } else if (op instanceof PdfOp.Line) {
                PdfOp.Line l = (PdfOp.Line) op;
                stroke.setColor(l.color);
                stroke.setStrokeWidth(l.width);
                c.drawLine(l.x1, l.y1, l.x2, l.y2, stroke);
            } else if (op instanceof PdfOp.Text) {
                PdfOp.Text t = (PdfOp.Text) op;
                Paint p = paint(t.style);
                float x = t.x;
                if (t.align == PdfOp.Align.RIGHT) x -= p.measureText(t.text);
                else if (t.align == PdfOp.Align.CENTER) x -= p.measureText(t.text) / 2f;
                c.drawText(t.text, x, t.baseline, p);
            } else if (op instanceof PdfOp.Logo && logo != null) {
                PdfOp.Logo l = (PdfOp.Logo) op;
                // Fit inside the box, keeping the logo's proportions.
                float scale = Math.min(l.w / logo.getWidth(), l.h / logo.getHeight());
                float w = logo.getWidth() * scale, h = logo.getHeight() * scale;
                RectF dst = new RectF(l.x, l.y + (l.h - h) / 2f, l.x + w, l.y + (l.h - h) / 2f + h);
                c.drawBitmap(logo, null, dst, new Paint(Paint.FILTER_BITMAP_FLAG));
            } else if (op instanceof PdfOp.Signature && signature != null) {
                PdfOp.Signature sg = (PdfOp.Signature) op;
                // Fit inside the box, keeping proportions, aligned to the right above the line.
                float scale = Math.min(sg.w / signature.getWidth(), sg.h / signature.getHeight());
                float w = signature.getWidth() * scale, h = signature.getHeight() * scale;
                float left = sg.x + sg.w - w, top = sg.y + sg.h - h;
                c.drawBitmap(signature, null, new RectF(left, top, left + w, top + h), new Paint(Paint.FILTER_BITMAP_FLAG));
            }
        }
    }
}
