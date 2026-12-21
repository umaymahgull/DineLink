package com.dinelink.core.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.dinelink.core.exception.IllegalOrderTransitionException;
import com.dinelink.core.model.OrderStatus;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/**
 * STATE pattern tests. White-box: every allowed arrow of the status flow and every end state.
 * Black-box: wrong moves throw IllegalOrderTransitionException with both statuses in it.
 */
public class OrderLifecycleTest {

    private static final List<String> ALL = Arrays.asList(OrderStatus.PENDING, OrderStatus.ACCEPTED,
            OrderStatus.COOKING, OrderStatus.READY, OrderStatus.SERVED, OrderStatus.REJECTED, OrderStatus.CANCELLED);

    @Test
    public void canMoveTo_allowedArrows_true() {
        assertTrue(OrderLifecycle.of(OrderStatus.PENDING).canMoveTo(OrderStatus.ACCEPTED));
        assertTrue(OrderLifecycle.of(OrderStatus.PENDING).canMoveTo(OrderStatus.REJECTED));
        assertTrue(OrderLifecycle.of(OrderStatus.PENDING).canMoveTo(OrderStatus.CANCELLED));
        assertTrue(OrderLifecycle.of(OrderStatus.ACCEPTED).canMoveTo(OrderStatus.COOKING));
        assertTrue(OrderLifecycle.of(OrderStatus.ACCEPTED).canMoveTo(OrderStatus.CANCELLED));
        assertTrue(OrderLifecycle.of(OrderStatus.COOKING).canMoveTo(OrderStatus.READY));
        assertTrue(OrderLifecycle.of(OrderStatus.READY).canMoveTo(OrderStatus.SERVED));
    }

    @Test
    public void canMoveTo_skippingSteps_false() {
        assertFalse(OrderLifecycle.of(OrderStatus.PENDING).canMoveTo(OrderStatus.COOKING));
        assertFalse(OrderLifecycle.of(OrderStatus.PENDING).canMoveTo(OrderStatus.SERVED));
        assertFalse(OrderLifecycle.of(OrderStatus.ACCEPTED).canMoveTo(OrderStatus.READY));
        assertFalse(OrderLifecycle.of(OrderStatus.COOKING).canMoveTo(OrderStatus.CANCELLED));
        assertFalse(OrderLifecycle.of(OrderStatus.READY).canMoveTo(OrderStatus.COOKING));
    }

    @Test
    public void canMoveTo_fromEndStates_alwaysFalse() {
        for (String end : Arrays.asList(OrderStatus.SERVED, OrderStatus.REJECTED, OrderStatus.CANCELLED)) {
            for (String next : ALL) {
                assertFalse(end + " -> " + next, OrderLifecycle.of(end).canMoveTo(next));
            }
        }
    }

    @Test
    public void canMoveTo_sameStatus_false() {
        for (String s : ALL) assertFalse(OrderLifecycle.of(s).canMoveTo(s));
    }

    @Test
    public void requireTransition_illegalMove_throwsWithBothStatuses() {
        try {
            OrderLifecycle.requireTransition(OrderStatus.REJECTED, OrderStatus.COOKING);
            fail("expected IllegalOrderTransitionException");
        } catch (IllegalOrderTransitionException e) {
            assertEquals(OrderStatus.REJECTED, e.getFrom());
            assertEquals(OrderStatus.COOKING, e.getTo());
            assertTrue(e.getMessage().contains("rejected"));
        }
    }

    @Test
    public void requireTransition_legalMove_doesNotThrow() {
        OrderLifecycle.requireTransition(OrderStatus.COOKING, OrderStatus.READY);
        assertTrue(OrderLifecycle.of(OrderStatus.COOKING).canMoveTo(OrderStatus.READY));
    }

    @Test(expected = IllegalOrderTransitionException.class)
    public void requireTransition_nullStatus_throws() {
        OrderLifecycle.requireTransition(null, OrderStatus.ACCEPTED);
    }

    @Test
    public void isActive_onlyMovingStates_true() {
        assertTrue(OrderLifecycle.of(OrderStatus.PENDING).isActive());
        assertTrue(OrderLifecycle.of(OrderStatus.ACCEPTED).isActive());
        assertTrue(OrderLifecycle.of(OrderStatus.COOKING).isActive());
        assertTrue(OrderLifecycle.of(OrderStatus.READY).isActive());
        assertFalse(OrderLifecycle.of(OrderStatus.SERVED).isActive());
        assertFalse(OrderLifecycle.of(OrderStatus.REJECTED).isActive());
        assertFalse(OrderLifecycle.of(OrderStatus.CANCELLED).isActive());
    }

    @Test
    public void isBillable_rejectedAndCancelled_false() {
        assertFalse(OrderLifecycle.of(OrderStatus.REJECTED).isBillable());
        assertFalse(OrderLifecycle.of(OrderStatus.CANCELLED).isBillable());
        assertTrue(OrderLifecycle.of(OrderStatus.SERVED).isBillable());
        assertTrue(OrderLifecycle.of(OrderStatus.PENDING).isBillable());
    }

    @Test
    public void usesKitchenStation_acceptedAndCookingOnly() {
        for (String s : ALL) {
            boolean expected = OrderStatus.ACCEPTED.equals(s) || OrderStatus.COOKING.equals(s);
            assertEquals(s, expected, OrderLifecycle.of(s).usesKitchenStation());
        }
    }

    @Test
    public void of_unknownOrNullStatus_billableButInactiveAndStuck() {
        for (String s : Arrays.asList(null, "", "something-new")) {
            OrderState state = OrderLifecycle.of(s);
            assertTrue(state.isBillable());
            assertFalse(state.isActive());
            assertFalse(state.canMoveTo(OrderStatus.ACCEPTED));
        }
    }

    @Test
    public void of_knownStatus_returnsStateWithSameName() {
        for (String s : ALL) assertEquals(s, OrderLifecycle.of(s).status());
    }
}
