package com.dinelink.core.bill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.dinelink.core.model.SplitMode;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * STRATEGY pattern tests. Partitions for "count": 0 or less (invalid, treated as 1), 1, 2..n.
 * Boundary values for the total: 0, 1, a total that divides evenly, one that leaves a remainder.
 * Every test also checks the shared postcondition: shares add up to the total.
 */
public class SplitStrategyTest {

    private static int sum(List<Integer> shares) {
        return shares.stream().mapToInt(Integer::intValue).sum();
    }

    @Test
    public void forMode_eachMode_returnsMatchingStrategy() {
        assertTrue(SplitStrategies.forMode(SplitMode.WHOLE) instanceof WholeSplit);
        assertTrue(SplitStrategies.forMode(SplitMode.EQUAL) instanceof EqualSplit);
        assertTrue(SplitStrategies.forMode(SplitMode.BY_PERSON) instanceof ByPersonSplit);
    }

    @Test
    public void forMode_nullOrUnknown_fallsBackToWhole() {
        assertTrue(SplitStrategies.forMode(null) instanceof WholeSplit);
        assertTrue(SplitStrategies.forMode("thirds") instanceof WholeSplit);
    }

    @Test
    public void forMode_calledTwice_returnsSharedInstance() {
        assertSame(SplitStrategies.forMode(SplitMode.EQUAL), SplitStrategies.forMode(SplitMode.EQUAL));
    }

    @Test
    public void whole_anyInput_oneShareEqualToTotal() {
        List<Integer> shares = new WholeSplit().split(5309, 4230, 4, null);
        assertEquals(Arrays.asList(5309), shares);
    }

    @Test
    public void equal_evenTotal_sameShareForAll() {
        assertEquals(Arrays.asList(250, 250, 250, 250), new EqualSplit().split(1000, 900, 4, null));
    }

    @Test
    public void equal_remainder_firstPersonPaysLeftover() {
        List<Integer> shares = new EqualSplit().split(1001, 900, 3, null);
        assertEquals(Arrays.asList(335, 333, 333), shares);
        assertEquals(1001, sum(shares));
    }

    @Test
    public void equal_countOne_singleShare() {
        assertEquals(Arrays.asList(777), new EqualSplit().split(777, 700, 1, null));
    }

    @Test
    public void equal_countZeroOrNegative_treatedAsOne() {
        assertEquals(Arrays.asList(500), new EqualSplit().split(500, 400, 0, null));
        assertEquals(Arrays.asList(500), new EqualSplit().split(500, 400, -3, null));
    }

    @Test
    public void equal_totalZero_allZero() {
        assertEquals(Arrays.asList(0, 0), new EqualSplit().split(0, 0, 2, null));
    }

    @Test
    public void equal_totalSmallerThanPeople_firstPaysAll() {
        List<Integer> shares = new EqualSplit().split(1, 1, 3, null);
        assertEquals(Arrays.asList(1, 0, 0), shares);
    }

    @Test
    public void byPerson_proportionalShares_addUpToTotal() {
        Map<String, Integer> own = new LinkedHashMap<>();
        own.put("ali", 1000);
        own.put("sara", 3000);
        List<Integer> shares = new ByPersonSplit().split(5000, 4000, 2, own);
        assertEquals(Arrays.asList(1250, 3750), shares);
        assertEquals(5000, sum(shares));
    }

    @Test
    public void byPerson_roundingRemainder_goesToLastPerson() {
        Map<String, Integer> own = new LinkedHashMap<>();
        own.put("a", 1);
        own.put("b", 1);
        own.put("c", 1);
        List<Integer> shares = new ByPersonSplit().split(100, 3, 3, own);
        assertEquals(Arrays.asList(33, 33, 34), shares);
    }

    @Test
    public void byPerson_singleMember_paysEverything() {
        Map<String, Integer> own = new LinkedHashMap<>();
        own.put("solo", 800);
        assertEquals(Arrays.asList(1000), new ByPersonSplit().split(1000, 800, 1, own));
    }

    @Test
    public void byPerson_nullOrEmptyMembers_fallsBackToWhole() {
        assertEquals(Arrays.asList(900), new ByPersonSplit().split(900, 800, 2, null));
        assertEquals(Arrays.asList(900), new ByPersonSplit().split(900, 800, 2, new LinkedHashMap<>()));
    }

    @Test
    public void byPerson_zeroSubtotal_lastPersonGetsTotal() {
        Map<String, Integer> own = new LinkedHashMap<>();
        own.put("a", 0);
        own.put("b", 0);
        assertEquals(Arrays.asList(0, 50), new ByPersonSplit().split(50, 0, 2, own));
    }
}
