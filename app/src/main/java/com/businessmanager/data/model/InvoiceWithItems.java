package com.businessmanager.data.model;

import androidx.room.Embedded;
import androidx.room.Relation;

import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;

import java.util.List;

public class InvoiceWithItems {
    @Embedded
    public Invoice invoice;

    @Relation(parentColumn = "id", entityColumn = "invoice_id")
    public List<InvoiceItem> items;
}
