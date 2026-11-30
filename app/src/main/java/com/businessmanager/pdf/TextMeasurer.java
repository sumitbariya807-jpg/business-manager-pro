package com.businessmanager.pdf;

/** Measures text width in PDF points. Android uses Paint; tests use a fake. */
public interface TextMeasurer {
    float width(String text, PdfStyle style);
}
