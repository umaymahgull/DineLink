package com.dinelink.core.cart;

import com.dinelink.core.exception.CartStorageException;
import com.dinelink.core.model.CartLine;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Saves the cart to a JSON file ({@code cart.json} in the app's private files folder) and loads it
 * again, so the cart survives the app being closed or the phone restarting.
 *
 * <p>File format (one object per line of the cart):</p>
 * <pre>
 * [{"itemId":"abc","name":"Chicken Karahi","unitPrice":1850,"qty":2,"sizeName":"Full",
 *   "spiceLevel":3,"notes":"","station":"grill","imageUrl":"dish_karahi","source":"manual"}]
 * </pre>
 * Empty strings mean "no value". The file is written to {@code cart.json.tmp} first and then
 * renamed, so a crash half-way through never leaves a broken cart file behind.
 */
public class CartStore {

    private static final String KEY_ITEM_ID = "itemId";
    private static final String KEY_NAME = "name";
    private static final String KEY_UNIT_PRICE = "unitPrice";
    private static final String KEY_QTY = "qty";
    private static final String KEY_SIZE = "sizeName";
    private static final String KEY_SPICE = "spiceLevel";
    private static final String KEY_NOTES = "notes";
    private static final String KEY_STATION = "station";
    private static final String KEY_IMAGE = "imageUrl";
    private static final String KEY_SOURCE = "source";

    private final File file;

    /** @param file where the cart is kept, e.g. {@code new File(context.getFilesDir(), "cart.json")} */
    public CartStore(File file) {
        this.file = file;
    }

    /** @return true if a saved cart file exists */
    public boolean exists() {
        return file.exists();
    }

    /**
     * Writes the cart to the file, replacing what was there.
     *
     * @param lines the cart lines to save
     * @throws CartStorageException if the file cannot be written
     */
    public void save(List<CartLine> lines) throws CartStorageException {
        File tmp = new File(file.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) {
            out.write(toJson(lines).getBytes(StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            throw new CartStorageException("Could not write " + file.getName(), e);
        }
        // Linux/Android replaces the old file in one step; Windows needs it deleted first.
        if (!tmp.renameTo(file) && !(file.delete() && tmp.renameTo(file))) {
            throw new CartStorageException("Could not replace " + file.getName(), null);
        }
    }

    /**
     * Reads the cart from the file.
     *
     * @return the saved lines, or an empty list if nothing was saved yet
     * @throws CartStorageException if the file exists but cannot be read or is not valid JSON
     */
    public List<CartLine> load() throws CartStorageException {
        if (!file.exists()) return new ArrayList<>();
        try (InputStream in = new FileInputStream(file)) {
            byte[] bytes = new byte[(int) file.length()];
            int read = 0;
            while (read < bytes.length) {
                int n = in.read(bytes, read, bytes.length - read);
                if (n < 0) break;
                read += n;
            }
            return fromJson(new String(bytes, 0, read, StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            throw new CartStorageException("Could not read " + file.getName(), e);
        }
    }

    /**
     * @param lines cart lines
     * @return the JSON text for them (same format the old SharedPreferences version used)
     * @throws JSONException if a value cannot be stored in JSON
     */
    public static String toJson(List<CartLine> lines) throws JSONException {
        JSONArray arr = new JSONArray();
        for (CartLine l : lines) {
            JSONObject o = new JSONObject();
            o.put(KEY_ITEM_ID, l.itemId);
            o.put(KEY_NAME, l.name);
            o.put(KEY_UNIT_PRICE, l.unitPrice);
            o.put(KEY_QTY, l.qty);
            o.put(KEY_SIZE, nullToEmpty(l.sizeName));
            o.put(KEY_SPICE, l.spiceLevel);
            o.put(KEY_NOTES, nullToEmpty(l.notes));
            o.put(KEY_STATION, nullToEmpty(l.station));
            o.put(KEY_IMAGE, nullToEmpty(l.imageUrl));
            o.put(KEY_SOURCE, l.source);
            arr.put(o);
        }
        return arr.toString();
    }

    /**
     * @param json text written by {@link #toJson(List)}
     * @return the cart lines it describes
     * @throws JSONException if the text is not a valid cart
     */
    public static List<CartLine> fromJson(String json) throws JSONException {
        List<CartLine> list = new ArrayList<>();
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            CartLine l = new CartLine();
            l.itemId = o.getString(KEY_ITEM_ID);
            l.name = o.getString(KEY_NAME);
            l.unitPrice = o.getInt(KEY_UNIT_PRICE);
            l.qty = o.getInt(KEY_QTY);
            l.sizeName = emptyToNull(o.optString(KEY_SIZE));
            l.spiceLevel = o.optInt(KEY_SPICE);
            l.notes = emptyToNull(o.optString(KEY_NOTES));
            l.station = emptyToNull(o.optString(KEY_STATION));
            l.imageUrl = emptyToNull(o.optString(KEY_IMAGE));
            l.source = o.optString(KEY_SOURCE, CartLineFactory.SOURCE_MANUAL);
            list.add(l);
        }
        return list;
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
