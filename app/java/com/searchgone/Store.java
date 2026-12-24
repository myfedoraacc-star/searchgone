package com.searchgone;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Calendar;

final class Store {
    private final SharedPreferences prefs;

    Store(Context context) {
        prefs = context.getSharedPreferences("searchgone", Context.MODE_PRIVATE);
    }

    boolean agreed() { return prefs.getBoolean("agreed", false); }

    void agree() { prefs.edit().putBoolean("agreed", true).apply(); }

    int limitMinutes() { return prefs.getInt("limit", 0); }

    void setLimitMinutes(int minutes) { prefs.edit().putInt("limit", minutes).apply(); }

    long usedMs() { return prefs.getInt("day", 0) == today() ? prefs.getLong("used", 0) : 0; }

    void addUsed(long ms) {
        prefs.edit().putLong("used", usedMs() + ms).putInt("day", today()).apply();
    }

    boolean locked() { return Limits.isOver(limitMinutes(), usedMs()); }

    // shortcut: trusts the phone's clock, so changing the date resets the day; use a trusted time source if that matters
    private static int today() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
    }
}
