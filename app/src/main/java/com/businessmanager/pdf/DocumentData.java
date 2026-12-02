package com.businessmanager.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything printed on a quotation, invoice or receipt, already formatted as text.
 * Built by DocumentDataFactory from database records; laid out by DocumentLayout.
 */
public final class DocumentData {

    public static final class Row {
        public final String name;
        public final String description; // may be null
        public final String quantity;
        public final String unit;
        public final String rate;
        public final String amount;
        /** Small extra line under the name, e.g. "Not included in total". May be null. */
        public final String note;

        public Row(String name, String description, String quantity, String unit, String rate,
                   String amount, String note) {
            this.name = name;
            this.description = description;
            this.quantity = quantity;
            this.unit = unit;
            this.rate = rate;
            this.amount = amount;
            this.note = note;
        }
    }

    public static final class Pair {
        public final String label;
        public final String value;

        public Pair(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    public static final class Section {
        public final String title;
        public final String body;

        public Section(String title, String body) {
            this.title = title;
            this.body = body;
        }
    }

    /** A general table with any columns (payment history, report rows ...). */
    public static final class Table {
        public final String title;
        public final String[] headers;
        /** Relative column widths, e.g. {3, 1, 1}. */
        public final float[] weights;
        /** true = right-aligned column (amounts). */
        public final boolean[] right;
        public final List<String[]> rows = new ArrayList<>();
        /** Print the last row in bold (a "Total" row). */
        public boolean boldLastRow;

        public Table(String title, String[] headers, float[] weights, boolean[] right) {
            this.title = title;
            this.headers = headers;
            this.weights = weights;
            this.right = right;
        }

        public Table row(String... cells) {
            rows.add(cells);
            return this;
        }
    }

    /** "QUOTATION", "INVOICE", "PAYMENT RECEIPT" */
    public String title = "";
    /** e.g. QT-2026-001, used in the footer. */
    public String number = "";
    /** Right-hand header lines: Quotation No., Date, Valid until ... */
    public final List<Pair> meta = new ArrayList<>();

    public String businessName = "";
    public final List<String> businessLines = new ArrayList<>();
    public boolean hasLogo;

    public String partyTitle = "Bill To";
    /** First line is printed bold (customer name). */
    public final List<String> partyLines = new ArrayList<>();
    public String projectTitle = "Project / Event";
    public final List<String> projectLines = new ArrayList<>();

    public final List<Row> items = new ArrayList<>();
    /** Subtotal, discount, tax, transport ... (not the grand total). */
    public final List<Pair> totals = new ArrayList<>();
    public String grandTotalLabel = "Grand Total";
    public String grandTotalValue = "";
    /** Lines printed after the grand total, e.g. Paid / Balance due on invoices. */
    public final List<Pair> afterTotals = new ArrayList<>();
    public String amountInWords;

    public String optionalTitle = "OPTIONAL UPGRADES";
    public String optionalIntro;
    public final List<Row> optionalItems = new ArrayList<>();
    public String optionalSummary;

    /** Extra tables printed after totals / optional upgrades. */
    public final List<Table> tables = new ArrayList<>();
    public final List<Section> sections = new ArrayList<>();
    public String signatureFor;
    /** A signature image is drawn in the signatory box (set by PdfService when one is saved). */
    public boolean hasSignatureImage;
    /**
     * Whether this kind of document may carry the saved signature. False for quotations: the
     * signature is printed only once the work is confirmed (invoices and receipts).
     */
    public boolean allowSignatureImage = true;
}
