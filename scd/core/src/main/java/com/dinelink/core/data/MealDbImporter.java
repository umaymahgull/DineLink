package com.dinelink.core.data;

import android.os.Handler;
import android.os.Looper;

import com.dinelink.core.model.Category;
import com.dinelink.core.model.Station;
import com.dinelink.core.util.AllergenMapper;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Imports sample dishes from TheMealDB (free test key "1", Section 12).
 * Imported dishes start at Rs 0 and unavailable until the owner reviews them.
 */
public class MealDbImporter {

    /** One search result. */
    public static class Meal {
        public String mealDbId;
        public String name;
        public String category;
        public String thumbUrl;
        public String instructions;
        public List<String> ingredients = new ArrayList<>();
        public List<String> guessedAllergens = new ArrayList<>();
        public boolean selected;
    }

    public interface SearchCallback {
        void onResult(List<Meal> meals, String error);
    }

    private static final Logger LOG = Logger.getLogger(MealDbImporter.class.getName());

    private final OkHttpClient http = new OkHttpClient();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void search(String query, SearchCallback cb) {
        HttpUrl url = HttpUrl.parse("https://www.themealdb.com/api/json/v1/1/search.php").newBuilder()
                .addQueryParameter("s", query).build();
        http.newCall(new Request.Builder().url(url).build()).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                LOG.log(Level.WARNING, "TheMealDB search failed", e);
                main.post(() -> cb.onResult(new ArrayList<>(), "Could not reach TheMealDB. Check the internet."));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String body = response.body() != null ? response.body().string() : "";
                List<Meal> meals = parse(body);
                main.post(() -> cb.onResult(meals, null));
            }
        });
    }

    static List<Meal> parse(String body) {
        List<Meal> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONObject(body).optJSONArray("meals");
            if (arr == null) return list; // no results
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Meal m = new Meal();
                m.mealDbId = o.optString("idMeal");
                m.name = o.optString("strMeal");
                m.category = o.isNull("strCategory") ? "Imported" : o.optString("strCategory", "Imported");
                m.thumbUrl = o.optString("strMealThumb");
                m.instructions = o.isNull("strInstructions") ? "" : o.optString("strInstructions", "");
                for (int k = 1; k <= 20; k++) {
                    String ing = o.isNull("strIngredient" + k) ? "" : o.optString("strIngredient" + k, "");
                    if (ing != null && !ing.trim().isEmpty() && !"null".equals(ing)) m.ingredients.add(ing.trim());
                }
                m.guessedAllergens = AllergenMapper.guess(m.ingredients);
                list.add(m);
            }
        } catch (JSONException e) {
            // malformed answer -> empty list (the owner sees "no results")
            LOG.log(Level.WARNING, "TheMealDB sent an answer that is not valid JSON", e);
        }
        return list;
    }

    /**
     * Saves the selected meals. Categories are created when missing; a meal imported before
     * (same mealDbId) is updated instead of duplicated.
     */
    public Task<Void> importMeals(List<Meal> meals, List<Category> existingCategories) {
        Map<String, String> categoryIds = new HashMap<>();
        int nextSort = 1;
        for (Category c : existingCategories) {
            if (c.name != null) categoryIds.put(c.name.toLowerCase(java.util.Locale.US), c.id);
            nextSort = Math.max(nextSort, c.sortOrder + 1);
        }
        List<Task<Void>> tasks = new ArrayList<>();
        for (Meal meal : meals) {
            String key = meal.category.toLowerCase(java.util.Locale.US);
            String catId = categoryIds.get(key);
            if (catId == null) {
                DocumentReference catRef = FirebaseFirestore.getInstance().collection("categories").document();
                Map<String, Object> cat = new HashMap<>();
                cat.put("name", meal.category);
                cat.put("sortOrder", nextSort++);
                cat.put("isActive", true);
                tasks.add(catRef.set(cat));
                catId = catRef.getId();
                categoryIds.put(key, catId);
            }
            tasks.add(saveMeal(meal, catId));
        }
        return Tasks.whenAll(tasks);
    }

    private Task<Void> saveMeal(Meal meal, String categoryId) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", meal.name);
        String desc = meal.instructions == null ? "" : meal.instructions.replace("\r", " ").replace("\n", " ");
        m.put("description", desc.length() > 140 ? desc.substring(0, 137) + "..." : desc);
        m.put("categoryId", categoryId);
        m.put("imageUrl", meal.thumbUrl);
        m.put("allergens", meal.guessedAllergens);
        m.put("source", "mealdb");
        m.put("mealDbId", meal.mealDbId);
        m.put("updatedAt", FieldValue.serverTimestamp());

        return FirebaseFirestore.getInstance().collection("menuItems").whereEqualTo("mealDbId", meal.mealDbId).get()
                .continueWithTask(t -> {
                    QuerySnapshot existing = t.isSuccessful() ? t.getResult() : null;
                    if (existing != null && !existing.isEmpty()) {
                        // re-import: update the same document, keep the owner's price and availability
                        return existing.getDocuments().get(0).getReference().set(m, SetOptions.merge());
                    }
                    m.put("price", 0);
                    m.put("isAvailable", false);
                    m.put("spiceLevel", 0);
                    m.put("sizes", new ArrayList<>());
                    m.put("tags", new ArrayList<>());
                    m.put("station", Station.OTHER);
                    m.put("prepMinutes", 15);
                    m.put("sortOrder", 100);
                    m.put("createdAt", FieldValue.serverTimestamp());
                    return FirebaseFirestore.getInstance().collection("menuItems").document().set(m);
                });
    }
}
