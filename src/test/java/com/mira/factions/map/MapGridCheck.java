package com.mira.factions.map;

import java.util.HashSet;

public final class MapGridCheck {
    public static void main(String[] args) {
        for (int centerX : new int[]{-100,-1,0,1,100}) {
            for (int centerZ : new int[]{-100,-1,0,1,100}) {
                var rows = MapGrid.cells(centerX, centerZ, (x,z) -> x + ":" + z);
                if (rows.size() != 30 || rows.stream().anyMatch(row -> row.size() != 30)) throw new AssertionError("Grid size");
                if (!rows.get(15).get(15).equals(centerX + ":" + centerZ)) throw new AssertionError("Player position");
                if (!rows.get(0).get(0).equals((centerX-15) + ":" + (centerZ-15))) throw new AssertionError("Northwest");
                if (!rows.get(29).get(29).equals((centerX+14) + ":" + (centerZ+14))) throw new AssertionError("Southeast");
                var unique = new HashSet<String>();
                rows.forEach(unique::addAll);
                if (unique.size() != 900) throw new AssertionError("Duplicate chunks");
            }
        }
        var glyphs = new HashSet<String>();
        for (int i = 0; i < MapGrid.SYMBOL_COUNT; i++) {
            String symbol = MapGrid.symbol(i);
            if (symbol.length() != 1 || !glyphs.add(symbol) || "SW+-".contains(symbol)) throw new AssertionError("Invalid symbol");
        }
        System.out.println("Map grid checks passed: 25 origins, 900 unique cells each, reserved glyphs.");
    }
}
