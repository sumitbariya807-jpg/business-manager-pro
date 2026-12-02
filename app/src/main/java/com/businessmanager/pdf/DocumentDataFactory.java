package com.businessmanager.pdf;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.utils.AmountInWords;
import com.businessmanager.utils.BillCalculator;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.InvoiceStatusCalculator;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.utils.TransportCalc;

import java.util.ArrayList;
import java.util.List;

/** Turns database records into the formatted text printed on PDFs. */
public final class DocumentDataFactory {

    private DocumentDataFactory() {
    }

    public static DocumentData quotation(Quotation q, List<QuotationItem> items, Customer c,
                                         BusinessProfile p, boolean hasLogo) {
        DocumentData d = new DocumentData();
        d.title = "QUOTATION";
        d.number = q.quotationNumber;
        d.meta.add(new DocumentData.Pair("Quotation No.", q.quotationNumber));
        d.meta.add(new DocumentData.Pair("Date", Formatters.date(q.quotationDate)));
        if (q.validUntil != null) d.meta.add(new DocumentData.Pair("Valid until", Formatters.date(q.validUntil)));
        business(d, p, hasLogo);

        d.partyTitle = "Quotation For";
        party(d, c);
        d.projectTitle = "Project / Event";
        if (q.projectName != null) d.projectLines.add(q.projectName);
        if (q.eventLocation != null) d.projectLines.add("Location: " + q.eventLocation);
        if (q.description != null) d.projectLines.add(q.description);

        long regular = 0, selectedUpgrades = 0;
        List<QuotationItem> optional = new ArrayList<>();
        for (QuotationItem it : items) {
            if (it.isOptional) {
                optional.add(it);
                if (it.isSelected) selectedUpgrades += it.amountPaise;
            } else {
                d.items.add(row(it.itemName, it.description, it.quantityMilli, it.unit, it.ratePaise, it.amountPaise, null, it.days));
                regular += it.amountPaise;
            }
        }
        if (selectedUpgrades > 0) {
            d.totals.add(new DocumentData.Pair("Items total", MoneyUtils.format(regular)));
            d.totals.add(new DocumentData.Pair("Selected upgrades", MoneyUtils.format(selectedUpgrades)));
        }
        d.totals.add(new DocumentData.Pair("Subtotal", MoneyUtils.format(q.subtotalPaise)));
        charges(d, q.discountPaise, q.taxRateBp, q.taxPaise, q.transportType, q.transportPaise,
                q.additionalChargesLabel, q.additionalChargesPaise);
        d.grandTotalLabel = "Grand Total";
        d.grandTotalValue = MoneyUtils.format(q.grandTotalPaise);
        d.amountInWords = AmountInWords.rupees(q.grandTotalPaise);

        if (!optional.isEmpty()) {
            d.optionalTitle = "OPTIONAL UPGRADES";
            d.optionalIntro = "These upgrades are optional. Only those marked \"Included\" are part of the Grand Total above.";
            for (QuotationItem it : optional) {
                d.optionalItems.add(rowDays(it.days, it.itemName, it.description, it.quantityMilli, it.unit, it.ratePaise,
                        it.amountPaise, it.isSelected ? "OPTIONAL UPGRADE - Included in Grand Total"
                                : "OPTIONAL UPGRADE - Not included in Grand Total"));
            }
            if (q.optionalUnselectedPaise > 0) {
                long withAll = totalWithAllUpgrades(q, items);
                d.optionalSummary = "Grand Total if all upgrades are chosen: " + MoneyUtils.format(withAll);
            }
        }
        d.sections.add(new DocumentData.Section("Terms & Conditions",
                q.terms != null ? q.terms : p != null ? p.defaultQuotationTerms : null));
        d.sections.add(new DocumentData.Section("Notes", q.notes));
        // Bank / UPI details only once the customer has accepted (or it is invoiced);
        // a quotation that is still being discussed does not ask for money.
        if (p != null && q.status == QuotationStatus.ACCEPTED) {
            d.sections.add(new DocumentData.Section("Payment Details", p.bankDetails));
        }
        d.signatureFor = p != null && !p.businessName.isEmpty() ? p.businessName : null;
        // Quotations have no signatory box; signing starts once it becomes an invoice.
        d.signatureFor = null;
        d.allowSignatureImage = false;
        return d;
    }

