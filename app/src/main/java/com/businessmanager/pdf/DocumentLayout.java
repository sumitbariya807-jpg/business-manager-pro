package com.businessmanager.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays out a DocumentData onto A4 pages: header, party/project boxes, item table
 * (header row repeated on every page), totals, optional upgrades, terms, signature,
 * and a "Page X of Y" footer. Pure Java — no Android classes — so it can be unit-tested.
 */
public final class DocumentLayout {

    static final float M = 36f;                       // page margin
    static final float LEFT = M;
    static final float RIGHT = PdfPage.WIDTH - M;
    static final float CONTENT_W = RIGHT - LEFT;      // 523
    static final float FOOTER_H = 22f;
    static final float BOTTOM = PdfPage.HEIGHT - M - FOOTER_H;
    static final float PAD = 4f;

    // Table columns: #, Item, Qty, Unit, Rate, Amount
    static final float[] COLS = {22f, 0f, 52f, 50f, 72f, 84f};

    private final TextMeasurer measurer;
    private final List<PdfPage> pages = new ArrayList<>();
    private PdfPage page;
    private float y;
    private DocumentData doc;

    public DocumentLayout(TextMeasurer measurer) {
        this.measurer = measurer;
    }

    public List<PdfPage> layout(DocumentData d) {
        doc = d;
        pages.clear();
        newPage(true);
        header();
        if (!d.partyLines.isEmpty() || !d.projectLines.isEmpty()) {
            partyBoxes();
        }
        if (!d.items.isEmpty()) {
            table(d.items, false);
        }
        if (!d.grandTotalValue.isEmpty() || !d.totals.isEmpty()) {
            totals();
        }
        if (!d.optionalItems.isEmpty()) {
            optional();
        }
        for (DocumentData.Table t : d.tables) {
            generalTable(t);
        }
        closingBlock();
        footers();
        return new ArrayList<>(pages);
    }

    // ------------------------------------------------------------------ page handling

    private void newPage(boolean first) {
        page = new PdfPage();
        pages.add(page);
        y = M;
        if (!first) {
            text(LEFT, y + PdfStyle.HEADING.ascent(), doc.title + "  " + doc.number + "  (continued)",
                    PdfStyle.HEADING, PdfOp.Align.LEFT);
            y += PdfStyle.HEADING.lineHeight() + 6;
            line(LEFT, y, RIGHT, y, 0.6f, PdfStyle.BORDER);
            y += 8;
        }
    }

    /** Starts a new page if {@code h} points do not fit. Returns true if a page was added. */
    private boolean ensure(float h) {
        if (y + h > BOTTOM) {
            newPage(false);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ blocks

    private void header() {
        float logoSize = 58f;
        float textX = LEFT;
        float leftY = y;
        if (doc.hasLogo) {
            page.ops.add(new PdfOp.Logo(LEFT, y, logoSize, logoSize));
            textX = LEFT + logoSize + 10;
        }
        float leftW = CONTENT_W * 0.58f - (textX - LEFT);
        leftY = wrapped(textX, leftY, leftW, doc.businessName.isEmpty() ? "Your Business Name" : doc.businessName,
                PdfStyle.BUSINESS, PdfOp.Align.LEFT);
        for (String l : doc.businessLines) {
            leftY = wrapped(textX, leftY, leftW, l, PdfStyle.BODY, PdfOp.Align.LEFT);
        }
        if (doc.hasLogo) leftY = Math.max(leftY, y + logoSize);

        float rightY = y;
        text(RIGHT, rightY + PdfStyle.TITLE.ascent(), doc.title, PdfStyle.TITLE, PdfOp.Align.RIGHT);
        rightY += PdfStyle.TITLE.lineHeight() + 2;
        float valueW = 0;
        for (DocumentData.Pair p : doc.meta) valueW = Math.max(valueW, measurer.width(p.value, PdfStyle.BODY_BOLD));
        float valueX = RIGHT - valueW;
        for (DocumentData.Pair p : doc.meta) {
            float b = rightY + PdfStyle.BODY.ascent();
            text(valueX - 8, b, p.label, PdfStyle.BODY, PdfOp.Align.RIGHT);
            text(valueX, b, p.value, PdfStyle.BODY_BOLD, PdfOp.Align.LEFT);
            rightY += PdfStyle.BODY.lineHeight();
        }
        y = Math.max(leftY, rightY) + 8;
        page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, 2f, PdfStyle.NAVY, 0));
        y += 12;
    }

