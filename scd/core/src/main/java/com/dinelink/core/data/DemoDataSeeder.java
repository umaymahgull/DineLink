package com.dinelink.core.data;

import com.dinelink.core.model.Allergen;
import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.Station;
import com.dinelink.core.model.TableStatus;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Owner > Settings > "Load demo data": fills an empty Firestore with the restaurant from the
 * mockups (Dera Kitchen): settings, 6 categories, 15 dishes, 12 tables and 3 deals.
 * Safe to run twice - it overwrites the same document ids.
 * Dish photos are bundled drawables (imageUrl "dish_karahi" etc.), so they work offline.
 */
public final class DemoDataSeeder {
    private DemoDataSeeder() { }

    /**
     * Writes the whole demo restaurant in one batch, then fills in any tables that are new.
     *
     * @return a task that finishes when everything is saved
     */
    public static Task<Void> seed() {
        WriteBatch b = FirebaseFirestore.getInstance().batch();
        seedConfig(b);
        seedCategories(b);
        seedMenu(b);
        seedTables(b);
        seedDeals(b);
        return b.commit().continueWithTask(t -> {
            if (!t.isSuccessful()) throw t.getException();
            return createMissingTables();
        });
    }

    /** config/restaurant and config/private. */
    private static void seedConfig(WriteBatch b) {
        Map<String, Object> restaurant = new HashMap<>();
        restaurant.put("name", "Dera Kitchen");
        restaurant.put("address", "F-7 Markaz, Islamabad");
        restaurant.put("currency", "PKR");
        restaurant.put("taxPercent", 5);
        restaurant.put("serviceChargePercent", 10);
        restaurant.put("tipOptions", Arrays.asList(0, 5, 10, 15));
        restaurant.put("bankDetails", "Dera Kitchen, Meezan Bank, Acct 0102 3456 7890 1234");
        b.set(FirebaseFirestore.getInstance().collection("config").document("restaurant"), restaurant, SetOptions.merge());

        Map<String, Object> priv = new HashMap<>();
        priv.put("wifiSsid", "DineLink-Guest");
        priv.put("wifiPassword", "welcome123");
        priv.put("requirePin", true);
        b.set(FirebaseFirestore.getInstance().collection("config").document("private"), priv, SetOptions.merge());
    }

    /** Six menu categories in display order. */
    private static void seedCategories(WriteBatch b) {
        String[][] cats = {
                {"cat_grills", "Grills"}, {"cat_mains", "Mains"}, {"cat_breads", "Breads"},
                {"cat_starters", "Starters"}, {"cat_desserts", "Desserts"}, {"cat_drinks", "Drinks"}};
        for (int i = 0; i < cats.length; i++) {
            Map<String, Object> c = new HashMap<>();
            c.put("name", cats[i][1]);
            c.put("sortOrder", i + 1);
            c.put("isActive", true);
            b.set(FirebaseFirestore.getInstance().collection("categories").document(cats[i][0]), c);
        }
    }

