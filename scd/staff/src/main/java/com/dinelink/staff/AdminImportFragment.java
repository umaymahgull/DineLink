package com.dinelink.staff;

import com.dinelink.core.data.MenuRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.data.MealDbImporter;
import com.dinelink.core.model.Category;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.FragmentImportBinding;
import com.dinelink.staff.databinding.ItemImportMealBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Owner: search TheMealDB (free, no key) and import meals as DRAFTS:
 * price Rs 0 and unavailable, so nothing appears to guests until the owner reviews it.
 */
public class AdminImportFragment extends BaseFragment {

    private FragmentImportBinding b;
    private final MealDbImporter importer = new MealDbImporter();
    private List<MealDbImporter.Meal> meals = new ArrayList<>();
    private List<Category> categories = new ArrayList<>();
    private final MealAdapter adapter = new MealAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentImportBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.backButton.setOnClickListener(v -> ((OwnerActivity) requireActivity()).back());
        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);
        b.searchButton.setOnClickListener(v -> search());
        b.searchInput.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_SEARCH) { search(); return true; }
            return false;
        });
        b.importButton.setOnClickListener(v -> importSelected());
        b.emptyView.set("Search for a dish", "Try chicken, lamb or rice. Results come from TheMealDB.");
        updateFooter();

        listen(MenuRepository.observeCategories(list -> categories = list));
    }

    private void search() {
        String q = b.searchInput.getText().toString().trim();
        if (q.isEmpty()) return;
        Ui.hideKeyboard(b.searchInput);
        Ui.show(b.progress, true);
        importer.search(q, (result, error) -> {
            if (b == null) return;
            Ui.show(b.progress, false);
            if (error != null) {
                Ui.toast(getContext(), error);
                return;
            }
            meals = result;
            adapter.notifyDataSetChanged();
            Ui.show(b.emptyView, meals.isEmpty());
            if (meals.isEmpty()) b.emptyView.set("Nothing found", "TheMealDB has no meals for \"" + q + "\".");
            updateFooter();
        });
    }

    private List<MealDbImporter.Meal> selected() {
        List<MealDbImporter.Meal> out = new ArrayList<>();
        for (MealDbImporter.Meal m : meals) if (m.selected) out.add(m);
        return out;
    }

    private void updateFooter() {
        int n = selected().size();
        b.selectedText.setText(n == 0 ? "Tick the meals you want" : n + (n == 1 ? " meal selected" : " meals selected"));
        b.importButton.setText(n == 0 ? "Import" : "Import " + n + (n == 1 ? " meal" : " meals"));
        b.importButton.setEnabled(n > 0);
    }

    private void importSelected() {
        List<MealDbImporter.Meal> list = selected();
        if (list.isEmpty()) return;
        b.importButton.setEnabled(false);
        Ui.show(b.progress, true);
        importer.importMeals(list, categories)
                .addOnSuccessListener(v -> {
                    Ui.toast(getContext(), list.size() + " imported. Set a price, check allergens, then switch them on.");
                    if (b != null) ((OwnerActivity) requireActivity()).back();
                })
                .addOnFailureListener(e -> {
                    if (b == null) return;
                    Ui.show(b.progress, false);
                    b.importButton.setEnabled(true);
                    Ui.toast(getContext(), "Import failed. Check the internet.");
                });
    }

    private class MealAdapter extends RecyclerView.Adapter<MealAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final ItemImportMealBinding b;
            Holder(ItemImportMealBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemImportMealBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            MealDbImporter.Meal m = meals.get(position);
            ImageLoader.load(h.b.image, m.thumbUrl);
            h.b.name.setText(m.name);
            h.b.category.setText(m.category + ", guessed allergens:");
            h.b.allergenTags.removeAllViews();
            if (m.guessedAllergens.isEmpty()) {
                h.b.allergenTags.addView(LineViews.tag(requireContext(), "none found"));
            } else {
                for (String a : m.guessedAllergens) h.b.allergenTags.addView(LineViews.tag(requireContext(), a));
            }
            h.b.check.setOnCheckedChangeListener(null);
            h.b.check.setChecked(m.selected);
            h.b.check.setOnCheckedChangeListener((c, on) -> {
                m.selected = on;
                updateFooter();
            });
            h.itemView.setOnClickListener(v -> h.b.check.toggle());
        }

        @Override
        public int getItemCount() { return meals.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