    private void partyBoxes() {
        float gap = 12f;
        float w = (CONTENT_W - gap) / 2f;
        float h1 = boxHeight(doc.partyLines, w);
        float h2 = doc.projectLines.isEmpty() ? 0 : boxHeight(doc.projectLines, w);
        float h = Math.max(h1, h2);
        if (doc.partyLines.isEmpty()) {
            box(LEFT, y, CONTENT_W, h2, doc.projectTitle, doc.projectLines);
            y += h2 + 14;
            return;
        }
        box(LEFT, y, w, h, doc.partyTitle, doc.partyLines);
        if (!doc.projectLines.isEmpty()) {
            box(LEFT + w + gap, y, w, h, doc.projectTitle, doc.projectLines);
        }
        y += h + 14;
    }

    private float boxHeight(List<String> lines, float w) {
        float h = PAD * 2 + PdfStyle.HEADING.lineHeight() + 2;
        for (int i = 0; i < lines.size(); i++) {
            PdfStyle st = i == 0 ? PdfStyle.BODY_BOLD : PdfStyle.BODY;
            h += wrap(lines.get(i), w - PAD * 3, st).size() * st.lineHeight();
        }
        return h + 2;
    }

    private void box(float x, float top, float w, float h, String title, List<String> lines) {
        page.ops.add(new PdfOp.Rect(x, top, w, h, PdfStyle.LIGHT, PdfStyle.BORDER));
        float yy = top + PAD;
        text(x + PAD * 1.5f, yy + PdfStyle.HEADING.ascent(), title.toUpperCase(), PdfStyle.HEADING, PdfOp.Align.LEFT);
        yy += PdfStyle.HEADING.lineHeight() + 2;
        for (int i = 0; i < lines.size(); i++) {
            yy = wrapped(x + PAD * 1.5f, yy, w - PAD * 3, lines.get(i),
                    i == 0 ? PdfStyle.BODY_BOLD : PdfStyle.BODY, PdfOp.Align.LEFT);
        }
    }

    /** Column x positions; the Item column takes the remaining width. */
    static float[] columnX() {
        float fixed = 0;
        for (float c : COLS) fixed += c;
        float[] w = COLS.clone();
        w[1] = CONTENT_W - fixed;
        float[] x = new float[w.length + 1];
        x[0] = LEFT;
        for (int i = 0; i < w.length; i++) x[i + 1] = x[i] + w[i];
        return x;
    }

