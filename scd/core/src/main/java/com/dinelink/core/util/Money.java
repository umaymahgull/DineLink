package com.dinelink.core.util;

import java.text.NumberFormat;
import java.util.Locale;

/** Money is always a whole number of rupees. Money.format(1850) -> "Rs 1,850". */
public final class Money {
    private Money() { }

    public static String format(int pkr) {
        // Locale.US keeps western digits and comma separators on every phone.
        return "Rs " + NumberFormat.getIntegerInstance(Locale.US).format(pkr);
    }
}
