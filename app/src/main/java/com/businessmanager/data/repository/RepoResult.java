package com.businessmanager.data.repository;

import androidx.annotation.Nullable;

/**
 * Result of a repository write. Repositories never throw to the UI: they return either
 * {@code ok(data)} or an error with a message that can be shown directly to the user.
 */
public final class RepoResult<T> {

    public enum Code {
        OK,
        /** Bad input, e.g. empty name or negative amount. */
        VALIDATION,
        NOT_FOUND,
        /** Blocked by business rules or database constraints (e.g. delete customer with invoices). */
        CONFLICT,
        /** Looks like a payment that was already recorded. Ask the user, then retry with confirm=true. */
        POSSIBLE_DUPLICATE,
        ERROR
    }

    public final Code code;
    @Nullable
    public final T data;
    @Nullable
    public final String message;

    private RepoResult(Code code, @Nullable T data, @Nullable String message) {
        this.code = code;
        this.data = data;
        this.message = message;
    }

    public static <T> RepoResult<T> ok(T data) {
        return new RepoResult<>(Code.OK, data, null);
    }

    public static <T> RepoResult<T> error(Code code, String message) {
        return new RepoResult<>(code, null, message);
    }

    public boolean isOk() {
        return code == Code.OK;
    }
}
