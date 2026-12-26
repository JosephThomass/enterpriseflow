package dev.enterpriseflow.core.client;

/** What an API key of a client may do (CLIENT-3). Used as Spring Security authorities. */
public enum ClientPermission {
    INVOICE_SUBMIT,
    INVOICE_READ,
    TRANSACTION_READ,
    BULK_UPLOAD
}
