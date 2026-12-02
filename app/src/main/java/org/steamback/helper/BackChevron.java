package org.steamback.helper;

/**
 * Finds the light left-pointing chevron in Steam's dark header. All coordinates
 * are relative to the captured Steam window.
 */
final class BackChevron {
    private static final byte BRIGHT = 1;
    private static final byte VISITED = 2;
    private static final float MAX_CENTER_Y = 0.36f;

    private BackChevron() {}

    static int scanWidth(int referenceWidth) {
        return Math.round(referenceWidth * 0.13f);
    }

    static int scanHeight(int referenceWidth) {
        // Include the entire chevron and its dark margin on the taller profile header.
        return Math.round(referenceWidth * (MAX_CENTER_Y + 0.05f));
    }

    static Point find(int[] pixels, int width, int height, int referenceWidth) {
        if (width < 1 || height < 1 || referenceWidth < 240
                || pixels.length != width * height) {
            return null;
        }
        byte[] mask = new byte[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int low = Math.min((pixel >> 16) & 255, Math.min((pixel >> 8) & 255, pixel & 255));
            if (low >= 135 && brightestChannel(pixel) - low <= 50) {
                mask[i] = BRIGHT;
            }
        }

        int[] component = new int[pixels.length];
        int[] rowLeft = new int[height];
        int[] rowRight = new int[height];
        Point match = null;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i] != BRIGHT) {
                continue;
            }
            int size = collect(mask, width, height, i, component);
            Point point = matchComponent(pixels, width, height, referenceWidth,
                    component, size, rowLeft, rowRight);
            if (point != null) {
                if (match != null) {
                    return null;
                }
                match = point;
            }
        }
        return match;
    }

    private static int collect(byte[] mask, int width, int height, int start, int[] component) {
        mask[start] = VISITED;
        component[0] = start;
        int count = 1;
        for (int i = 0; i < count; i++) {
            int x = component[i] % width;
            int y = component[i] / width;
            for (int nearbyY = Math.max(0, y - 1); nearbyY <= Math.min(height - 1, y + 1); nearbyY++) {
                int row = nearbyY * width;
                for (int nearbyX = Math.max(0, x - 1); nearbyX <= Math.min(width - 1, x + 1); nearbyX++) {
                    int neighbor = row + nearbyX;
                    if (mask[neighbor] == BRIGHT) {
                        mask[neighbor] = VISITED;
                        component[count++] = neighbor;
                    }
                }
            }
        }
        return count;
    }

    private static Point matchComponent(int[] pixels, int width, int height, int referenceWidth,
            int[] component, int count, int[] rowLeft, int[] rowRight) {
        if (count < 9) {
            return null;
        }
        int left = width;
        int top = height;
        int right = -1;
        int bottom = -1;
        for (int i = 0; i < count; i++) {
            int x = component[i] % width;
            int y = component[i] / width;
            left = Math.min(left, x);
            top = Math.min(top, y);
            right = Math.max(right, x);
            bottom = Math.max(bottom, y);
        }

        int glyphWidth = right - left + 1;
        int glyphHeight = bottom - top + 1;
        float centerX = (left + right) / 2f;
        float centerY = (top + bottom) / 2f;
        float ratio = glyphWidth / (float) glyphHeight;
        float fill = count / (float) (glyphWidth * glyphHeight);
        if (glyphHeight < referenceWidth * 0.025f || glyphHeight > referenceWidth * 0.065f
                || ratio < 0.43f || ratio > 0.70f || fill < 0.18f || fill > 0.46f
                || centerX < referenceWidth * 0.042f || centerX > referenceWidth * 0.106f
                || centerY < referenceWidth * 0.045f || centerY > referenceWidth * MAX_CENTER_Y) {
            return null;
        }

        for (int y = top; y <= bottom; y++) {
            rowLeft[y] = width;
            rowRight[y] = -1;
        }
        for (int i = 0; i < count; i++) {
            int x = component[i] % width;
            int y = component[i] / width;
            rowLeft[y] = Math.min(rowLeft[y], x);
            rowRight[y] = Math.max(rowRight[y], x);
        }
        float error = 0;
        for (int y = top; y <= bottom; y++) {
            if (rowRight[y] < rowLeft[y]
                    || rowRight[y] - rowLeft[y] + 1 > Math.ceil(glyphWidth * 0.48)) {
                return null;
            }
            float rowPosition = (y - top) / (float) (glyphHeight - 1);
            float actual = ((rowLeft[y] + rowRight[y]) / 2f - left) / (glyphWidth - 1);
            // A left chevron has its tip in the middle row and arms that extend right.
            float expected = 0.15f + 1.58f * Math.abs(rowPosition - 0.5f);
            error += Math.abs(actual - expected);
        }
        int middleRow = (top + bottom) / 2;
        if (error / glyphHeight > 0.13f || rowLeft[middleRow] - left > glyphWidth * 0.21f
                || !darkMargin(pixels, width, height, left, top, right, bottom, glyphHeight)) {
            return null;
        }
        return new Point(Math.round(centerX), Math.round(centerY));
    }

    private static boolean darkMargin(int[] pixels, int width, int height,
            int left, int top, int right, int bottom, int glyphHeight) {
        int margin = Math.max(2, Math.round(glyphHeight * 0.16f));
        if (left < margin || top < margin || right + margin >= width || bottom + margin >= height) {
            return false;
        }
        int dark = 0;
        int total = 0;
        for (int y = top - margin; y <= bottom + margin; y++) {
            for (int x = left - margin; x <= right + margin; x++) {
                if (y >= top && y <= bottom && x >= left && x <= right) {
                    continue;
                }
                total++;
                if (brightestChannel(pixels[y * width + x]) <= 95) {
                    dark++;
                }
            }
        }
        return dark >= total * 0.89f;
    }

    private static int brightestChannel(int pixel) {
        return Math.max((pixel >> 16) & 255, Math.max((pixel >> 8) & 255, pixel & 255));
    }

    record Point(int x, int y) {}
}
