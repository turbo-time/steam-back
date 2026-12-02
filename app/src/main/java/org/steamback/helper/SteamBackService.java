package org.steamback.helper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Region;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayDeque;
import java.util.List;

public final class SteamBackService extends AccessibilityService {
    private static final String TAG = "SteamBack";
    private static final String STEAM = "com.valvesoftware.android.steam.community";
    private static final int WINDOW_CHANGE_EVENTS = AccessibilityEvent.TYPE_WINDOWS_CHANGED
            | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
    private static final int STEAM_INTERACTION_EVENTS = AccessibilityEvent.TYPE_VIEW_CLICKED
            | AccessibilityEvent.TYPE_VIEW_SCROLLED;
    private static final int MAX_HEADER_NODES = 400;
    private static final long MAX_CAPTURE_AGE_MS = 450;

    static int lastResult = R.string.result_none;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable syncOverlay = this::syncBackWindow;
    private WindowManager windows;
    private KeyguardManager keyguard;
    private PowerManager power;
    private BackWindow backWindow;
    private long interactionVersion;
    private long captureStarted = -1L;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        windows = getSystemService(WindowManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        power = getSystemService(PowerManager.class);
        syncBackWindow();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        int type = event.getEventType();
        boolean windowChanged = (type & WINDOW_CHANGE_EVENTS) != 0;
        boolean fromSteam = STEAM.equals(string(event.getPackageName()));
        if (windowChanged || (fromSteam && (type & STEAM_INTERACTION_EVENTS) != 0)) {
            interactionVersion++;
        }
        if (windows == null) {
            return;
        }
        if (windowChanged || (fromSteam && type != AccessibilityEvent.TYPE_VIEW_SCROLLED)) {
            handler.removeCallbacks(syncOverlay);
            handler.post(syncOverlay);
        }
    }

    private void syncBackWindow() {
        SteamWindow steam = foregroundSteam();
        boolean shouldCapture = steam != null && !steam.editing();
        if (shouldCapture && backWindow == null) {
            BackWindow view = new BackWindow();
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.setTitle("Steam Back");
            try {
                windows.addView(view, params);
                backWindow = view;
            } catch (WindowManager.BadTokenException | SecurityException exception) {
                Log.w(TAG, "Android declined the Back window", exception);
            }
        } else if (!shouldCapture) {
            removeBackWindow();
        }
    }

    private void activateBack() {
        SteamWindow steam = foregroundSteam();
        if (steam == null || steam.editing()) {
            syncBackWindow();
            return;
        }

        if (activateAccessibleArrow(steam)) {
            interactionVersion++;
            lastResult = R.string.result_accessibility;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            checkForVisibleChevron(steam);
        } else {
            lastResult = R.string.result_no_arrow;
        }
    }

