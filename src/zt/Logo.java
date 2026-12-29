package zt;

import java.util.ArrayList;
import java.util.List;

/**
 * The ZeroTelemetry wordmark as pixel art: red "ZERO", then "TELEMETRY" in white with the logo's two
 * horizontal stripes cut out. Drawn as plain rectangles, so it needs no texture loading, which
 * differs between Minecraft versions.
 */
final class Logo {
    private static final String TEXT = "ZEROTELEMETRY";
    /** Each letter is a 5 by 5 grid; one cell is 3 pixels square. */
    private static final int CELL_W = 3, CELL_H = 3, GAP = 4;
    static final int WIDTH = TEXT.length() * (5 * CELL_W + GAP) - GAP, HEIGHT = 5 * CELL_H;
    private static final int RED = 0xFFFF2F31, WHITE = 0xFFF4F4F4;

    /** The pixel rows cut out of the striped letters. */
    private static final int SLICE_A = 4, SLICE_B = 10;

    /** Rows as bit patterns. */
    private static int[] glyph(char c) {
        switch (c) {
            case 'Z': return new int[]{0b11111, 0b00010, 0b00100, 0b01000, 0b11111};
            case 'E': return new int[]{0b11111, 0b10000, 0b11110, 0b10000, 0b11111};
            case 'R': return new int[]{0b11110, 0b10001, 0b11110, 0b10100, 0b10011};
            case 'O': return new int[]{0b01110, 0b10001, 0b10001, 0b10001, 0b01110};
            case 'T': return new int[]{0b11111, 0b00100, 0b00100, 0b00100, 0b00100};
            case 'L': return new int[]{0b10000, 0b10000, 0b10000, 0b10000, 0b11111};
            case 'M': return new int[]{0b10001, 0b11011, 0b10101, 0b10001, 0b10001};
            default:  return new int[]{0b10001, 0b01010, 0b00100, 0b00100, 0b00100};
        }
    }

    /** Rectangles as {x1, y1, x2, y2, argb}. */
    static List<int[]> rectangles() {
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < TEXT.length(); i++) {
            boolean striped = i >= 4;
            int[] rows = glyph(TEXT.charAt(i));
            int left = i * (5 * CELL_W + GAP);
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 5; ) {
                    if ((rows[row] & (16 >> col)) == 0) { col++; continue; }
                    int start = col;
                    while (col < 5 && (rows[row] & (16 >> col)) != 0) col++;
                    int x1 = left + start * CELL_W, x2 = left + col * CELL_W;
                    int top = row * CELL_H, bottom = top + CELL_H;
                    if (!striped) { out.add(new int[]{x1, top, x2, bottom, RED}); continue; }
                    for (int y = top; y < bottom; y++)
                        if (y != SLICE_A && y != SLICE_B) out.add(new int[]{x1, y, x2, y + 1, WHITE});
                }
            }
        }
        return out;
    }
}
