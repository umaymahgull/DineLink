package com.dinelink.core.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** The TheMealDB allergen guess (Section 12). */
public class AllergenMapperTest {

    @Test
    public void findsCommonAllergensInStandardOrder() {
        assertEquals(Arrays.asList("dairy", "gluten", "egg"),
                AllergenMapper.guess(Arrays.asList("Eggs", "Plain Flour", "Butter", "Chicken")));
    }

    @Test
    public void ignoresFalseFriends() {
        assertTrue(AllergenMapper.guess(Arrays.asList("Eggplant", "Nutmeg", "Coconut Milk", "Butternut Squash")).isEmpty());
    }

    @Test
    public void noDuplicates() {
        assertEquals(Collections.singletonList("dairy"),
                AllergenMapper.guess(Arrays.asList("Milk", "Cream", "Cheddar Cheese")));
    }

    @Test
    public void handlesNullAndEmpty() {
        assertTrue(AllergenMapper.guess(null).isEmpty());
        assertTrue(AllergenMapper.guess(Arrays.asList((String) null, "")).isEmpty());
    }

    @Test
    public void seafoodAndSesame() {
        assertEquals(Arrays.asList("seafood", "sesame"),
                AllergenMapper.guess(Arrays.asList("King Prawns", "Sesame Seed Oil")));
    }
}
