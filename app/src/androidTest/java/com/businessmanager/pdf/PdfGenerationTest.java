package com.businessmanager.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Writes real PDFs with Android's PdfDocument and reads them back with PdfRenderer. */
@RunWith(AndroidJUnit4.class)
public class PdfGenerationTest {

    private static QuotationItem item(String name, long qty, long rate, boolean optional) {
        QuotationItem it = new QuotationItem();
        it.itemName = name;
        it.quantityMilli = qty;
        it.ratePaise = rate;
        it.amountPaise = qty * rate / 1000;
        it.unit = "pcs";
        it.isOptional = optional;
        return it;
    }

    private static DocumentData data(int itemCount) {
        List<QuotationItem> items = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) items.add(item("Item " + i, 1_000, 10_000, false));
        items.add(item("Circular-type lighting", 1_000, 1_500_000, true));
        Quotation q = new Quotation();
        q.quotationNumber = "QT-TEST-001";
        q.quotationDate = 20_000;
        q.grandTotalPaise = itemCount * 10_000L;
        q.subtotalPaise = q.grandTotalPaise;
        q.optionalUnselectedPaise = 1_500_000;
        BusinessProfile p = new BusinessProfile();
        p.businessName = "Test Business";
        Customer c = new Customer();
        c.name = "Milan Tower";
        return DocumentDataFactory.quotation(q, items, c, p, false);
    }

    private static int pageCount(File f) throws Exception {
        try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer r = new PdfRenderer(fd)) {
            PdfRenderer.Page page = r.openPage(0);
            assertEquals(595, page.getWidth());   // A4 width in points
            assertEquals(842, page.getHeight());  // A4 height in points
            page.close();
            return r.getPageCount();
        }
    }

    @Test
    public void shortQuotationIsOneA4Page() throws Exception {
        Context ctx = ApplicationProvider.getApplicationContext();
        File f = PdfFiles.pdfFile(ctx, "QT-TEST-short");
        int pages = new AndroidPdfWriter().write(data(9), null, f);
        assertTrue(f.length() > 1000);
        assertEquals(1, pages);
        assertEquals(1, pageCount(f));
    }

    @Test
    public void longQuotationHasSeveralPages() throws Exception {
        Context ctx = ApplicationProvider.getApplicationContext();
        File f = PdfFiles.pdfFile(ctx, "QT-TEST-long");
        int pages = new AndroidPdfWriter().write(data(80), null, f);
        assertTrue(pages >= 3);
        assertEquals(pages, pageCount(f));
    }
}
