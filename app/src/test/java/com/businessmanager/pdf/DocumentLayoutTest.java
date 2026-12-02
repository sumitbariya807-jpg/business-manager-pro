package com.businessmanager.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class DocumentLayoutTest {

    /** Approximates Helvetica: average glyph ~0.5 em (bold a little wider). */
    private static final TextMeasurer FAKE = (text, style) -> text.length() * style.size * (style.bold ? 0.56f : 0.5f);

    private static QuotationItem item(String name, long qty, long rate, boolean optional, boolean selected) {
        QuotationItem it = new QuotationItem();
        it.itemName = name;
        it.quantityMilli = qty;
        it.ratePaise = rate;
        it.amountPaise = qty * rate / 1000;
        it.unit = "pcs";
        it.isOptional = optional;
        it.isSelected = selected;
        return it;
    }

    private static List<QuotationItem> milanItems() {
        List<QuotationItem> l = new ArrayList<>();
        l.add(item("Kitchen setup (20 x 25)", 500_000, 1_000, false, false));
        l.add(item("Fans", 5_000, 20_000, false, false));
        l.add(item("Chairs", 50_000, 1_500, false, false));
        l.add(item("Coolers", 4_000, 200_000, false, false));
        l.add(item("LED Lights", 15_000, 20_000, false, false));
        l.add(item("Carpet", 2_000_000, 400, false, false));
        l.add(item("Tables", 12_000, 20_000, false, false));
        l.add(item("Ceiling Lighting", 20_000, 25_000, false, false));
        l.add(item("Transport (both ways)", 1_000, 300_000, false, false));
        l.add(item("Circular-type lighting", 1_000, 1_500_000, true, false));
        return l;
    }

    private static Quotation milanQuote() {
        Quotation q = new Quotation();
        q.quotationNumber = "QT-2026-001";
        q.quotationDate = java.time.LocalDate.of(2026, 10, 31).toEpochDay();
        q.subtotalPaise = 3_615_000;
        q.grandTotalPaise = 3_615_000;
        q.optionalUnselectedPaise = 1_500_000;
        q.projectName = "Kitchen and dining setup";
        q.terms = "50% advance. Balance on completion.";
        return q;
    }

    private static BusinessProfile profile() {
        BusinessProfile p = new BusinessProfile();
        p.businessName = "Shree Mandap & Lighting";
        p.address = "12 Market Road, Pune";
        p.phone = "9876500000";
        return p;
    }

    private static Customer milan() {
        Customer c = new Customer();
        c.name = "Milan Tower";
        c.phone = "9876543210";
        return c;
    }

    @Test
    public void milanTowerQuotationFitsOnOnePage() {
        DocumentData d = DocumentDataFactory.quotation(milanQuote(), milanItems(), milan(), profile(), false);
        List<PdfPage> pages = new DocumentLayout(FAKE).layout(d);
        assertEquals(1, pages.size());
        String text = pages.get(0).allText();
        assertTrue(text.contains("QUOTATION"));
        assertTrue(text.contains("Quotation No.\nQT-2026-001"));
        assertTrue(text.contains("Shree Mandap & Lighting"));
        assertTrue(text.contains("Milan Tower"));
        assertTrue(text.contains("Rs. 36,150.00"));                  // grand total
        assertTrue(text.contains("OPTIONAL UPGRADES"));
        assertTrue(text.contains("OPTIONAL UPGRADE - Not included in Grand Total"));
        assertTrue(text.contains("Grand Total if all upgrades are chosen: Rs. 51,150.00"));
        assertTrue(text.contains("Rupees Thirty-Six Thousand One Hundred Fifty Only"));
        assertTrue(text.contains("2,000"));                          // carpet sq. ft. with grouping
        assertTrue(text.contains("Page 1 of 1"));
        assertTrue(text.contains("50% advance"));
        assertFalse(text.contains("Authorised Signatory"));           // quotations have no signatory box
        // The upgrade is NOT in the main item table: its row number restarts at 1 in the upgrade table.
        assertFalse(text.contains("Selected upgrades"));
    }

    @Test
    public void longQuotationPaginatesWithRepeatedHeaderAndPageNumbers() {
        List<QuotationItem> many = new ArrayList<>();
        for (int i = 0; i < 90; i++) many.add(item("Decoration item number " + i, 1_000, 10_000, false, false));
        DocumentData d = DocumentDataFactory.quotation(milanQuote(), many, milan(), profile(), true);
        List<PdfPage> pages = new DocumentLayout(FAKE).layout(d);
        assertTrue("expected several pages, got " + pages.size(), pages.size() >= 3);
        int n = pages.size();
        for (int i = 0; i < n; i++) {
            String t = pages.get(i).allText();
            assertTrue("page " + (i + 1) + " footer", t.contains("Page " + (i + 1) + " of " + n));
            if (i > 0) assertTrue("continued header", t.contains("(continued)"));
            assertTrue("table header on page " + (i + 1), t.contains("Amount (Rs.)") || i == n - 1);
        }
        assertTrue(pages.get(0).ops.get(0) instanceof PdfOp.Logo);
        // Every text op stays inside the printable area
        for (PdfPage p : pages) {
            for (PdfOp op : p.ops) {
                if (op instanceof PdfOp.Text) {
                    float b = ((PdfOp.Text) op).baseline;
                    assertTrue("text below page bottom: " + b, b < PdfPage.HEIGHT - 20);
                }
            }
        }
    }

    @Test
    public void wrapsLongTextAndWords() {
        DocumentLayout l = new DocumentLayout(FAKE);
        PdfStyle s = PdfStyle.BODY; // 4.5 pt per char
        List<String> lines = l.wrap("one two three four five six", 45f, s); // 10 chars per line
        assertEquals("one two", lines.get(0));
        assertEquals(3, lines.size());
        List<String> hard = l.wrap("abcdefghijklmnopqrstuvwxyz", 45f, s);
        assertEquals("abcdefghij", hard.get(0));
        assertEquals(3, hard.size());
        assertEquals(2, l.wrap("line1\nline2", 200f, s).size());
    }

    @Test
    public void paymentDetailsOnlyOnAcceptedQuotations() {
        Quotation q = milanQuote();
        q.status = com.businessmanager.data.entity.QuotationStatus.PENDING;
        DocumentData pending = DocumentDataFactory.quotation(q, milanItems(), milan(), profile(), false);
        for (DocumentData.Section sec : pending.sections) {
            org.junit.Assert.assertNotEquals("Payment Details", sec.title);
        }
        q.status = com.businessmanager.data.entity.QuotationStatus.ACCEPTED;
        DocumentData accepted = DocumentDataFactory.quotation(q, milanItems(), milan(), profile(), false);
        boolean found = false;
        for (DocumentData.Section sec : accepted.sections) found |= "Payment Details".equals(sec.title);
        org.junit.Assert.assertTrue(found);
    }

    @Test
    public void signatureImageMakesTallerBoxWithImageSlot() {
        DocumentData d = DocumentDataFactory.quotation(milanQuote(), milanItems(), milan(), profile(), false);
        d.signatureFor = "Shree Mandap & Lighting"; // as on an invoice
        d.hasSignatureImage = true;
        List<PdfPage> pages = new DocumentLayout(FAKE).layout(d);
        PdfOp.Signature slot = null;
        for (PdfPage p : pages) for (PdfOp op : p.ops) if (op instanceof PdfOp.Signature) slot = (PdfOp.Signature) op;
        org.junit.Assert.assertNotNull(slot);
        org.junit.Assert.assertTrue(slot.h >= 30); // enough room for a readable signature
        org.junit.Assert.assertTrue(slot.x + slot.w <= PdfPage.WIDTH);
    }

    @Test
    public void daysShownUnderItemName() {
        org.junit.Assert.assertEquals("For 3 days (rate per day)", DocumentDataFactory.withDays(null, 3));
        org.junit.Assert.assertEquals("For 2 days (rate per day) · White covers", DocumentDataFactory.withDays("White covers", 2));
        org.junit.Assert.assertEquals("White covers", DocumentDataFactory.withDays("White covers", 1));
    }

    @Test
    public void signatureOnlyOnInvoicesNotQuotations() {
        DocumentData q = DocumentDataFactory.quotation(milanQuote(), milanItems(), milan(), profile(), false);
        org.junit.Assert.assertFalse(q.allowSignatureImage);
        org.junit.Assert.assertNull(q.signatureFor); // no signatory box at all on quotations
        for (PdfPage pg : new DocumentLayout(FAKE).layout(q)) {
            for (PdfOp op : pg.ops) {
                if (op instanceof PdfOp.Text) {
                    org.junit.Assert.assertFalse(((PdfOp.Text) op).text.contains("Authorised Signatory"));
                }
            }
        }
        Quotation accepted = milanQuote();
        accepted.status = com.businessmanager.data.entity.QuotationStatus.ACCEPTED;
        org.junit.Assert.assertFalse(DocumentDataFactory.quotation(accepted, milanItems(), milan(), profile(), false).allowSignatureImage);
        org.junit.Assert.assertTrue(new DocumentData().allowSignatureImage); // invoices / receipts default
    }
}