    private boolean activateAccessibleArrow(SteamWindow steam) {
        float density = getResources().getDisplayMetrics().density;
        AccessibilityNodeInfo arrow = findUniqueArrow(steam, density);
        if (arrow == null) {
            return false;
        }
        SteamWindow current = foregroundSteam();
        return sameWindow(steam, current) && !current.editing() && arrow.refresh()
                && isBackArrow(arrow, current.bounds(), density)
                && arrow.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private void checkForVisibleChevron(SteamWindow steam) {
        long started = SystemClock.uptimeMillis();
        if (captureStarted >= 0 && started - captureStarted <= MAX_CAPTURE_AGE_MS) {
            return;
        }
        captureStarted = started;
        lastResult = R.string.result_capture_unavailable;
        long version = interactionVersion;
        try {
            takeScreenshotOfWindow(steam.id(), getMainExecutor(), new TakeScreenshotCallback() {
                @Override
                public void onSuccess(ScreenshotResult screenshot) {
                    try (HardwareBuffer buffer = screenshot.getHardwareBuffer()) {
                        SteamWindow current = getCaptureTarget(steam, started, version);
                        if (current != null) {
                            activateVisibleChevron(current, buffer, screenshot, started);
                        }
                    } finally {
                        finishCapture(started);
                    }
                }

                @Override
                public void onFailure(int errorCode) {
                    if (getCaptureTarget(steam, started, version) != null) {
                        lastResult = R.string.result_capture_unavailable;
                    }
                    finishCapture(started);
                }
            });
        } catch (IllegalStateException | IllegalArgumentException | SecurityException exception) {
            lastResult = R.string.result_capture_unavailable;
            finishCapture(started);
        }
    }

    private SteamWindow getCaptureTarget(SteamWindow expected, long started, long version) {
        if (captureStarted != started || interactionVersion != version
                || SystemClock.uptimeMillis() - started > MAX_CAPTURE_AGE_MS) {
            return null;
        }
        SteamWindow current = foregroundSteam();
        return sameWindow(expected, current) && !current.editing() ? current : null;
    }

    private void finishCapture(long started) {
        if (captureStarted == started) {
            captureStarted = -1L;
        }
    }

    private void activateVisibleChevron(SteamWindow steam, HardwareBuffer buffer,
            ScreenshotResult screenshot, long started) {
        Rect bounds = steam.bounds();
        Rect display = windows.getMaximumWindowMetrics().getBounds();
        if (buffer.getWidth() != bounds.width()
                || (buffer.getHeight() != bounds.height()
                && !(bounds.top == display.top && buffer.getHeight() == display.height()))) {
            lastResult = R.string.result_capture_unavailable;
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int referenceWidth = Math.min(bounds.width(), Math.round(480 * density));
        BackChevron.Point point = findScreenshotChevron(buffer, screenshot, referenceWidth);
        if (point == null) {
            lastResult = R.string.result_no_arrow;
            return;
        }
        int x = bounds.left + point.x();
        int y = bounds.top + point.y();
        if (SystemClock.uptimeMillis() - started > MAX_CAPTURE_AGE_MS
                || !canTapAt(steam, x, y)) {
            lastResult = R.string.result_capture_unavailable;
            return;
        }

        Path tap = new Path();
        tap.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(tap, 0, 40))
                .build();
        lastResult = dispatchGesture(gesture, null, null)
                ? R.string.result_shape : R.string.result_capture_unavailable;
    }

    private BackChevron.Point findScreenshotChevron(
            HardwareBuffer buffer, ScreenshotResult screenshot, int referenceWidth) {
        Bitmap hardware = Bitmap.wrapHardwareBuffer(buffer, screenshot.getColorSpace());
        if (hardware == null) {
            return null;
        }
        try {
            Bitmap software = hardware.copy(Bitmap.Config.ARGB_8888, false);
            if (software == null) {
                return null;
            }
            try {
                int width = Math.min(software.getWidth(), BackChevron.scanWidth(referenceWidth));
                int height = Math.min(software.getHeight(), BackChevron.scanHeight(referenceWidth));
                int[] pixels = new int[width * height];
                software.getPixels(pixels, 0, width, 0, 0, width, height);
                return BackChevron.find(pixels, width, height, referenceWidth);
            } finally {
                software.recycle();
            }
        } finally {
            hardware.recycle();
        }
    }

    private boolean canTapAt(SteamWindow steam, int x, int y) {
        SteamWindow current = foregroundSteam();
        if (!sameWindow(steam, current) || current.editing() || !current.bounds().contains(x, y)) {
            return false;
        }
        List<AccessibilityWindowInfo> visibleWindows = getWindows();
        if (visibleWindows == null) {
            return false;
        }
        Region region = new Region();
        for (AccessibilityWindowInfo window : visibleWindows) {
            if (window.getLayer() <= current.layer()) {
                continue;
            }
            window.getRegionInScreen(region);
            if (region.contains(x, y)) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameWindow(SteamWindow expected, SteamWindow current) {
        return current != null && current.id() == expected.id()
                && current.bounds().equals(expected.bounds());
    }

    private SteamWindow foregroundSteam() {
        if (windows == null || keyguard.isKeyguardLocked() || !power.isInteractive()) {
            return null;
        }
        List<AccessibilityWindowInfo> visibleWindows = getWindows();
        if (visibleWindows == null) {
            return null;
        }
        AccessibilityWindowInfo topApp = null;
        boolean keyboardShowing = false;
        for (AccessibilityWindowInfo window : visibleWindows) {
            int type = window.getType();
            if (type == AccessibilityWindowInfo.TYPE_SYSTEM && window.isFocused()) {
                return null;
            }
            if (type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                keyboardShowing = true;
            }
            if (type == AccessibilityWindowInfo.TYPE_APPLICATION && !window.isInPictureInPictureMode()
                    && (topApp == null || window.getLayer() > topApp.getLayer())) {
                topApp = window;
            }
        }
        if (topApp == null) {
            return null;
        }
        for (AccessibilityWindowInfo window : visibleWindows) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION
                    && window.isFocused() && window.getId() != topApp.getId()) {
                return null;
            }
        }

        AccessibilityNodeInfo root = topApp.getRoot();
        if (root == null || !STEAM.equals(string(root.getPackageName()))) {
            return null;
        }
        Rect bounds = new Rect();
        topApp.getBoundsInScreen(bounds);
        Rect display = windows.getMaximumWindowMetrics().getBounds();
        if (bounds.width() < display.width() * 0.85f
                || bounds.height() < display.height() * 0.80f) {
            return null;
        }
        AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        return new SteamWindow(topApp.getId(), topApp.getLayer(), root, bounds,
                keyboardShowing || (focused != null && focused.isEditable()));
    }

    private AccessibilityNodeInfo findUniqueArrow(SteamWindow steam, float density) {
        Rect header = new Rect(steam.bounds());
        header.right = header.left + Math.round(header.width() * 0.40f);
        header.bottom = Math.min(header.bottom, header.top + BackControlRules.headerDepth(density));
        ArrayDeque<AccessibilityNodeInfo> pending = new ArrayDeque<>();
        pending.add(steam.root());
        AccessibilityNodeInfo match = null;
        Rect nodeBounds = new Rect();
        int visited = 0;
        while (!pending.isEmpty()) {
            AccessibilityNodeInfo node = pending.removeFirst();
            if (++visited > MAX_HEADER_NODES) {
                return null;
            }
            if ("android.webkit.WebView".equals(string(node.getClassName()))) {
                continue;
            }
            node.getBoundsInScreen(nodeBounds);
            if (node != steam.root() && !nodeBounds.isEmpty() && !Rect.intersects(header, nodeBounds)) {
                continue;
            }
            if (isBackArrow(node, steam.bounds(), density)) {
                if (match != null) {
                    return null;
                }
                match = node;
            }
            int children = node.getChildCount();
            if (children + pending.size() > MAX_HEADER_NODES) {
                return null;
            }
            for (int i = 0; i < children; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) {
                    pending.addLast(child);
                }
            }
        }
        return match;
    }