    /** Fifteen dishes with photos, allergens, stations and prep times. */
    private static void seedMenu(WriteBatch b) {
        int sort = 1;
        item(b, "item_seekh", "Seekh Kebab", "Four hand-minced beef skewers charred over coal, with mint chutney, onion rings and lemon.",
                "cat_grills", 780, list(), 2, false, list("halal"), Station.GRILL, 14, true, "dish_seekh", sort++);
        item(b, "item_tikka", "Chicken Tikka", "Leg pieces marinated overnight in yogurt, chilli and ajwain, then grilled until blistered.",
                "cat_grills", 890, list(Allergen.DAIRY), 2, false, list("halal"), Station.GRILL, 18, true, "dish_tikka", sort++);
        item(b, "item_karahi", "Chicken Karahi", "Wok-fired on high heat with tomato, ginger and green chilli. Finished with julienned ginger.",
                "cat_mains", 1450, list(), 3, true, list("halal"), Station.GRILL, 18, true, "dish_karahi", sort++);
        item(b, "item_biryani", "Chicken Biryani", "Layered saffron rice with slow-cooked chicken, fried onion and fresh mint.",
                "cat_mains", 650, list(Allergen.DAIRY), 2, false, list("halal"), Station.OTHER, 15, true, "dish_biryani", sort++);
        item(b, "item_daal", "Daal Makhani", "Black lentils simmered overnight with butter and cream. Served with a swirl of malai.",
                "cat_mains", 720, list(Allergen.DAIRY), 1, false, list("vegetarian"), Station.OTHER, 10, true, "dish_daal", sort++);
        item(b, "item_palak", "Palak Paneer", "Fresh paneer cubes in a stone-ground spinach gravy with garlic and cumin.",
                "cat_mains", 780, list(Allergen.DAIRY), 1, false, list("vegetarian"), Station.OTHER, 12, true, "dish_palak", sort++);
        item(b, "item_naan", "Naan", "Tandoor-baked, brushed with ghee, with a scatter of nigella seeds.",
                "cat_breads", 60, list(Allergen.GLUTEN), 0, false, list("vegetarian"), Station.TANDOOR, 4, true, "dish_naan", sort++);
        item(b, "item_garlicnaan", "Garlic Naan", "Naan topped with crushed garlic, butter and fresh coriander.",
                "cat_breads", 120, list(Allergen.GLUTEN, Allergen.DAIRY), 0, false, list("vegetarian"), Station.TANDOOR, 5, true, "dish_garlicnaan", sort++);
        item(b, "item_samosa", "Samosa Chaat", "Crushed samosa with chickpeas, yogurt, tamarind and mint chutney.",
                "cat_starters", 340, list(Allergen.GLUTEN, Allergen.DAIRY), 2, false, list("vegetarian"), Station.COLD, 6, true, "dish_samosa", sort++);
        item(b, "item_fries", "Masala Fries", "Skin-on fries tossed in chaat masala, with a tangy tomato dip.",
                "cat_starters", 380, list(), 2, false, list("vegan"), Station.FRYER, 8, true, "dish_fries", sort++);
        item(b, "item_kheer", "Kheer", "Slow-set rice pudding with cardamom, pistachio and saffron.",
                "cat_desserts", 320, list(Allergen.DAIRY, Allergen.NUTS), 0, false, list("vegetarian"), Station.COLD, 3, true, "dish_kheer", sort++);
        item(b, "item_jamun", "Gulab Jamun", "Warm milk dumplings in rose syrup, topped with chopped pistachio.",
                "cat_desserts", 290, list(Allergen.DAIRY, Allergen.GLUTEN, Allergen.NUTS), 0, false, list("vegetarian"), Station.COLD, 3, false, "dish_jamun", sort++);
        item(b, "item_lassi", "Mango Lassi", "Chilled yogurt blended with Sindhri mango and a pinch of cardamom.",
                "cat_drinks", 330, list(Allergen.DAIRY), 0, false, list("vegetarian"), Station.COLD, 3, true, "dish_lassi", sort++);
        item(b, "item_margarita", "Mint Margarita", "Crushed mint, lime and soda over ice. No alcohol, salt rim optional.",
                "cat_drinks", 290, list(), 0, false, list("vegan"), Station.COLD, 3, true, "dish_margarita", sort++);
        item(b, "item_chai", "Pink Kashmiri Chai", "Slow-brewed noon chai with baking soda, cardamom and crushed almond.",
                "cat_drinks", 220, list(Allergen.DAIRY, Allergen.NUTS), 0, false, list("vegetarian"), Station.COLD, 5, true, "dish_chai", sort);
    }

