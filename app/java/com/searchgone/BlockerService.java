package com.searchgone;

import android.accessibilityservice.AccessibilityService;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

public class BlockerService extends AccessibilityService {
    static boolean running;
    private static BlockerService instance;

    private static final String INSTAGRAM = "com.instagram.android";
    private static final long TICK_MS = 300;
    private static final long KEEP_WATCHING_MS = 5000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { check(); }
    };
    private final Rect patchBounds = new Rect();
    private Store store;
    private WindowManager windows;
    private View patch;
    private long lastSeen, lastCounted, uncounted, lastEscape, lastToast;
    private int escapes;

    @Override protected void onServiceConnected() {
        store = new Store(this);
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        running = true;
        instance = this;
        lastSeen = SystemClock.elapsedRealtime();
        check();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!running) return;
        ScreenReport.events++;
        lastSeen = SystemClock.elapsedRealtime();
        check();
    }

    @Override public void onInterrupt() {}

    /** Recording polls on its own, so the report still works if the phone delivers no events. */
    static void record() {
        ScreenReport.start();
        instance.check();
    }

    @Override public void onDestroy() {
        running = false;
        instance = null;
        handler.removeCallbacks(tick);
        hidePatch();
        super.onDestroy();
    }

    private void check() {
        handler.removeCallbacks(tick);
        long now = SystemClock.elapsedRealtime();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        boolean inInstagram = root != null && INSTAGRAM.contentEquals(String.valueOf(root.getPackageName()))
                && ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive();
        if (ScreenReport.recording)
            ScreenReport.capture(root, INSTAGRAM, getResources().getDisplayMetrics().heightPixels);

        if (inInstagram && store.agreed()) {
            lastSeen = now;
            countTime(now);
            if (store.locked()) lockOut(now);
            else blockSearch(root, now);
        } else {
            lastCounted = 0;
            hidePatch();
        }
        // The active window is briefly unknown during transitions, so keep looking for a few seconds.
        if (ScreenReport.recording || now - lastSeen < KEEP_WATCHING_MS) handler.postDelayed(tick, TICK_MS);
    }

    private void countTime(long now) {
        if (lastCounted != 0 && store.limitMinutes() > 0) uncounted += now - lastCounted;
        lastCounted = now;
        if (uncounted >= 1000) {
            store.addUsed(uncounted);
            uncounted = 0;
        }
    }

    private void lockOut(long now) {
        hidePatch();
        performGlobalAction(GLOBAL_ACTION_HOME);
        if (now - lastToast > 3000) {
            lastToast = now;
            Toast.makeText(this, R.string.locked, Toast.LENGTH_LONG).show();
        }
    }

    private void blockSearch(AccessibilityNodeInfo root, long now) {
        AccessibilityNodeInfo tab = searchTab(root);
        if (isSelected(tab) || visible(root, "action_bar_search_edit_text") != null) escape(root, now);
        else escapes = 0;
        if (tab == null) hidePatch();
        else showPatch(tab);
    }

    /** Go to the home feed; if Explore is still open, press Back, then leave Instagram altogether. */
    private void escape(AccessibilityNodeInfo root, long now) {
        if (now - lastEscape < 500) return;
        lastEscape = now;
        escapes++;
        AccessibilityNodeInfo feed = visible(root, "feed_tab");
        if (escapes > 4) performGlobalAction(GLOBAL_ACTION_HOME);
        else if (escapes > 2 || feed == null || !feed.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            performGlobalAction(GLOBAL_ACTION_BACK);
    }

    private static AccessibilityNodeInfo searchTab(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo tab = visible(root, "search_tab");
        if (tab != null) return tab;
        // shortcut: the label fallback is English only; add translations if Instagram renames search_tab
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByText("Search and explore"))
            if (node.isVisibleToUser() && "Search and explore".equalsIgnoreCase(String.valueOf(node.getContentDescription())))
                return node;
        return null;
    }

    private static AccessibilityNodeInfo visible(AccessibilityNodeInfo root, String id) {
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(INSTAGRAM + ":id/" + id))
            if (node.isVisibleToUser()) return node;
        return null;
    }

    /** Instagram may mark the tab or the icon inside it as selected. */
    private static boolean isSelected(AccessibilityNodeInfo node) {
        if (node == null) return false;
        if (node.isSelected()) return true;
        for (int i = 0; i < node.getChildCount(); i++) if (isSelected(node.getChild(i))) return true;
        return false;
    }

    private void showPatch(AccessibilityNodeInfo tab) {
        Rect bounds = new Rect();
        tab.getBoundsInScreen(bounds);
        if (patch != null && bounds.equals(patchBounds)) return;
        hidePatch();
        patchBounds.set(bounds);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                bounds.width(), bounds.height(), bounds.left, bounds.top,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        patch = new View(this);
        patch.setBackgroundColor(dark ? Color.BLACK : Color.WHITE);
        patch.setClickable(true);
        patch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        windows.addView(patch, params);
    }

    private void hidePatch() {
        if (patch == null) return;
        windows.removeView(patch);
        patch = null;
    }
}