    private void tableHeader(float[] x) {
        float h = PdfStyle.TABLE_HEAD.lineHeight() + PAD * 2;
        page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, h, PdfStyle.NAVY, 0));
        float base = y + PAD + PdfStyle.TABLE_HEAD.ascent();
        String[] titles = {"#", "Item / Description", "Qty", "Unit", "Rate (Rs.)", "Amount (Rs.)"};
        for (int c = 0; c < titles.length; c++) {
            boolean right = c >= 4 || c == 2;
            text(right ? x[c + 1] - PAD : x[c] + PAD, base, titles[c], PdfStyle.TABLE_HEAD,
                    right ? PdfOp.Align.RIGHT : PdfOp.Align.LEFT);
        }
        y += h;
    }

    private void table(List<DocumentData.Row> rows, boolean optional) {
        float[] x = columnX();
        float itemW = x[2] - x[1] - PAD * 2;
        float headH = PdfStyle.TABLE_HEAD.lineHeight() + PAD * 2;
        if (ensure(headH + 30)) { /* moved to a fresh page */ }
        tableHeader(x);
        for (int r = 0; r < rows.size(); r++) {
            DocumentData.Row row = rows.get(r);
            List<String> nameLines = wrap(row.name, itemW, PdfStyle.BODY_BOLD);
            List<String> descLines = row.description == null ? new ArrayList<>() : wrap(row.description, itemW, PdfStyle.SMALL);
            List<String> noteLines = row.note == null ? new ArrayList<>() : wrap(row.note, itemW, PdfStyle.SMALL);
            float h = PAD * 2 + nameLines.size() * PdfStyle.BODY_BOLD.lineHeight()
                    + (descLines.size() + noteLines.size()) * PdfStyle.SMALL.lineHeight();
            if (ensure(h)) {
                tableHeader(x);
            }
            if (r % 2 == 1) {
                page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, h, optional ? PdfStyle.AMBER_LIGHT : PdfStyle.LIGHT, 0));
            }
            float base = y + PAD + PdfStyle.BODY.ascent();
            text(x[0] + PAD, base, Integer.toString(r + 1), PdfStyle.BODY, PdfOp.Align.LEFT);
            float yy = y + PAD;
            for (String l : nameLines) {
                text(x[1] + PAD, yy + PdfStyle.BODY_BOLD.ascent(), l, PdfStyle.BODY_BOLD, PdfOp.Align.LEFT);
                yy += PdfStyle.BODY_BOLD.lineHeight();
            }
            for (String l : descLines) {
                text(x[1] + PAD, yy + PdfStyle.SMALL.ascent(), l, PdfStyle.SMALL, PdfOp.Align.LEFT);
                yy += PdfStyle.SMALL.lineHeight();
            }
            for (String l : noteLines) {
                text(x[1] + PAD, yy + PdfStyle.SMALL.ascent(), l,
                        new PdfStyle(PdfStyle.SMALL.size, true, PdfStyle.AMBER), PdfOp.Align.LEFT);
                yy += PdfStyle.SMALL.lineHeight();
            }
            text(x[3] - PAD, base, row.quantity, PdfStyle.BODY, PdfOp.Align.RIGHT);
            text(x[3] + PAD, base, row.unit, PdfStyle.BODY, PdfOp.Align.LEFT);
            text(x[5] - PAD, base, row.rate, PdfStyle.BODY, PdfOp.Align.RIGHT);
            text(x[6] - PAD, base, row.amount, PdfStyle.BODY_BOLD, PdfOp.Align.RIGHT);
            // Cell borders
            for (float cx : x) line(cx, y, cx, y + h, 0.5f, PdfStyle.BORDER);
            line(LEFT, y + h, RIGHT, y + h, 0.5f, PdfStyle.BORDER);
            y += h;
        }
        y += 10;
    }

    private void totals() {
        float w = 250f;
        float x0 = RIGHT - w;
        float lh = PdfStyle.BODY.lineHeight() + 3;
        float grandH = PdfStyle.GRAND.lineHeight() + PAD * 2;
        float wordsH = doc.amountInWords == null ? 0
                : wrap("Amount in words: " + doc.amountInWords, CONTENT_W, PdfStyle.BODY).size() * PdfStyle.BODY.lineHeight() + 8;
        ensure(doc.totals.size() * lh + grandH + doc.afterTotals.size() * lh + wordsH + 8);
        for (DocumentData.Pair p : doc.totals) {
            text(x0 + PAD, y + PdfStyle.BODY.ascent() + 1, p.label, PdfStyle.BODY, PdfOp.Align.LEFT);
            text(RIGHT - PAD, y + PdfStyle.BODY.ascent() + 1, p.value, PdfStyle.BODY, PdfOp.Align.RIGHT);
            y += lh;
            line(x0, y - 1, RIGHT, y - 1, 0.4f, PdfStyle.BORDER);
        }
        if (!doc.grandTotalValue.isEmpty()) {
            page.ops.add(new PdfOp.Rect(x0, y + 2, w, grandH, PdfStyle.NAVY, 0));
            float gb = y + 2 + PAD + PdfStyle.GRAND.ascent();
            text(x0 + PAD * 2, gb, doc.grandTotalLabel, PdfStyle.GRAND, PdfOp.Align.LEFT);
            text(RIGHT - PAD * 2, gb, doc.grandTotalValue, PdfStyle.GRAND, PdfOp.Align.RIGHT);
            y += grandH + 6;
        }
        for (DocumentData.Pair p : doc.afterTotals) {
            text(x0 + PAD, y + PdfStyle.BODY_BOLD.ascent(), p.label, PdfStyle.BODY_BOLD, PdfOp.Align.LEFT);
            text(RIGHT - PAD, y + PdfStyle.BODY_BOLD.ascent(), p.value, PdfStyle.BODY_BOLD, PdfOp.Align.RIGHT);
            y += lh;
        }
        if (doc.amountInWords != null) {
            y += 4;
            y = wrapped(LEFT, y, CONTENT_W, "Amount in words: " + doc.amountInWords, PdfStyle.BODY, PdfOp.Align.LEFT);
        }
        y += 12;
    }

    private void optional() {
        float bandH = PdfStyle.OPTIONAL_HEAD.lineHeight() + PAD * 2;
        ensure(bandH + 60);
        page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, bandH, PdfStyle.AMBER_LIGHT, PdfStyle.AMBER));
        text(LEFT + PAD * 2, y + PAD + PdfStyle.OPTIONAL_HEAD.ascent(), doc.optionalTitle,
                PdfStyle.OPTIONAL_HEAD, PdfOp.Align.LEFT);
        y += bandH + 4;
        if (doc.optionalIntro != null) {
            y = wrapped(LEFT, y, CONTENT_W, doc.optionalIntro, PdfStyle.SMALL, PdfOp.Align.LEFT) + 4;
        }
        table(doc.optionalItems, true);
        if (doc.optionalSummary != null) {
            ensure(PdfStyle.BODY_BOLD.lineHeight() + 10);
            y = wrapped(RIGHT, y - 4, CONTENT_W, doc.optionalSummary, PdfStyle.BODY_BOLD, PdfOp.Align.RIGHT) + 12;
        }
    }

    /** Any-column table with a navy header row that repeats on every page. */
    private void generalTable(DocumentData.Table t) {
        int n = t.headers.length;
        float total = 0;
        for (float w : t.weights) total += w;
        float[] x = new float[n + 1];
        x[0] = LEFT;
        for (int i = 0; i < n; i++) x[i + 1] = x[i] + CONTENT_W * t.weights[i] / total;
        float headH = PdfStyle.TABLE_HEAD.lineHeight() + PAD * 2;
        float titleH = t.title == null ? 0 : PdfStyle.HEADING.lineHeight() + 4;
        ensure(titleH + headH + PdfStyle.BODY.lineHeight() * 2 + PAD * 2);
        if (t.title != null) {
            text(LEFT, y + PdfStyle.HEADING.ascent(), t.title, PdfStyle.HEADING, PdfOp.Align.LEFT);
            y += titleH;
        }
        generalHeader(t, x, headH);
        for (int r = 0; r < t.rows.size(); r++) {
            String[] cells = t.rows.get(r);
            boolean bold = t.boldLastRow && r == t.rows.size() - 1;
            PdfStyle st = bold ? PdfStyle.BODY_BOLD : PdfStyle.BODY;
            List<List<String>> wrapped = new ArrayList<>();
            int lines = 1;
            for (int c = 0; c < n; c++) {
                String cell = c < cells.length && cells[c] != null ? cells[c] : "";
                List<String> l = t.right[c] ? java.util.Collections.singletonList(cell)
                        : wrap(cell, x[c + 1] - x[c] - PAD * 2, st);
                if (l.isEmpty()) l = java.util.Collections.singletonList("");
                wrapped.add(l);
                lines = Math.max(lines, l.size());
            }
            float h = PAD * 2 + lines * st.lineHeight();
            if (ensure(h)) generalHeader(t, x, headH);
            if (bold) page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, h, PdfStyle.LIGHT, 0));
            else if (r % 2 == 1) page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, h, PdfStyle.LIGHT, 0));
            for (int c = 0; c < n; c++) {
                float yy = y + PAD;
                for (String l : wrapped.get(c)) {
                    text(t.right[c] ? x[c + 1] - PAD : x[c] + PAD, yy + st.ascent(), l, st,
                            t.right[c] ? PdfOp.Align.RIGHT : PdfOp.Align.LEFT);
                    yy += st.lineHeight();
                }
            }
            line(LEFT, y + h, RIGHT, y + h, 0.5f, PdfStyle.BORDER);
            y += h;
        }
        y += 14;
    }

    private void generalHeader(DocumentData.Table t, float[] x, float h) {
        page.ops.add(new PdfOp.Rect(LEFT, y, CONTENT_W, h, PdfStyle.NAVY, 0));
        float base = y + PAD + PdfStyle.TABLE_HEAD.ascent();
        for (int c = 0; c < t.headers.length; c++) {
            text(t.right[c] ? x[c + 1] - PAD : x[c] + PAD, base, t.headers[c], PdfStyle.TABLE_HEAD,
                    t.right[c] ? PdfOp.Align.RIGHT : PdfOp.Align.LEFT);
        }
        y += h;
    }

    static final float SIGNATURE_W = 170f;
    static final float SIGNATURE_H = 62f;
    /** Taller box when a signature image is printed. */
    static final float SIGNATURE_H_IMAGE = 84f;

    /**
     * Terms / notes / payment details in the left column, signature box on the right,
     * so the signature does not need a page of its own.
     */
    private void closingBlock() {
        boolean hasSignature = doc.signatureFor != null;
        float textW = hasSignature ? CONTENT_W - SIGNATURE_W - 16 : CONTENT_W;
        boolean anySection = false;
        for (DocumentData.Section s : doc.sections) {
            if (s.body != null && !s.body.trim().isEmpty()) anySection = true;
        }
        if (hasSignature) {
            float firstSection = anySection ? PdfStyle.HEADING.lineHeight() + PdfStyle.BODY.lineHeight() * 2 : 0;
            ensure(Math.max(signatureHeight(), firstSection));
            signatureAt(y);
        }
        int signaturePage = pages.size();
        float signatureBottom = y + signatureHeight();
        for (DocumentData.Section s : doc.sections) {
            section(s, textW);
        }
        if (hasSignature && pages.size() == signaturePage) {
            y = Math.max(y, signatureBottom);
        }
    }

    private void section(DocumentData.Section s, float width) {
        if (s.body == null || s.body.trim().isEmpty()) return;
        ensure(PdfStyle.HEADING.lineHeight() + PdfStyle.BODY.lineHeight() * 2);
        if (s.title != null && !s.title.isEmpty()) {
            text(LEFT, y + PdfStyle.HEADING.ascent(), s.title, PdfStyle.HEADING, PdfOp.Align.LEFT);
            y += PdfStyle.HEADING.lineHeight() + 2;
        }
        for (String l : wrap(s.body.trim(), width, PdfStyle.BODY)) {
            ensure(PdfStyle.BODY.lineHeight());
            text(LEFT, y + PdfStyle.BODY.ascent(), l, PdfStyle.BODY, PdfOp.Align.LEFT);
            y += PdfStyle.BODY.lineHeight();
        }
        y += 8;
    }

    private float signatureHeight() {
        return doc.hasSignatureImage ? SIGNATURE_H_IMAGE : SIGNATURE_H;
    }

    private void signatureAt(float top) {
        float x0 = RIGHT - SIGNATURE_W;
        float boxH = signatureHeight();
        page.ops.add(new PdfOp.Rect(x0, top, SIGNATURE_W, boxH, 0, PdfStyle.BORDER));
        List<String> forLines = wrap("For " + doc.signatureFor, SIGNATURE_W - PAD * 3, PdfStyle.BODY_BOLD);
        float forBase = top + PAD + PdfStyle.BODY_BOLD.ascent();
        text(RIGHT - PAD * 1.5f, forBase, forLines.get(0), PdfStyle.BODY_BOLD, PdfOp.Align.RIGHT);
        float lineY = top + boxH - 16;
        if (doc.hasSignatureImage) {
            float imgTop = forBase + 4;
            page.ops.add(new PdfOp.Signature(x0 + 20, imgTop, SIGNATURE_W - 30, lineY - 2 - imgTop));
        }
        line(x0 + 20, lineY, RIGHT - 10, lineY, 0.6f, PdfStyle.GREY);
        text(RIGHT - PAD * 1.5f, lineY + 3 + PdfStyle.SMALL.ascent(), "Authorised Signatory", PdfStyle.SMALL, PdfOp.Align.RIGHT);
    }

    private void footers() {
        int n = pages.size();
        for (int i = 0; i < n; i++) {
            PdfPage p = pages.get(i);
            float fy = PdfPage.HEIGHT - M - FOOTER_H + 8;
            p.ops.add(new PdfOp.Line(LEFT, fy, RIGHT, fy, 0.5f, PdfStyle.BORDER));
            float base = fy + 4 + PdfStyle.FOOTER.ascent();
            p.ops.add(new PdfOp.Text(LEFT, base, doc.title + " " + doc.number, PdfStyle.FOOTER, PdfOp.Align.LEFT));
            p.ops.add(new PdfOp.Text(PdfPage.WIDTH / 2, base, doc.businessName, PdfStyle.FOOTER, PdfOp.Align.CENTER));
            p.ops.add(new PdfOp.Text(RIGHT, base, "Page " + (i + 1) + " of " + n, PdfStyle.FOOTER, PdfOp.Align.RIGHT));
        }
    }

    // ------------------------------------------------------------------ text helpers

    private void text(float x, float baseline, String s, PdfStyle st, PdfOp.Align a) {
        if (s == null || s.isEmpty()) return;
        page.ops.add(new PdfOp.Text(x, baseline, s, st, a));
    }

    private void line(float x1, float y1, float x2, float y2, float w, int color) {
        page.ops.add(new PdfOp.Line(x1, y1, x2, y2, w, color));
    }

    /** Draws wrapped text starting at top {@code top}; returns the y below the last line. */
    private float wrapped(float x, float top, float maxW, String s, PdfStyle st, PdfOp.Align a) {
        float yy = top;
        for (String l : wrap(s, maxW, st)) {
            text(x, yy + st.ascent(), l, st, a);
            yy += st.lineHeight();
        }
        return yy;
    }

    /** Word-wraps text to {@code maxW}. Respects line breaks; splits words longer than a line. */
    List<String> wrap(String s, float maxW, PdfStyle st) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String para : s.split("\n", -1)) {
            String[] words = para.trim().split("\\s+");
            StringBuilder lineBuf = new StringBuilder();
            for (String w : words) {
                if (w.isEmpty()) continue;
                while (measurer.width(w, st) > maxW && w.length() > 1) {
                    // Hard-break a very long word
                    int cut = w.length() - 1;
                    while (cut > 1 && measurer.width(w.substring(0, cut), st) > maxW) cut--;
                    if (lineBuf.length() > 0) {
                        out.add(lineBuf.toString());
                        lineBuf.setLength(0);
                    }
                    out.add(w.substring(0, cut));
                    w = w.substring(cut);
                }
                String candidate = lineBuf.length() == 0 ? w : lineBuf + " " + w;
                if (measurer.width(candidate, st) <= maxW) {
                    lineBuf.setLength(0);
                    lineBuf.append(candidate);
                } else {
                    if (lineBuf.length() > 0) out.add(lineBuf.toString());
                    lineBuf.setLength(0);
                    lineBuf.append(w);
                }
            }
            out.add(lineBuf.toString());
        }
        // Drop trailing empty lines
        while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) out.remove(out.size() - 1);
        return out;
    }
}
