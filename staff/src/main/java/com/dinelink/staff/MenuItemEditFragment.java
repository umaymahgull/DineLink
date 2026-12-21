package com.dinelink.staff;

import com.dinelink.core.data.MenuRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dinelink.core.model.Allergen;
import com.dinelink.core.model.Category;
import com.dinelink.core.model.ItemSize;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.model.Station;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.SpiceView;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.FragmentMenuEditBinding;
import com.dinelink.staff.databinding.ItemSizeRowBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Owner: add a new dish (itemId == null) or edit an existing one. */
public class MenuItemEditFragment extends BaseFragment {

    private static final String ARG_ID = "itemId";
    private static final List<String> TAGS = Arrays.asList("vegetarian", "vegan", "halal");

    private FragmentMenuEditBinding b;
    private String itemId;
    private MenuItem item = new MenuItem();
    private List<Category> categories = new ArrayList<>();
    private String categoryId;
    private final List<ItemSizeRowBinding> sizeRows = new ArrayList<>();

    public static MenuItemEditFragment newInstance(@Nullable String itemId) {
        MenuItemEditFragment f = new MenuItemEditFragment();
        Bundle args = new Bundle();
        args.putString(ARG_ID, itemId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentMenuEditBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        itemId = getArguments() == null ? null : getArguments().getString(ARG_ID);
        b.title.setText(itemId == null ? "Add item" : "Edit item");
        Ui.show(b.deleteButton, itemId != null);

        b.cancelButton.setOnClickListener(v -> ((OwnerActivity) requireActivity()).back());
        b.saveButton.setOnClickListener(v -> save());
        b.deleteButton.setOnClickListener(v -> confirmDelete());
        b.addSizeButton.setOnClickListener(v -> addSizeRow(null));
        b.availableSwitch.setOnCheckedChangeListener((sw, on) ->
                b.availableText.setText(on ? "On the menu now" : "Shown as sold out"));
        b.imageInput.setOnFocusChangeListener((v, focus) -> {
            if (!focus) ImageLoader.load(b.imagePreview, Ui.text(b.imageInput));
        });

        listen(MenuRepository.observeCategories(list -> {
            categories = list;
            List<String> names = new ArrayList<>();
            for (Category c : list) names.add(c.name);
            b.categoryInput.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, names));
            b.categoryInput.setOnItemClickListener((parent, v, pos, id) -> categoryId = categories.get(pos).id);
            showCategoryName();
        }));

