package org.steamback.helper;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;

public final class BackChevronTest {
    private static final int REFERENCE_WIDTH = 688;
    private static final int WIDTH = BackChevron.scanWidth(REFERENCE_WIDTH);
    private static final int HEIGHT = BackChevron.scanHeight(REFERENCE_WIDTH);
    private static final int HEADER = 0xff1f2027;
    private static final int ICON = 0xffc8cbd1;

    public static void main(String[] args) throws IOException {
        int[] pixels = new int[WIDTH * HEIGHT];
        Arrays.fill(pixels, HEADER);
        expect(find(pixels) == null, "empty header");
        drawChevron(pixels, 50, 155, false);
        BackChevron.Point match = find(pixels);
        expect(match != null && Math.abs(match.x() - 50) < 3 && Math.abs(match.y() - 155) < 3,
                "isolated chevron");
        drawChevron(pixels, 50, 219, false);
        expect(find(pixels) == null, "ambiguous Store- and profile-height chevrons");

        Arrays.fill(pixels, HEADER);
        drawChevron(pixels, 50, 219, false);
        BackChevron.Point profile = find(pixels);
        expect(profile != null && Math.abs(profile.x() - 50) < 3 && profile.y() == 219,
                "chevron in the taller profile header");
        Arrays.fill(pixels, HEADER);
        drawChevron(pixels, 50, 259, false);
        expect(find(pixels) == null, "chevron below the header");

        Arrays.fill(pixels, HEADER);
        drawChevron(pixels, 50, 155, true);
        expect(find(pixels) == null, "right-pointing icon");
        Arrays.fill(pixels, HEADER);
        drawChevron(pixels, 17, 155, false);
        expect(find(pixels) == null, "out-of-slot icon");
        Arrays.fill(pixels, 0xffa3a5a8);
        drawChevron(pixels, 50, 155, false);
        expect(find(pixels) == null, "non-Steam background");

        for (String arg : args) {
            boolean expected = arg.startsWith("+");
            File fixture = new File(arg.substring(1));
            BufferedImage image = ImageIO.read(fixture);
            int reference = image.getWidth();
            int width = Math.min(image.getWidth(), BackChevron.scanWidth(reference));
            int height = Math.min(image.getHeight(), BackChevron.scanHeight(reference));
            int[] header = image.getRGB(0, 0, width, height, null, 0, width);
            BackChevron.Point hit = BackChevron.find(header, width, height, reference);
            expect((hit != null) == expected, fixture.getName());
            if (hit != null) {
                expect(Math.abs(hit.x() - reference * (51f / 688)) < reference * 0.014f,
                        fixture.getName() + " aims at the arrow column");
            }
            System.out.println(fixture.getName() + " -> " + hit);
        }
        System.out.println("Passed 8 synthetic chevron checks and " + args.length + " image cases");
    }

    private static void drawChevron(int[] pixels, int x, int y, boolean facesRight) {
        for (int row = -15; row <= 15; row++) {
            int center = x + (facesRight ? 1 : -1) * (7 - Math.abs(row));
            for (int col = center - 2; col <= center + 2; col++) {
                pixels[(y + row) * WIDTH + col] = ICON;
            }
        }
    }

    private static BackChevron.Point find(int[] pixels) {
        return BackChevron.find(pixels, WIDTH, HEIGHT, REFERENCE_WIDTH);
    }

    private static void expect(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }
}
