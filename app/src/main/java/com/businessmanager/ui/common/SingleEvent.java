package com.businessmanager.ui.common;

/**
 * Wraps a one-time result (e.g. "saved") delivered through LiveData, so it is handled once
 * and not shown again after the screen rotates.
 */
public final class SingleEvent<T> {

    private final T content;
    private boolean handled;

    public SingleEvent(T content) {
        this.content = content;
    }

    /** Returns the content the first time, null afterwards. */
    public T getIfNotHandled() {
        if (handled) return null;
        handled = true;
        return content;
    }
}