    /**
     * Invoice PDF. Shows amount received and balance due, plus the list of payments.
     *
     * @param quotationNumber number of the quotation it was converted from, or null
     */
    public static DocumentData invoice(Invoice inv, List<InvoiceItem> items, Customer c, BusinessProfile p,
                                       boolean hasLogo, List<PaymentListItem> payments, String quotationNumber,
                                       long todayEpochDay) {
        DocumentData d = new DocumentData();
        boolean taxInvoice = p != null && p.gstin != null && inv.taxRateBp > 0;
        d.title = (taxInvoice ? "TAX INVOICE" : "INVOICE")
                + (inv.status == InvoiceStatus.DRAFT ? " (DRAFT)" : inv.status == InvoiceStatus.CANCELLED ? " (CANCELLED)" : "");
        d.number = inv.invoiceNumber;
        d.meta.add(new DocumentData.Pair("Invoice No.", inv.invoiceNumber));
        d.meta.add(new DocumentData.Pair("Invoice date", Formatters.date(inv.invoiceDate)));
        d.meta.add(new DocumentData.Pair("Due date", Formatters.date(inv.dueDate)));
        InvoiceStatus st = InvoiceStatusCalculator.effectiveStatus(inv.status, inv.totalPaise, inv.amountPaidPaise,
                inv.dueDate, todayEpochDay);
        d.meta.add(new DocumentData.Pair("Status", Formatters.enumLabel(st.name())));
        if (quotationNumber != null) d.meta.add(new DocumentData.Pair("Quotation ref.", quotationNumber));
        business(d, p, hasLogo);
        d.partyTitle = "Bill To";
        party(d, c);
        if (inv.projectName != null) d.projectLines.add(inv.projectName);
        if (inv.eventLocation != null) d.projectLines.add("Location: " + inv.eventLocation);

        for (InvoiceItem it : items) {
            d.items.add(row(it.itemName, it.description, it.quantityMilli, it.unit, it.ratePaise, it.amountPaise, null, it.days));
        }
        d.totals.add(new DocumentData.Pair("Subtotal", MoneyUtils.format(inv.subtotalPaise)));
        charges(d, inv.discountPaise, inv.taxRateBp, inv.taxPaise, inv.transportType, inv.transportPaise,
                inv.additionalChargesLabel, inv.additionalChargesPaise);
        d.grandTotalLabel = "Invoice Total";
        d.grandTotalValue = MoneyUtils.format(inv.totalPaise);
        if (inv.status != InvoiceStatus.DRAFT && inv.status != InvoiceStatus.CANCELLED) {
            d.afterTotals.add(new DocumentData.Pair("Amount received", MoneyUtils.format(inv.amountPaidPaise)));
            d.afterTotals.add(new DocumentData.Pair("Balance due", MoneyUtils.format(inv.balancePaise())));
        }
        d.amountInWords = AmountInWords.rupees(inv.totalPaise);

        if (payments != null && !payments.isEmpty()) {
            DocumentData.Table t = new DocumentData.Table("Payments received",
                    new String[]{"Receipt No.", "Date", "Mode", "Reference", "Amount (Rs.)"},
                    new float[]{1.3f, 1.1f, 1f, 1.6f, 1.2f}, new boolean[]{false, false, false, false, true});
            long sum = 0;
            for (PaymentListItem pay : payments) {
                t.row(pay.receiptNumber, Formatters.date(pay.paymentDate), Formatters.enumLabel(pay.mode.name()),
                        pay.transactionReference == null ? "" : pay.transactionReference, MoneyUtils.formatPlain(pay.amountPaise));
                sum += pay.amountPaise;
            }
            t.row("Total received", "", "", "", MoneyUtils.formatPlain(sum));
            t.boldLastRow = true;
            d.tables.add(t);
        }
        d.sections.add(new DocumentData.Section("Terms & Conditions",
                inv.terms != null ? inv.terms : p != null ? p.defaultInvoiceTerms : null));
        d.sections.add(new DocumentData.Section("Notes", inv.notes));
        if (inv.status == InvoiceStatus.CANCELLED && inv.cancelReason != null) {
            d.sections.add(new DocumentData.Section("Cancelled", inv.cancelReason));
        }
        if (p != null) d.sections.add(new DocumentData.Section("Payment Details", p.bankDetails));
        d.signatureFor = p != null && !p.businessName.isEmpty() ? p.businessName : null;
        return d;
    }

