package com.dinelink.core.ui;

import android.annotation.SuppressLint;
import android.widget.ImageView;

import com.dinelink.core.R;
import com.squareup.picasso.Picasso;

/**
 * Loads a dish photo.
 *  - "https://..." links load from the internet with Picasso (TheMealDB, Firebase Hosting).
 *  - A plain name such as "dish_karahi" uses the photo bundled in res/drawable-nodpi (demo data).
 */
public final class ImageLoader {
    private ImageLoader() { }

    @SuppressLint("DiscouragedApi")
    public static void load(ImageView view, String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            Picasso.get().cancelRequest(view);
            view.setImageResource(R.drawable.img_placeholder);
            return;
        }
        if (imageUrl.startsWith("http")) {
            Picasso.get().load(imageUrl)
                    .placeholder(R.drawable.img_placeholder)
                    .error(R.drawable.img_placeholder)
                    .fit().centerCrop()
                    .into(view);
            return;
        }
        Picasso.get().cancelRequest(view);
        int id = view.getResources().getIdentifier(imageUrl, "drawable", view.getContext().getPackageName());
        view.setImageResource(id != 0 ? id : R.drawable.img_placeholder);
    }
}
