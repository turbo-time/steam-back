package org.steamback.helper;

import java.util.Locale;
import java.util.Set;

final class BackControlRules {
    private static final Set<String> BACK_LABELS = Set.of(
            "back", "go back", "navigate back", "navigate up", "back button",
            "back, button", "previous page", "go to previous page");
    private static final Set<String> BACK_IDS = Set.of(
            "back", "back_button", "back_arrow", "btn_back", "nav_back", "navigator_back",
            "header_back", "toolbar_back", "navigation_back", "navigate_up", "action_bar_up");

    private BackControlRules() {}

    static int headerDepth(float density) {
        return Math.round(164 * density);
    }

    static boolean isBackControl(String description, String text, String viewId) {
        String label = normalized(description);
        String caption = normalized(text);
        String id = resourceEntry(viewId);

        if (isShoppingControl(label) || isShoppingControl(caption) || isShoppingControl(id)) {
            return false;
        }
        if (isBackLabel(label) || isBackLabel(caption)) {
            return true;
        }
        return label.isEmpty() && caption.isEmpty() && BACK_IDS.contains(id);
    }

    static boolean inHeader(
            int windowLeft, int windowTop, int windowWidth, int windowHeight,
            int left, int top, int right, int bottom, float density) {
        int width = right - left;
        int height = bottom - top;
        if (width <= 0 || height <= 0 || windowWidth <= 0 || windowHeight <= 0) {
            return false;
        }
        int maxWidth = Math.min(Math.round(160 * density), Math.round(windowWidth * 0.40f));
        int maxDepth = Math.min(windowHeight, headerDepth(density));
        return width <= maxWidth && height <= Math.round(80 * density)
                && left >= windowLeft && top >= windowTop
                && right <= windowLeft + Math.round(windowWidth * 0.40f)
                && bottom <= windowTop + maxDepth;
    }

    private static boolean isBackLabel(String value) {
        return BACK_LABELS.contains(value) || value.endsWith(", back");
    }

    private static boolean isShoppingControl(String value) {
        return value.contains("cart") || value.contains("basket") || value.contains("checkout")
                || value.contains("shopping") || value.contains("trolley")
                || value.equals("bag") || value.endsWith("_bag");
    }

    private static String resourceEntry(String value) {
        if (value == null) {
            return "";
        }
        String entry = value.substring(value.lastIndexOf('/') + 1);
        return normalized(entry.replaceAll("([a-z0-9])([A-Z])", "$1_$2").replace('-', '_'));
    }

    private static String normalized(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }
}
