package com.mira.factions.map;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/** Pure geometry shared by every renderer. North is negative Z. */
public final class MapGrid {
    public static final int SIZE = 30;
    public static final int CENTER = SIZE / 2;
    private MapGrid() {}

    public static <T> List<List<T>> cells(int centerX, int centerZ, BiFunction<Integer,Integer,T> lookup) {
        List<List<T>> rows = new ArrayList<>(SIZE);
        for (int row = 0; row < SIZE; row++) {
            List<T> cells = new ArrayList<>(SIZE);
            for (int column = 0; column < SIZE; column++) {
                cells.add(lookup.apply(centerX + column - CENTER, centerZ + row - CENTER));
            }
            rows.add(List.copyOf(cells));
        }
        return List.copyOf(rows);
    }

    // All glyphs in this alphabet have the same six-pixel advance in the vanilla default font.
    // Reserve S, W and + for special territory and the viewer. No narrow I or lowercase i/l.
    private static final String SYMBOLS = "ABCDEFGHJKLMNOPQRTUVXYZ0123456789";
    public static final int SYMBOL_COUNT = SYMBOLS.length();
    public static String symbol(int index) {
        if (index < 0 || index >= SYMBOL_COUNT) throw new IllegalArgumentException("Invalid symbol index");
        return String.valueOf(SYMBOLS.charAt(index));
    }
}
