package com.dinelink.staff;

import com.dinelink.core.data.MenuRepository;
import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.Category;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.core.ui.Ui;
import com.dinelink.staff.databinding.DialogTextInputBinding;
import com.dinelink.staff.databinding.FragmentOwnerListBinding;
import com.dinelink.staff.databinding.ItemCategoryBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Owner: add, rename, hide, delete and reorder categories (drag the handle). */
public class CategoryManagementFragment extends BaseFragment {

    private FragmentOwnerListBinding b;
    private List<Category> categories = new ArrayList<>();
    private List<MenuItem> items = new ArrayList<>();
    private final CategoryAdapter adapter = new CategoryAdapter();
    private ItemTouchHelper touchHelper;
    private boolean dragging = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOwnerListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.title.setText("Categories");
        OwnerListHeader.back(b, (OwnerActivity) requireActivity());
        OwnerListHeader.primary(b, "Add category", v -> editName(null));
        OwnerListHeader.hint(b, "Drag the handle to change the order guests see. Hidden categories stay saved.");

        b.list.setLayoutManager(new LinearLayoutManager(getContext()));
        b.list.setAdapter(adapter);

        // Drag and drop to reorder. The new order is saved when the finger is lifted.
        touchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                dragging = true;
                int a = from.getBindingAdapterPosition();
                int z = to.getBindingAdapterPosition();
                Collections.swap(categories, a, z);
                adapter.notifyItemMoved(a, z);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) { }

            @Override
            public boolean isLongPressDragEnabled() { return false; } // only by the handle

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                if (dragging) {
                    dragging = false;
                    adapter.notifyDataSetChanged(); // refresh the 1, 2, 3 numbers
                    MenuRepository.saveCategoryOrder(new ArrayList<>(categories))
                            .addOnFailureListener(e -> Ui.toast(getContext(), "Could not save the order."));
                }
            }
        });
        touchHelper.attachToRecyclerView(b.list);

        listen(MenuRepository.observeCategories(list -> {
            if (dragging) return; // don't jump while the owner is dragging
            categories = list;
            adapter.notifyDataSetChanged();
            Ui.show(b.emptyView, list.isEmpty());
            if (list.isEmpty()) b.emptyView.set("No categories", "Add one, for example Grills or Drinks.");
        }));
        listen(MenuRepository.observeMenuItems(list -> {
            items = list;
            adapter.notifyDataSetChanged();
        }));
    }

    private int countItems(String categoryId) {
        int n = 0;
        for (MenuItem m : items) if (categoryId.equals(m.categoryId)) n++;
        return n;
    }

    /** Add (c == null) or rename a category. */
    private void editName(@Nullable Category c) {
        DialogTextInputBinding d = DialogTextInputBinding.inflate(getLayoutInflater());
        d.inputLayout.setHint("Category name");
        if (c != null) d.input.setText(c.name);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(c == null ? "Add category" : "Rename category")
                .setView(d.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, w) -> {
                    String name = Ui.text(d.input);
                    if (name.isEmpty()) return;
                    if (c == null) {
                        MenuRepository.saveCategory(null, name, categories.size() + 1, true);
                    } else {
                        MenuRepository.saveCategory(c.id, name, c.sortOrder, c.isActive);
                    }
                })
                .show();
    }

    private void confirmDelete(Category c) {
        int n = countItems(c.id);
        if (n > 0) {
            Ui.toast(getContext(), "Move or delete its " + n + " dishes first, or hide the category instead.");
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete " + c.name + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> MenuRepository.deleteCategory(c.id))
                .show();
    }

    private class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final ItemCategoryBinding b;
            Holder(ItemCategoryBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemCategoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Category c = categories.get(position);
            h.b.position.setText(String.valueOf(position + 1));
            h.b.name.setText(c.name);
            int n = countItems(c.id);
            h.b.count.setText(n + (n == 1 ? " item" : " items") + (c.isActive ? "" : ", hidden from guests"));

            h.b.activeSwitch.setOnCheckedChangeListener(null);
            h.b.activeSwitch.setChecked(c.isActive);
            h.b.activeSwitch.setOnCheckedChangeListener((sw, on) ->
                    MenuRepository.saveCategory(c.id, c.name, c.sortOrder, on));

            h.b.editButton.setOnClickListener(v -> editName(c));
            h.b.deleteButton.setOnClickListener(v -> confirmDelete(c));
            h.b.dragHandle.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) touchHelper.startDrag(h);
                return false;
            });
        }

        @Override
        public int getItemCount() { return categories.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
