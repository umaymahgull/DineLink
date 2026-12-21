package com.dinelink.core.bill;

import com.dinelink.core.model.SplitMode;

/**
 * FACTORY (simple factory) for {@link SplitStrategy}: turns the split-mode string saved in
 * Firestore ("whole", "equal", "by_person") into the strategy object that does the maths.
 * Strategies hold no state, so one shared instance of each is enough.
 */
public final class SplitStrategies {

    private static final SplitStrategy WHOLE = new WholeSplit();
    private static final SplitStrategy EQUAL = new EqualSplit();
    private static final SplitStrategy BY_PERSON = new ByPersonSplit();

    private SplitStrategies() { }

    /**
     * @param splitMode one of the {@link SplitMode} values; null or unknown means "whole"
     * @return the strategy for that mode, never null
     */
    public static SplitStrategy forMode(String splitMode) {
        if (SplitMode.EQUAL.equals(splitMode)) {
            return EQUAL;
        }
        if (SplitMode.BY_PERSON.equals(splitMode)) {
            return BY_PERSON;
        }
        return WHOLE;
    }
}
