package com.dinelink.core.util;

/**
 * Checks for postconditions and invariants (design by contract).
 *
 * <p>Why not Java's {@code assert}? Android never turns assertions on in the app, so an
 * {@code assert} line would only ever run inside the unit tests. {@code Contract.ensure(...)} runs
 * everywhere, so a broken bill total or cart is caught on the phone too. Preconditions (bad input
 * from a caller) throw {@link IllegalArgumentException} in each method instead.</p>
 */
public final class Contract {

    private Contract() { }

    /**
     * @param condition what must be true after the method (or at all times, for an invariant)
     * @param what      short description used in the error message
     * @throws IllegalStateException if the condition is false (the code itself has a bug)
     */
    public static void ensure(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("Contract broken: " + what);
        }
    }
}