        if (itemId == null) {
            item.isAvailable = false; // new dishes start hidden until the owner switches them on
            fill();
        } else {
            MenuRepository.getMenuItem(itemId).addOnSuccessListener(doc -> {
                MenuItem m = doc.toObject(MenuItem.class);
                if (m != null && b != null) {
                    item = m;
                    fill();
                }
            });
        }
    }

    // ------------------------------------------------------------------ fill the form

    private void fill() {
        b.nameInput.setText(item.name);
        b.descriptionInput.setText(item.description);
        b.priceInput.setText(item.price > 0 ? String.valueOf(item.price) : "");
        b.prepInput.setText(String.valueOf(item.prepMinutes));
        b.imageInput.setText(item.imageUrl);
        ImageLoader.load(b.imagePreview, item.imageUrl);
        categoryId = item.categoryId;
        showCategoryName();

        b.sizesContainer.removeAllViews();
        sizeRows.clear();
        if (item.sizes != null) for (ItemSize s : item.sizes) addSizeRow(s);

        // Multi-choice chips
        buildChips(b.allergenChips, Allergen.ALL, item.allergens, false);
        buildChips(b.tagChips, TAGS, item.tags, false);

        // Single-choice chips
        List<String> spice = Arrays.asList("0", "1", "2", "3", "4");
        buildChips(b.spiceChips, spice, Arrays.asList(String.valueOf(item.spiceLevel)), true);
        for (int i = 0; i < b.spiceChips.getChildCount(); i++) {
            Chip c = (Chip) b.spiceChips.getChildAt(i);
            c.setText(i + ", " + SpiceView.label(i));
        }
        buildChips(b.stationChips, Station.ALL, Arrays.asList(item.station), true);

        b.availableSwitch.setChecked(item.isAvailable);
        b.availableText.setText(item.isAvailable ? "On the menu now" : "Shown as sold out");
    }

    private void showCategoryName() {
        if (b == null || categoryId == null) return;
        for (Category c : categories) {
            if (c.id.equals(categoryId)) b.categoryInput.setText(c.name, false);
        }
    }

    /** One chip per option; the chip's tag keeps the value we save. */
    private void buildChips(ChipGroup group, List<String> options, List<String> selected, boolean single) {
        group.removeAllViews();
        group.setSingleSelection(single);
        group.setSelectionRequired(single);
        for (String o : options) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.view_filter_chip, group, false);
            chip.setText(Ui.capitalize(o));
            chip.setTag(o);
            chip.setChecked(selected != null && selected.contains(o));
            group.addView(chip);
        }
    }

    private List<String> checkedValues(ChipGroup group) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < group.getChildCount(); i++) {
            Chip c = (Chip) group.getChildAt(i);
            if (c.isChecked()) out.add((String) c.getTag());
        }
        return out;
    }

    private void addSizeRow(@Nullable ItemSize size) {
        ItemSizeRowBinding row = ItemSizeRowBinding.inflate(getLayoutInflater(), b.sizesContainer, false);
        if (size != null) {
            row.sizeName.setText(size.name);
            row.sizeDelta.setText(String.valueOf(size.priceDelta));
        } else {
            row.sizeDelta.setText("0");
        }
        row.removeButton.setOnClickListener(v -> {
            b.sizesContainer.removeView(row.getRoot());
            sizeRows.remove(row);
        });
        sizeRows.add(row);
        b.sizesContainer.addView(row.getRoot());
    }

    // ------------------------------------------------------------------ save / delete

    /** Shortest and longest prep time the owner may enter, in minutes. */
    private static final int MIN_PREP = 1;
    private static final int MAX_PREP = 180;
    private static final int DEFAULT_PREP = 10;
    /** New dishes go to the end of their category. */
    private static final int NEW_ITEM_SORT_ORDER = 999;

    private void save() {
        String name = Ui.text(b.nameInput);
        int price = Ui.parseInt(Ui.text(b.priceInput), 0);
        int prep = Ui.parseInt(Ui.text(b.prepInput), DEFAULT_PREP);
        boolean available = b.availableSwitch.isChecked();

        String problem = validationError(name, price, prep, available);
        if (problem == null) problem = negativeSizeError(price);
        if (problem != null) {
            Ui.toast(getContext(), problem);
            return;
        }
        Map<String, Object> m = dishFields(name, price, prep, available, sizeFields());
        b.saveButton.setEnabled(false);
        MenuRepository.saveItem(itemId, m)
                .addOnSuccessListener(v -> {
                    Ui.toast(getContext(), "Saved.");
                    if (b != null) ((OwnerActivity) requireActivity()).back();
                })
                .addOnFailureListener(e -> {
                    if (b != null) b.saveButton.setEnabled(true);
                    Ui.toast(getContext(), "Could not save. Check the internet.");
                });
    }

    /** @return a message for the owner if the form cannot be saved, or null if it is fine */
    private String validationError(String name, int price, int prep, boolean available) {
        if (name.isEmpty()) return "Enter a name.";
        if (categoryId == null) return "Choose a category.";
        if (available && price <= 0) return "Set a price before making the dish available.";
        if (prep < MIN_PREP || prep > MAX_PREP) return "Prep time must be 1 to 180 minutes.";
        return null;
    }

    /** @return the filled-in size rows (checked by negativeSizeError first) */
    private List<Map<String, Object>> sizeFields() {
        List<Map<String, Object>> sizes = new ArrayList<>();
        for (ItemSizeRowBinding row : sizeRows) {
            String sName = Ui.text(row.sizeName);
            if (sName.isEmpty()) continue;
            int delta = Ui.parseInt(Ui.text(row.sizeDelta), 0);
            Map<String, Object> s = new HashMap<>();
            s.put("name", sName);
            s.put("priceDelta", delta);
            sizes.add(s);
        }
        return sizes;
    }

    /** @return the message for the first size that would cost less than Rs 0 */
    private String negativeSizeError(int price) {
        for (ItemSizeRowBinding row : sizeRows) {
            String sName = Ui.text(row.sizeName);
            if (!sName.isEmpty() && price + Ui.parseInt(Ui.text(row.sizeDelta), 0) < 0) {
                return "Size \"" + sName + "\" would cost less than Rs 0.";
            }
        }
        return null;
    }

    /** All the Firestore fields of the dish, read from the form. */
    private Map<String, Object> dishFields(String name, int price, int prep, boolean available,
                                           List<Map<String, Object>> sizes) {
        List<String> spice = checkedValues(b.spiceChips);
        List<String> station = checkedValues(b.stationChips);
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("description", Ui.text(b.descriptionInput));
        m.put("categoryId", categoryId);
        m.put("price", price);
        m.put("prepMinutes", prep);
        m.put("sizes", sizes);
        m.put("allergens", checkedValues(b.allergenChips));
        m.put("tags", checkedValues(b.tagChips));
        m.put("spiceLevel", spice.isEmpty() ? 0 : Integer.parseInt(spice.get(0)));
        m.put("station", station.isEmpty() ? Station.OTHER : station.get(0));
        m.put("isAvailable", available);
        m.put("imageUrl", Ui.text(b.imageInput));
        if (itemId == null) {
            m.put("source", "manual");
            m.put("sortOrder", NEW_ITEM_SORT_ORDER);
        }
        return m;
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete " + item.name + "?")
                .setMessage("Guests will no longer see it. Past orders keep their copy of the name and price.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> MenuRepository.deleteItem(itemId)
                        .addOnSuccessListener(v -> {
                            if (b != null) ((OwnerActivity) requireActivity()).back();
                        }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
