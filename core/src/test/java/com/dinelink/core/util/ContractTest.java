package com.dinelink.core.util;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Contract.ensure: true passes silently, false throws IllegalStateException naming the rule. */
public class ContractTest {

    @Test
    public void ensure_true_doesNothing() {
        Contract.ensure(true, "always true");
        assertTrue(true);
    }

    @Test
    public void ensure_false_throwsWithRuleName() {
        try {
            Contract.ensure(false, "shares add up to the total");
            org.junit.Assert.fail("expected IllegalStateException");
        } catch (IllegalStateException e) {
            assertTrue(e.getMessage().contains("shares add up to the total"));
        }
    }
}