    private boolean isBackArrow(AccessibilityNodeInfo node, Rect window, float density) {
        if (!STEAM.equals(string(node.getPackageName()))
                || !node.isVisibleToUser() || !node.isEnabled()
                || node.isEditable()
                || !node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
                || !BackControlRules.isBackControl(string(node.getContentDescription()),
                        string(node.getText()), node.getViewIdResourceName())) {
            return false;
        }
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        return BackControlRules.inHeader(window.left, window.top, window.width(), window.height(),
                bounds.left, bounds.top, bounds.right, bounds.bottom, density);
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        captureStarted = -1L;
        handler.removeCallbacks(syncOverlay);
        removeBackWindow();
        super.onDestroy();
    }

    private void removeBackWindow() {
        if (backWindow != null) {
            BackWindow previous = backWindow;
            backWindow = null;
            windows.removeViewImmediate(previous);
        }
    }

    private static String string(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    private record SteamWindow(
            int id, int layer, AccessibilityNodeInfo root, Rect bounds, boolean editing) {}

    private final class BackWindow extends View {
        private final OnBackInvokedCallback callback = SteamBackService.this::activateBack;
        private OnBackInvokedDispatcher dispatcher;

        private BackWindow() {
            super(SteamBackService.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            dispatcher = findOnBackInvokedDispatcher();
            if (dispatcher != null) {
                dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                        callback);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (dispatcher != null) {
                dispatcher.unregisterOnBackInvokedCallback(callback);
                dispatcher = null;
            }
            super.onDetachedFromWindow();
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getKeyCode() != KeyEvent.KEYCODE_BACK) {
                return super.dispatchKeyEvent(event);
            }
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                activateBack();
            }
            return true;
        }
    }
}
