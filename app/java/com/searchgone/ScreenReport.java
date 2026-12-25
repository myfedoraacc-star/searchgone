package com.searchgone;

import android.graphics.Rect;
import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.LinkedHashSet;
import java.util.Set;

/** Diagnostic: the view names on Instagram's last screen, kept in memory only, for fixing detection. */
final class ScreenReport {
    private static final int MAX_LINES = 150;

    static boolean recording;
    private static String lastScreen = "";
    private static String lastWindow = "none";
    private static int screens, checks, noWindow;
    static int events;

    static void start() {
        recording = true;
        lastScreen = "";
        lastWindow = "none";
        screens = checks = noWindow = events = 0;
    }

    static void capture(AccessibilityNodeInfo root, String instagram, int screenHeight) {
        checks++;
        if (root == null) {
            noWindow++;
            return;
        }
        String window = String.valueOf(root.getPackageName());
        if (!instagram.equals(window)) {
            lastWindow = window;
            return;
        }
        Set<String> lines = new LinkedHashSet<String>();
        walk(root, screenHeight, lines, 0);
        StringBuilder text = new StringBuilder();
        for (String line : lines) text.append(line).append('\n');
        lastScreen = text.toString();
        screens++;
    }

    static String finish() {
        recording = false;
        return "SearchGone 1.2 report\nPhone: " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE
                + "\nInstagram events: " + events + "\nChecks: " + checks + ", no window: " + noWindow
                + "\nInstagram screens seen: " + screens + "\nLast other app: " + lastWindow + "\n" + lastScreen;
    }

    private static void walk(AccessibilityNodeInfo node, int height, Set<String> lines, int depth) {
        if (node == null || depth > 60 || lines.size() >= MAX_LINES) return;
        if (node.isVisibleToUser()) {
            Rect b = new Rect();
            node.getBoundsInScreen(b);
            String id = node.getViewIdResourceName();
            // Labels only from the top and bottom bars, so posts and messages stay out of the report.
            boolean bar = b.bottom < height * 0.12 || b.top > height * 0.85;
            CharSequence label = !bar ? null
                    : node.getContentDescription() != null ? node.getContentDescription() : node.getText();
            if (id != null || label != null || node.isSelected()) {
                String type = String.valueOf(node.getClassName());
                lines.add((id == null ? "-" : id.substring(id.indexOf('/') + 1))
                        + " " + type.substring(type.lastIndexOf('.') + 1)
                        + (node.isSelected() ? " SELECTED" : "")
                        + (label == null ? "" : " \"" + label + "\"")
                        + (bar ? " " + b.toShortString() : ""));
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) walk(node.getChild(i), height, lines, depth + 1);
    }
}
