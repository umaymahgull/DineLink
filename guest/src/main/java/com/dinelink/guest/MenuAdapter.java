package com.dinelink.guest;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.Deal;
import com.dinelink.core.model.MenuItem;
import com.dinelink.core.ui.ImageLoader;
import com.dinelink.core.ui.LineViews;
import com.dinelink.core.ui.Ui;
import com.dinelink.core.util.Money;
import com.dinelink.guest.databinding.ItemDealCardBinding;
import com.dinelink.guest.databinding.ItemMenuCardBinding;
import com.dinelink.guest.databinding.ItemSectionHeaderBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The guest menu list: section headers, deal cards and dish cards.
 * Each row is a {@link Row}; call setRows(...) to refresh.
 */
public class MenuAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static final int TYPE_HEADER = 0;
    public static final int TYPE_ITEM = 1;
    public static final int TYPE_DEAL = 2;

    /** One row in the list. Only the field for its type is set. */
    public static class Row {
        final int type;
        String header;
        MenuItem item;
        Deal deal;

        Row(int type) { this.type = type; }

        public static Row header(String text) { Row r = new Row(TYPE_HEADER); r.header = text; return r; }
        public static Row item(MenuItem m) { Row r = new Row(TYPE_ITEM); r.item = m; return r; }
        public static Row deal(Deal d) { Row r = new Row(TYPE_DEAL); r.deal = d; return r; }
    }

    public interface Listener {
        void onItemClick(MenuItem item);
        void onFavouriteClick(MenuItem item, boolean nowFavourite);
        void onDealAdd(Deal deal);
        void onDealClick(Deal deal);   // tap anywhere on the deal card -> details
    }

    private final Listener listener;
    private List<Row> rows = new ArrayList<>();
    private Set<String> favourites = new HashSet<>();
    private List<String> avoid = new ArrayList<>();
    private boolean canOrder = false;

    public MenuAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setRows(List<Row> rows, Set<String> favourites, List<String> avoid, boolean canOrder) {
        this.rows = rows;
        this.favourites = favourites == null ? new HashSet<>() : favourites;
        this.avoid = avoid == null ? new ArrayList<>() : avoid;
        this.canOrder = canOrder;
        notifyDataSetChanged();
    }

    /** Headers and deal cards span every column of the grid. */
    public boolean isFullWidth(int position) {
        return position < rows.size() && rows.get(position).type != TYPE_ITEM;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) return new HeaderVH(ItemSectionHeaderBinding.inflate(inf, parent, false));
        if (viewType == TYPE_DEAL) return new DealVH(ItemDealCardBinding.inflate(inf, parent, false));
        return new ItemVH(ItemMenuCardBinding.inflate(inf, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof HeaderVH) {
            ((HeaderVH) holder).b.headerText.setText(row.header);
        } else if (holder instanceof DealVH) {
            bindDeal(((DealVH) holder).b, row.deal);
        } else if (holder instanceof ItemVH) {
            bindItem(((ItemVH) holder).b, row.item);
        }
    }

    private void bindDeal(ItemDealCardBinding b, Deal d) {
        b.dealTitle.setText(d.title);
        b.dealDescription.setText(d.description);
        b.dealPrice.setText(Money.format(d.dealPrice));
        ImageLoader.load(b.dealImage, DealDetailBottomSheet.dealImageName(b.getRoot().getContext(), d));
        b.dealAddButton.setEnabled(canOrder);
        b.dealAddButton.setAlpha(canOrder ? 1f : 0.45f);
        b.dealAddButton.setOnClickListener(v -> listener.onDealAdd(d));
        b.getRoot().setOnClickListener(v -> listener.onDealClick(d));
    }

    private void bindItem(ItemMenuCardBinding b, MenuItem m) {
        android.content.Context c = b.getRoot().getContext();
        b.name.setText(m.name);
        b.description.setText(m.description);
        b.price.setText(Money.format(m.price));
        boolean hasSizes = m.sizes != null && !m.sizes.isEmpty() && m.minPrice() < m.price;
        b.fromPrice.setText(hasSizes ? "from " + Money.format(m.minPrice()) : (m.spiceLevel == 0 ? "Not spicy" : ""));
        b.spice.setLevel(m.spiceLevel);
        b.spice.setVisibility(m.spiceLevel > 0 ? View.VISIBLE : View.GONE);
        // Card background: the portrait dark-stone version of a bundled dish photo (card_xxx), else the photo itself
        String cardImg = m.imageUrl;
        boolean bundled = false;
        if (cardImg != null && cardImg.startsWith("dish_")) {
            String portrait = "card_" + cardImg.substring(5);
            if (c.getResources().getIdentifier(portrait, "drawable", c.getPackageName()) != 0) {
                cardImg = portrait;
                bundled = true;
            }
        }
        ImageLoader.load(b.image, cardImg);
        b.image.post(() -> applyTopCrop(b.image));
        b.textShade.setVisibility(bundled ? View.GONE : View.VISIBLE);

        // allergen and veg tags
        b.tagRow.removeAllViews();
        if (m.allergens != null) for (String a : m.allergens) b.tagRow.addView(LineViews.tag(c, a));
        if (m.tags != null) {
            if (m.tags.contains("vegan")) b.tagRow.addView(LineViews.tag(c, "vegan"));
            else if (m.tags.contains("vegetarian")) b.tagRow.addView(LineViews.tag(c, "veg"));
        }

        // favourite heart
        boolean fav = favourites.contains(m.id);
        b.favButton.setImageResource(fav ? R.drawable.ic_favorite_filled : R.drawable.ic_favorite);
        b.favButton.setImageTintList(ColorStateList.valueOf(Ui.color(c, fav ? R.color.chili : R.color.ink_2)));
        b.favButton.setOnClickListener(v -> listener.onFavouriteClick(m, !fav));

        b.card.setStrokeColor(Ui.color(c, R.color.line));
        b.card.setStrokeWidth(Ui.dp(c, 1));

        // unavailable overlay
        b.unavailableLabel.setVisibility(m.isAvailable ? View.GONE : View.VISIBLE);
        b.image.setAlpha(m.isAvailable ? 1f : 0.45f);
        b.getRoot().setOnClickListener(v -> listener.onItemClick(m));
        b.addButton.setOnClickListener(v -> listener.onItemClick(m));
        b.infoIcon.setOnClickListener(v -> listener.onItemClick(m));
    }

    static class HeaderVH extends RecyclerView.ViewHolder {
        final ItemSectionHeaderBinding b;
        HeaderVH(ItemSectionHeaderBinding b) { super(b.getRoot()); this.b = b; }
    }

    static class ItemVH extends RecyclerView.ViewHolder {
        final ItemMenuCardBinding b;
        ItemVH(ItemMenuCardBinding b) {
            super(b.getRoot());
            this.b = b;
            // keep the dish photo filling the card but anchored to the top (re-applied whenever the size changes)
            b.image.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> applyTopCrop(b.image));
        }
    }

    /** Scale the photo to cover the view and align it to the top edge (like centerCrop, but top-anchored). */
    static void applyTopCrop(android.widget.ImageView v) {
        android.graphics.drawable.Drawable d = v.getDrawable();
        int w = v.getWidth(), h = v.getHeight();
        if (d == null || w == 0 || h == 0) return;
        int iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) return;
        float s = Math.max((float) w / iw, (float) h / ih);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(s, s);
        m.postTranslate((w - iw * s) / 2f, 0f);
        v.setImageMatrix(m);
    }

    static class DealVH extends RecyclerView.ViewHolder {
        final ItemDealCardBinding b;
        DealVH(ItemDealCardBinding b) { super(b.getRoot()); this.b = b; }
    }
}
