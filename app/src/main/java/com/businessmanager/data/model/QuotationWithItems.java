package com.businessmanager.data.model;

import androidx.room.Embedded;
import androidx.room.Relation;

import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;

import java.util.List;

public class QuotationWithItems {
    @Embedded
    public Quotation quotation;

    @Relation(parentColumn = "id", entityColumn = "quotation_id")
    public List<QuotationItem> items;
}