    /**
     * Payment receipt PDF.
     *
     * @param inv invoice the payment was allocated to (already updated with this payment), or null
     */
    public static DocumentData receipt(PaymentListItem pay, String notes, Customer c, BusinessProfile p,
                                       boolean hasLogo, Invoice inv) {
        DocumentData d = new DocumentData();
        d.title = "PAYMENT RECEIPT";
        d.number = pay.receiptNumber;
        d.meta.add(new DocumentData.Pair("Receipt No.", pay.receiptNumber));
        d.meta.add(new DocumentData.Pair("Date", Formatters.date(pay.paymentDate)));
        d.meta.add(new DocumentData.Pair("Payment mode", Formatters.enumLabel(pay.mode.name())));
        if (pay.transactionReference != null) d.meta.add(new DocumentData.Pair("Reference", pay.transactionReference));
        business(d, p, hasLogo);
        d.partyTitle = "Received From";
        party(d, c);
        d.projectTitle = "Payment For";
        if (inv != null) {
            d.projectLines.add("Invoice " + inv.invoiceNumber);
            d.projectLines.add("Invoice date: " + Formatters.date(inv.invoiceDate));
            if (inv.projectName != null) d.projectLines.add(inv.projectName);
        } else {
            d.projectLines.add("Advance / on-account payment");
        }
        d.grandTotalLabel = "Amount Received";
        d.grandTotalValue = MoneyUtils.format(pay.amountPaise);
        if (inv != null) {
            d.afterTotals.add(new DocumentData.Pair("Invoice total", MoneyUtils.format(inv.totalPaise)));
            d.afterTotals.add(new DocumentData.Pair("Received to date", MoneyUtils.format(inv.amountPaidPaise)));
            d.afterTotals.add(new DocumentData.Pair("Balance due", MoneyUtils.format(inv.balancePaise())));
        }
        d.amountInWords = AmountInWords.rupees(pay.amountPaise);
        d.sections.add(new DocumentData.Section("Notes", notes));
        d.sections.add(new DocumentData.Section("", "Thank you for your payment. This is a computer-generated receipt."));
        d.signatureFor = p != null && !p.businessName.isEmpty() ? p.businessName : null;
        return d;
    }

    /** Re-runs the bill with every optional upgrade selected (tax is applied to upgrades too). */
    static long totalWithAllUpgrades(Quotation q, List<QuotationItem> items) {
        List<BillCalculator.Line> lines = new ArrayList<>();
        for (QuotationItem it : items) {
            lines.add(new BillCalculator.SimpleLine(it.quantityMilli, it.ratePaise, it.isOptional, true, it.days));
        }
        return BillCalculator.calculate(lines, q.discountPaise, q.taxRateBp, q.transportPaise,
                q.additionalChargesPaise).grandTotalPaise;
    }

    // ------------------------------------------------------------------ shared pieces

    public static void business(DocumentData d, BusinessProfile p, boolean hasLogo) {
        d.hasLogo = hasLogo;
        if (p == null) return;
        d.businessName = p.businessName;
        if (!p.address.isEmpty()) d.businessLines.add(p.address);
        if (!p.phone.isEmpty()) d.businessLines.add("Phone: " + p.phone);
        if (!p.email.isEmpty()) d.businessLines.add("Email: " + p.email);
        if (p.gstin != null) d.businessLines.add("GSTIN: " + p.gstin);
    }

    static void party(DocumentData d, Customer c) {
        if (c == null) return;
        d.partyLines.add(c.name);
        if (c.companyName != null && !c.companyName.equals(c.name)) d.partyLines.add(c.companyName);
        if (!c.phone.isEmpty()) d.partyLines.add("Phone: " + c.phone);
        if (c.email != null) d.partyLines.add("Email: " + c.email);
        if (c.address != null) d.partyLines.add(c.address);
    }

    static void charges(DocumentData d, long discount, int taxBp, long tax, TransportType tt, long transport,
                        String additionalLabel, long additional) {
        if (discount > 0) d.totals.add(new DocumentData.Pair("Discount", "- " + MoneyUtils.format(discount)));
        if (taxBp > 0) d.totals.add(new DocumentData.Pair("GST @ " + QuantityUtils.formatPercentBp(taxBp) + "%",
                MoneyUtils.format(tax)));
        if (tt != TransportType.NONE && transport > 0) {
            d.totals.add(new DocumentData.Pair(TransportCalc.label(tt), MoneyUtils.format(transport)));
        }
        if (additional > 0) {
            d.totals.add(new DocumentData.Pair(additionalLabel != null ? additionalLabel : "Additional charges",
                    MoneyUtils.format(additional)));
        }
    }

    static DocumentData.Row row(String name, String desc, long qtyMilli, String unit, long rate, long amount, String note) {
        return row(name, desc, qtyMilli, unit, rate, amount, note, 1);
    }

    /** With rental days: "For 3 days (rate per day)" is shown under the item name. */
    static DocumentData.Row row(String name, String desc, long qtyMilli, String unit, long rate, long amount, String note, int days) {
        return new DocumentData.Row(name, withDays(desc, days), QuantityUtils.formatMilliGrouped(qtyMilli), unit,
                MoneyUtils.formatPlain(rate), MoneyUtils.formatPlain(amount), note);
    }

    private static DocumentData.Row rowDays(int days, String name, String desc, long qtyMilli, String unit, long rate,
                                            long amount, String note) {
        return row(name, desc, qtyMilli, unit, rate, amount, note, days);
    }

    static String withDays(String desc, int days) {
        if (days <= 1) return desc;
        String d = "For " + days + " days (rate per day)";
        return desc == null || desc.trim().isEmpty() ? d : d + " · " + desc;
    }
}
