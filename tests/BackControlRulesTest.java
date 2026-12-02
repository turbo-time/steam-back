package org.steamback.helper;

public final class BackControlRulesTest {
    public static void main(String[] args) {
        expect(true, BackControlRules.isBackControl("Go back", null, null), "accessible Back");
        expect(true, BackControlRules.isBackControl(null, "Back", null), "visible Back label");
        expect(true, BackControlRules.isBackControl("Store, back", null, null), "navigation label");
        expect(true, BackControlRules.isBackControl(null, null, "steam:id/headerBack"), "Back ID");
        expect(false, BackControlRules.isBackControl(null, null, null), "missing arrow");
        expect(false, BackControlRules.isBackControl("Shopping cart", null, null), "cart in header");
        expect(false, BackControlRules.isBackControl("Back", null, "steam:id/shoppingCart"),
                "Back label on a cart ID");
        expect(false, BackControlRules.isBackControl("Cart", "Back", "steam:id/headerBack"),
                "conflicting accessibility label");
        expect(false, BackControlRules.isBackControl("Back to cart", null, null),
                "shopping label containing Back");
        expect(false, BackControlRules.isBackControl("Back to top", null, null),
                "Back to top is not page navigation");
        expect(false, BackControlRules.isBackControl("Store", null, "steam:id/back"),
                "unknown label on Back ID");
        expect(false, BackControlRules.isBackControl("Back to games results", null,
                "steam:id/cart_icon"), "cart ID with a navigation label");
        expect(false, BackControlRules.isBackControl(null, null, "steam:id/header_button"),
                "unlabelled button with a generic ID");

        expect(true, inPortraitHeader(18, 60, 144, 180), "top-left header button");
        expect(true, inPortraitHeader(18, 300, 144, 465), "taller profile header button");
        expect(false, inPortraitHeader(850, 60, 970, 180), "right side of header");
        expect(false, inPortraitHeader(18, 450, 144, 570), "Back link inside page content");
        expect(false, inPortraitHeader(18, 60, 700, 180), "entire toolbar");
        expect(false, inPortraitHeader(18, 60, 18, 180), "empty bounds");
        expect(true, BackControlRules.inHeader(50, 80, 1080, 2200,
                68, 140, 194, 260, 3f), "offset app window");
        System.out.println("Passed 20 Back control checks");
    }

    private static boolean inPortraitHeader(int left, int top, int right, int bottom) {
        return BackControlRules.inHeader(0, 0, 1080, 2200, left, top, right, bottom, 3f);
    }

    private static void expect(boolean expected, boolean actual, String label) {
        if (actual != expected) {
            throw new AssertionError(label + " expected " + expected + " but was " + actual);
        }
    }
}