    /** Twelve tables; an already open table keeps its session. */
    private static void seedTables(WriteBatch b) {
        int[] seats = {4, 2, 6, 4, 4, 8, 4, 2, 4, 6, 4, 4};
        for (int n = 1; n <= seats.length; n++) {
            Map<String, Object> t = new HashMap<>();
            t.put("number", n);
            t.put("label", "Table " + n);
            t.put("seats", seats[n - 1]);
            t.put("status", TableStatus.CLOSED);
            t.put("sessionId", null);
            t.put("requirePin", true);
            // merge: an already open table keeps its session
            b.set(FirebaseFirestore.getInstance().collection("tables").document(DiningTable.idForNumber(n)), t, SetOptions.mergeFields("number", "label", "seats"));
        }
    }

    /** Three combo deals. */
    private static void seedDeals(WriteBatch b) {
        deal(b, "deal_family", "Family karahi", "Chicken Karahi (Full), 4 Naan, 2 Mango Lassi", 2100,
                new String[]{"item_karahi", "item_naan", "item_lassi"}, new int[]{1, 4, 2});
        deal(b, "deal_kebab", "Kebab platter", "Seekh Kebab, Chicken Tikka, 2 Naan, 2 Mint Margarita", 2050,
                new String[]{"item_seekh", "item_tikka", "item_naan", "item_margarita"}, new int[]{1, 1, 2, 2});
        deal(b, "deal_sweet", "Sweet finish", "2 Kheer, 2 Pink Kashmiri Chai", 950,
                new String[]{"item_kheer", "item_chai"}, new int[]{2, 2});
    }

    /** mergeFields above does not write status for brand-new tables, so fill it in here. */
    private static Task<Void> createMissingTables() {
        return FirebaseFirestore.getInstance().collection("tables").get().continueWithTask(t -> {
            WriteBatch b = FirebaseFirestore.getInstance().batch();
            if (t.isSuccessful() && t.getResult() != null) {
                for (com.google.firebase.firestore.DocumentSnapshot d : t.getResult().getDocuments()) {
                    if (d.getString("status") == null) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("status", TableStatus.CLOSED);
                        m.put("sessionId", null);
                        m.put("requirePin", true);
                        b.set(d.getReference(), m, SetOptions.merge());
                    }
                }
            }
            return b.commit();
        });
    }

    private static List<String> list(String... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    private static void item(WriteBatch b, String id, String name, String desc, String categoryId, int price,
                             List<String> allergens, int spice, boolean halfAndFull, List<String> tags,
                             String station, int prepMinutes, boolean available, String image, int sort) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("description", desc);
        m.put("categoryId", categoryId);
        m.put("price", price);
        m.put("imageUrl", image);
        m.put("allergens", allergens);
        m.put("spiceLevel", spice);
        List<Map<String, Object>> sizes = new ArrayList<>();
        if (halfAndFull) {
            sizes.add(size("Full", 0));
            sizes.add(size("Half", -500));
        }
        m.put("sizes", sizes);
        m.put("tags", tags);
        m.put("station", station);
        m.put("prepMinutes", prepMinutes);
        m.put("isAvailable", available);
        m.put("sortOrder", sort);
        m.put("source", "manual");
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("updatedAt", FieldValue.serverTimestamp());
        b.set(FirebaseFirestore.getInstance().collection("menuItems").document(id), m);
    }

    private static Map<String, Object> size(String name, int delta) {
        Map<String, Object> s = new HashMap<>();
        s.put("name", name);
        s.put("priceDelta", delta);
        return s;
    }

    private static void deal(WriteBatch b, String id, String title, String desc, int price, String[] itemIds, int[] qty) {
        Map<String, Object> m = new HashMap<>();
        m.put("title", title);
        m.put("description", desc);
        m.put("dealPrice", price);
        m.put("isActive", true);
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < itemIds.length; i++) {
            Map<String, Object> it = new HashMap<>();
            it.put("itemId", itemIds[i]);
            it.put("qty", qty[i]);
            items.add(it);
        }
        m.put("items", items);
        b.set(FirebaseFirestore.getInstance().collection("deals").document(id), m);
    }
}
