package com.dinelink.staff;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import com.dinelink.core.model.DiningTable;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Makes table QR codes with ZXing. Each code is an HTTPS link such as
 * https://your-project.web.app/t/T04 - it opens the app if installed, or the web page that
 * sends the guest to the Play Store with the table remembered.
 */
public final class QrHelper {

    private static final Logger LOG = Logger.getLogger(QrHelper.class.getName());
    private QrHelper() { }

    public static String linkFor(String tableId) {
        return "https://" + BuildConfig.HOSTING_HOST + "/t/" + tableId;
    }

    /** A black-on-white QR code bitmap of the given size in pixels. */
    public static Bitmap qr(String text, int size) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            int[] pixels = new int[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    pixels[y * size + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
        } catch (WriterException | IllegalArgumentException e) {
            LOG.log(Level.WARNING, "Could not draw a QR code", e);
            return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        }
    }

    /**
     * A printable card (A6 proportions): restaurant name, "Table 4", the QR code and the link.
     * Used by "Print this card" and "Print all".
     */
    public static Bitmap card(String restaurant, DiningTable t) {
        int w = 1240;
        int h = 1748;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFF1A1A1A);
        p.setTypeface(Typeface.SERIF);
        p.setTextSize(90);
        c.drawText(restaurant, w / 2f, 180, p);

        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(48);
        p.setColor(0xFF6B6159);
        c.drawText("Scan to order from your table", w / 2f, 260, p);

        Bitmap qr = qr(linkFor(t.id), 900);
        c.drawBitmap(qr, (w - 900) / 2f, 330, null);

        p.setTypeface(Typeface.SERIF);
        p.setColor(0xFF1A1A1A);
        p.setTextSize(120);
        c.drawText(t.label != null && !t.label.isEmpty() ? t.label : "Table " + t.number, w / 2f, 1390, p);

        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(48);
        p.setColor(0xFF6B6159);
        c.drawText("1 Scan    2 Join    3 Order", w / 2f, 1480, p);
        p.setTypeface(Typeface.MONOSPACE);
        p.setTextSize(38);
        c.drawText(linkFor(t.id).replace("https://", ""), w / 2f, 1580, p);
        return bmp;
    }
}
