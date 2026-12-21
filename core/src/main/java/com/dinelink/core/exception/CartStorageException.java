package com.dinelink.core.exception;

/**
 * Thrown by {@link com.dinelink.core.cart.CartStore} when the cart file cannot be written or read
 * (disk full, file damaged, broken JSON). It wraps the low-level {@code IOException} or
 * {@code JSONException} so callers only deal with one cart-specific problem.
 */
public class CartStorageException extends Exception {

    /**
     * @param message what went wrong, for the log
     * @param cause   the original I/O or JSON error
     */
    public CartStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
