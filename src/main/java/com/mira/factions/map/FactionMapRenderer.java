package com.mira.factions.map;

import com.mira.factions.model.Faction;
import com.mira.factions.model.TerritoryType;
import com.mira.factions.service.FactionService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.*;

public final class FactionMapRenderer {
    private final FactionService service;
    private static final Key FONT = Key.key("minecraft:default");

    private record Cell(int x, int z, String id, String name, NamedTextColor color) {}
    private record Mark(String symbol, String name, TextColor color) {}

    public FactionMapRenderer(FactionService service) { this.service = service; }

    public List<Component> render(Player viewer) {
        Location position = viewer.getLocation();
        int cx = position.getBlockX() >> 4;
        int cz = position.getBlockZ() >> 4;
        UUID world = position.getWorld().getUID();
        Faction mine = service.of(viewer.getUniqueId());
        List<List<Cell>> grid = MapGrid.cells(cx, cz, (x,z) -> cell(world, x, z, mine));
        Map<String, Mark> marks = new LinkedHashMap<>();
        int next = 0;
        for (List<Cell> row : grid) {
            for (Cell cell : row) {
                if (cell.id().equals("wilderness") || marks.containsKey(cell.id())) continue;
                String symbol = switch (cell.id()) {
                    case "safezone" -> "S";
                    case "warzone" -> "W";
                    default -> MapGrid.symbol(next % MapGrid.SYMBOL_COUNT);
                };
                TextColor markColor = cell.color();
                if (!cell.id().equals("safezone") && !cell.id().equals("warzone")) {
                    int cycle = next / MapGrid.SYMBOL_COUNT;
                    if (cycle > 0) {
                        int rgb = cell.color().value();
                        int red = (rgb >> 16) & 255, green = (rgb >> 8) & 255, blue = rgb & 255;
                        // Unique shades of the relationship color for overflow, without changing cell width.
                        int adjustment = cycle * 3;
                        markColor = TextColor.color(Math.max(0, red - adjustment), Math.max(0, green - adjustment), Math.max(0, blue - adjustment));
                    }
                    next++;
                }
                marks.put(cell.id(), new Mark(symbol, cell.name(), markColor));
            }
        }
        List<Component> result = new ArrayList<>();
        Cell center = grid.get(MapGrid.CENTER).get(MapGrid.CENTER);
        result.add(Component.text("Faction Map ", NamedTextColor.LIGHT_PURPLE)
                .append(Component.text("[" + cx + ", " + cz + "] ", NamedTextColor.GRAY))
                .append(Component.text(center.name(), center.color())));
        for (int row = 0; row < MapGrid.SIZE; row++) {
            TextComponent.Builder line = Component.text();
            for (int column = 0; column < MapGrid.SIZE; column++) {
                Cell cell = grid.get(row).get(column);
                boolean you = row == MapGrid.CENTER && column == MapGrid.CENTER;
                Mark mark = marks.get(cell.id());
                String symbol = you ? "+" : mark == null ? "-" : mark.symbol();
                TextColor color = you ? NamedTextColor.WHITE : mark == null ? cell.color() : mark.color();
                Component hover = Component.text(cell.name(), cell.color())
                        .append(Component.newline())
                        .append(Component.text("Chunk: " + cell.x() + ", " + cell.z(), NamedTextColor.GRAY));
                if (you) hover = Component.text("You", NamedTextColor.WHITE).append(Component.newline()).append(hover);
                line.append(Component.text(symbol, color).font(FONT)
                        .decoration(TextDecoration.BOLD, false)
                        .decoration(TextDecoration.ITALIC, false)
                        .hoverEvent(HoverEvent.showText(hover)));
            }
            result.add(line.build());
        }
        result.add(Component.text("+ You", NamedTextColor.WHITE)
                .append(Component.text("  - Wilderness", NamedTextColor.DARK_GRAY)));
        for (Mark mark : marks.values()) {
            result.add(Component.text(mark.symbol() + " ", mark.color()).append(Component.text(mark.name(), NamedTextColor.WHITE)));
        }
        return List.copyOf(result);
    }

    private Cell cell(UUID world, int x, int z, Faction mine) {
        TerritoryType type = service.territoryType(world, x, z);
        if (type == TerritoryType.SAFEZONE) return new Cell(x,z,"safezone","Safezone",NamedTextColor.GREEN);
        if (type == TerritoryType.WARZONE) return new Cell(x,z,"warzone","Warzone",NamedTextColor.RED);
        Faction owner = service.owner(world, x, z);
        if (owner == null) return new Cell(x,z,"wilderness","Wilderness",NamedTextColor.DARK_GRAY);
        NamedTextColor color = owner == mine ? NamedTextColor.GREEN : switch (service.relation(mine,owner)) {
            case ALLY -> NamedTextColor.LIGHT_PURPLE;
            case ENEMY -> NamedTextColor.RED;
            default -> NamedTextColor.YELLOW;
        };
        return new Cell(x,z,owner.id().toString(),owner.name(),color);
    }

    public void send(Player player) {
        for (Component line : render(player)) player.sendMessage(line);
    }
}
