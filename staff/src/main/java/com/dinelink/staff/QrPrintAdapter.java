package com.dinelink.staff;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.print.pdf.PrintedPdfDocument;

import com.dinelink.core.model.DiningTable;

import java.io.FileOutputStream;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * "Print all": one page per table card, sent to Android's print screen as a single job
 * (you can also choose "Save as PDF" there).
 */
public class QrPrintAdapter extends PrintDocumentAdapter {

    private static final Logger LOG = Logger.getLogger(QrPrintAdapter.class.getName());

    private final Context context;
    private final String restaurant;
    private final List<DiningTable> tables;
    private PrintAttributes attributes;

    private QrPrintAdapter(Context context, String restaurant, List<DiningTable> tables) {
        this.context = context;
        this.restaurant = restaurant;
        this.tables = tables;
    }

    public static void print(Context context, String restaurant, List<DiningTable> tables) {
        PrintManager pm = (PrintManager) context.getSystemService(Context.PRINT_SERVICE);
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A6)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build();
        pm.print("DineLink table cards", new QrPrintAdapter(context, restaurant, tables), attrs);
    }

    @Override
    public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                         CancellationSignal cancel, LayoutResultCallback callback, Bundle extras) {
        attributes = newAttributes;
        if (cancel.isCanceled()) {
            callback.onLayoutCancelled();
            return;
        }
        PrintDocumentInfo info = new PrintDocumentInfo.Builder("dinelink_table_cards.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(tables.size())
                .build();
        callback.onLayoutFinished(info, true);
    }

    @Override
    public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                        CancellationSignal cancel, WriteResultCallback callback) {
        PrintedPdfDocument pdf = new PrintedPdfDocument(context, attributes);
        try {
            for (int i = 0; i < tables.size(); i++) {
                if (cancel.isCanceled()) {
                    callback.onWriteCancelled();
                    return;
                }
                PdfDocument.Page page = pdf.startPage(i);
                Canvas c = page.getCanvas();
                Bitmap card = QrHelper.card(restaurant, tables.get(i));
                // Fit the card inside the page, keeping its shape
                float pw = c.getWidth();
                float ph = c.getHeight();
                float scale = Math.min(pw / card.getWidth(), ph / card.getHeight());
                float w = card.getWidth() * scale;
                float h = card.getHeight() * scale;
                c.drawBitmap(card, null, new RectF((pw - w) / 2, (ph - h) / 2, (pw + w) / 2, (ph + h) / 2), null);
                pdf.finishPage(page);
                card.recycle();
            }
            try (FileOutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                pdf.writeTo(out);
            }
            callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Printing the QR cards failed", e);
            callback.onWriteFailed(e.getMessage());
        } finally {
            pdf.close();
        }
    }
}
