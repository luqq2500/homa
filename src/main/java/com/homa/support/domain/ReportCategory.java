package com.homa.support.domain;

/**
 * What a report is about (REPORT-2). Only the customer can report a Provider No Show, and only the provider a Customer
 * No Show; Property Damage, Safety & Misconduct and Other can come from both.
 */
public enum ReportCategory {
    PROVIDER_NO_SHOW("Provider No Show", Party.CUSTOMER),
    CUSTOMER_NO_SHOW("Customer No Show", Party.PROVIDER),
    PROPERTY_DAMAGE("Property Damage", null),
    SAFETY_AND_MISCONDUCT("Safety & Misconduct", null),
    OTHER("Other", null);

    private final String label;
    private final Party onlyFiler;

    ReportCategory(String label, Party onlyFiler) {
        this.label = label;
        this.onlyFiler = onlyFiler;
    }

    public String label() {
        return label;
    }

    public boolean allowedFor(Party filer) {
        return onlyFiler == null || onlyFiler == filer;
    }

    /** A no-show is confirmed by Support, and money moves with it. The other reports are settled case by case (REPORT-9). */
    public boolean noShow() {
        return this == PROVIDER_NO_SHOW || this == CUSTOMER_NO_SHOW;
    }
}
