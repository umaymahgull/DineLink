package com.dinelink.core.util;

import com.dinelink.core.model.Allergen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A starting GUESS at allergens from ingredient names, used only when importing
 * from TheMealDB (Section 12). The owner must review it. Never authoritative.
 */
public final class AllergenMapper {
    private AllergenMapper() { }

    private static final Map<String, String> KEYWORDS = new LinkedHashMap<>();

    static {
        String[][] table = {
                {"milk", Allergen.DAIRY}, {"butter", Allergen.DAIRY}, {"cream", Allergen.DAIRY},
                {"cheese", Allergen.DAIRY}, {"yogurt", Allergen.DAIRY}, {"yoghurt", Allergen.DAIRY},
                {"ghee", Allergen.DAIRY}, {"parmesan", Allergen.DAIRY}, {"mozzarella", Allergen.DAIRY},
                {"paneer", Allergen.DAIRY},
                {"peanut", Allergen.NUTS}, {"almond", Allergen.NUTS}, {"cashew", Allergen.NUTS},
                {"walnut", Allergen.NUTS}, {"pistachio", Allergen.NUTS}, {"hazelnut", Allergen.NUTS},
                {"pecan", Allergen.NUTS}, {"nut", Allergen.NUTS},
                {"flour", Allergen.GLUTEN}, {"bread", Allergen.GLUTEN}, {"pasta", Allergen.GLUTEN},
                {"spaghetti", Allergen.GLUTEN}, {"noodle", Allergen.GLUTEN}, {"wheat", Allergen.GLUTEN},
                {"breadcrumbs", Allergen.GLUTEN}, {"barley", Allergen.GLUTEN}, {"couscous", Allergen.GLUTEN},
                {"egg", Allergen.EGG}, {"mayonnaise", Allergen.EGG},
                {"soy", Allergen.SOY}, {"tofu", Allergen.SOY}, {"miso", Allergen.SOY}, {"edamame", Allergen.SOY},
                {"shrimp", Allergen.SEAFOOD}, {"prawn", Allergen.SEAFOOD}, {"fish", Allergen.SEAFOOD},
                {"salmon", Allergen.SEAFOOD}, {"tuna", Allergen.SEAFOOD}, {"crab", Allergen.SEAFOOD},
                {"lobster", Allergen.SEAFOOD}, {"mussel", Allergen.SEAFOOD}, {"clam", Allergen.SEAFOOD},
                {"anchov", Allergen.SEAFOOD}, {"squid", Allergen.SEAFOOD}, {"oyster", Allergen.SEAFOOD},
                {"sesame", Allergen.SESAME}, {"tahini", Allergen.SESAME},
        };
        for (String[] row : table) KEYWORDS.put(row[0], row[1]);
    }

    /** Returns allergens (no duplicates, in the standard order) found in the ingredient names. */
    public static List<String> guess(List<String> ingredients) {
        List<String> found = new ArrayList<>();
        if (ingredients == null) return found;
        for (String ing : ingredients) {
            if (ing == null) continue;
            String lower = ing.toLowerCase(Locale.US);
            // Remove "false friends" first: eggplant has no egg, nutmeg and coconut are not nuts,
            // and coconut milk is not dairy.
            lower = lower.replace("eggplant", "").replace("nutmeg", "")
                    .replace("coconut milk", "").replace("coconut cream", "")
                    .replace("coconut", "").replace("butternut", "");
            for (Map.Entry<String, String> e : KEYWORDS.entrySet()) {
                if (lower.contains(e.getKey()) && !found.contains(e.getValue())) found.add(e.getValue());
            }
        }
        List<String> ordered = new ArrayList<>();
        for (String a : Allergen.ALL) if (found.contains(a)) ordered.add(a);
        return ordered;
    }
}
