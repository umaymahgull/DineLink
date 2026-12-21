package com.dinelink.core.data;

import com.dinelink.core.model.Category;
import com.dinelink.core.model.Deal;
import com.dinelink.core.model.MenuItem;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The menu, stored in three Firestore collections:
 *   categories/{id}  -> name, sortOrder, isActive           (e.g. "Grills", "Drinks")
 *   menuItems/{id}   -> name, price, photo, allergens, ...   (one document per dish)
 *   deals/{id}       -> title, dealPrice, list of dishes      (combo offers)
 * Lists are sorted on the phone, so Firestore needs no extra index.
 */
public class MenuRepository {

    /** Listens to all categories, sorted by sortOrder. */
    public static ListenerRegistration observeCategories(DataCallback<List<Category>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("categories")
                .addSnapshotListener(FirestoreListeners.list(Category.class, "categories",
                        Comparator.comparingInt((Category c) -> c.sortOrder), null, callback));
    }

    /** Listens to all dishes, sorted by sortOrder. */
    public static ListenerRegistration observeMenuItems(DataCallback<List<MenuItem>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("menuItems")
                .addSnapshotListener(FirestoreListeners.list(MenuItem.class, "menu items",
                        Comparator.comparingInt((MenuItem m) -> m.sortOrder), null, callback));
    }

    /** Listens to all deals. */
    public static ListenerRegistration observeDeals(DataCallback<List<Deal>> callback) {
        return FirebaseFirestore.getInstance()
                .collection("deals")
                .addSnapshotListener(FirestoreListeners.list(Deal.class, "deals", callback));
    }

    /** Reads one dish once (used by the owner's "Edit dish" screen). */
    public static Task<DocumentSnapshot> getMenuItem(String itemId) {
        return FirebaseFirestore.getInstance().collection("menuItems").document(itemId).get();
    }

    // ---------------- owner edits ----------------

    /** Saves a dish: creates a new one when itemId is null, otherwise updates the existing one. */
    public static Task<Void> saveItem(String itemId, Map<String, Object> fields) {
        fields.put("updatedAt", FieldValue.serverTimestamp());
        if (itemId == null) {
            fields.put("createdAt", FieldValue.serverTimestamp());
            return FirebaseFirestore.getInstance().collection("menuItems").document().set(fields);
        }
        return FirebaseFirestore.getInstance().collection("menuItems").document(itemId)
                .set(fields, SetOptions.merge());
    }

    /** Any staff member may switch a dish on or off ("sold out"). */
    public static Task<Void> setAvailable(String itemId, boolean available) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("isAvailable", available);
        changes.put("updatedAt", FieldValue.serverTimestamp());
        return FirebaseFirestore.getInstance().collection("menuItems").document(itemId).update(changes);
    }

    /** Owner deletes a dish. */
    public static Task<Void> deleteItem(String itemId) {
        return FirebaseFirestore.getInstance().collection("menuItems").document(itemId).delete();
    }

    /** Saves a category: creates a new one when categoryId is null, otherwise updates it. */
    public static Task<Void> saveCategory(String categoryId, String name, int sortOrder, boolean isActive) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("name", name);
        fields.put("sortOrder", sortOrder);
        fields.put("isActive", isActive);

        DocumentReference categoryDoc;
        if (categoryId == null) {
            categoryDoc = FirebaseFirestore.getInstance().collection("categories").document(); // new id
        } else {
            categoryDoc = FirebaseFirestore.getInstance().collection("categories").document(categoryId);
        }
        return categoryDoc.set(fields, SetOptions.merge());
    }

    /** Saves the new category order after drag and drop: sortOrder = position + 1. */
    public static Task<Void> saveCategoryOrder(List<Category> ordered) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch(); // all updates are saved together
        for (int i = 0; i < ordered.size(); i++) {
            batch.update(db.collection("categories").document(ordered.get(i).id), "sortOrder", i + 1);
        }
        return batch.commit();
    }

    /** Owner deletes a category. */
    public static Task<Void> deleteCategory(String categoryId) {
        return FirebaseFirestore.getInstance().collection("categories").document(categoryId).delete();
    }

    /** Saves a deal: creates a new one when dealId is null, otherwise updates it. */
    public static Task<Void> saveDeal(String dealId, Map<String, Object> fields) {
        DocumentReference dealDoc;
        if (dealId == null) {
            dealDoc = FirebaseFirestore.getInstance().collection("deals").document(); // new id
        } else {
            dealDoc = FirebaseFirestore.getInstance().collection("deals").document(dealId);
        }
        return dealDoc.set(fields, SetOptions.merge());
    }

    /** Owner deletes a deal. */
    public static Task<Void> deleteDeal(String dealId) {
        return FirebaseFirestore.getInstance().collection("deals").document(dealId).delete();
    }

    /** The dishes guests can see: those in an active category (sold-out dishes are still shown, greyed). */
    public static List<MenuItem> visibleItems(List<MenuItem> items, List<Category> categories) {
        Set<String> activeCategoryIds = categories.stream()
                .filter(c -> c.isActive)
                .map(c -> c.id)
                .collect(Collectors.toSet());
        return items.stream()
                .filter(item -> activeCategoryIds.contains(item.categoryId))
                .collect(Collectors.toList());
    }
}
