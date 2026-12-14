package io.github.xeater2003.parcels_questing.client;

import io.github.xeater2003.parcels_questing.compat.JeiLookup;
import net.neoforged.fml.ModList;
import io.github.xeater2003.parcels_questing.net.ContractView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** A contract in a 270 x 192 area: the trader's portrait on the left, the letter and requirements on the right. */
final class ContractPanel {
    private static final int WIDTH = 270;
    private static final int TEXT_X = 80;
    private static final int SHOWN = 10;

    private ContractPanel() {
    }

    /** want is the requirement a row belongs to, or -1; first marks the row that carries its icon. */
    private record Line(FormattedCharSequence text, int want, boolean first) {
    }

    /** The item under the mouse in the last drawn panel, for JEI lookups. */
    private static ItemStack hoveredStack = ItemStack.EMPTY;

    /** R shows the recipe of the hovered requirement or reward, U its uses. */
    static boolean lookup(int key) {
        if (key != 82 && key != 85 || !ModList.get().isLoaded("jei")) return false;
        return JeiLookup.show(hoveredStack, key == 85);
    }

    static void clearHovered() {
        hoveredStack = ItemStack.EMPTY;
    }

    private static int pill(GuiGraphics g, Font font, int x, int y, String text, int color) {
        int width = font.width(text) + 10;
        Gui.round(g, x, y, width, 13, color);
        g.drawString(font, text, x + 5, y + 3, 0xFFFFFFFF, false);
        return x + width + 4;
    }

    private static Component highlighted(String text, String part) {
        int at = part.isEmpty() ? -1 : text.indexOf(part);
        if (at < 0) return Component.literal(text);
        return Component.literal(text.substring(0, at))
                .append(Component.literal(part).withStyle(ChatFormatting.BLUE, ChatFormatting.UNDERLINE))
                .append(text.substring(at + part.length()));
    }

    /** Returns the scroll position, kept within the text. */
    static int draw(GuiGraphics g, Font font, Gui.Theme theme, ContractView view, int x, int y, int scroll, int mouseX, int mouseY) {
        // Portrait card.
        Gui.round(g, x + 6, y + 6, 68, 142, theme.edge());
        g.fill(x + 7, y + 100, x + 73, y + 147, theme.soft());
        Skins.body(g, view.skin(), view.hideBody(), x + 40, y + 14 + VoicePlayer.bob(view.voice()), 4, mouseX, mouseY);
        String cue = VoicePlayer.cue(view.voice());
        boolean cueInText = !cue.isEmpty() && view.description().contains(cue);

        g.drawString(font, view.title().copy().withStyle(ChatFormatting.BOLD), x + TEXT_X, y + 8, Gui.TEXT, false);
        String from = view.trader() + (view.profession().isBlank() ? "" : ", " + view.profession());
        if (font.width(from) > WIDTH - TEXT_X - 6) {
            from = font.plainSubstrByWidth(from, WIDTH - TEXT_X - 6 - font.width("...")) + "...";
        }
        g.drawString(font, from, x + TEXT_X, y + 20, Gui.MUTED, false);
        g.fill(x + TEXT_X, y + 32, x + WIDTH - 6, y + 33, theme.soft());

        List<Line> lines = new ArrayList<>();
        int width = WIDTH - TEXT_X - 14;
        if (!view.friendship().isBlank()) {
            font.split(Component.literal(view.friendship()).withStyle(ChatFormatting.DARK_PURPLE), width)
                    .forEach(l -> lines.add(new Line(l, -1, false)));
        }
        if (!view.note().isBlank()) {
            font.split(Component.literal(view.note()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), width)
                    .forEach(l -> lines.add(new Line(l, -1, false)));
        }
        if (!view.description().isBlank()) {
            font.split(highlighted(view.description(), cueInText ? cue : ""), width).forEach(l -> lines.add(new Line(l, -1, false)));
            lines.add(new Line(FormattedCharSequence.EMPTY, -1, false));
        }
        for (int i = 0; i < view.wants().size(); i++) {
            var parts = font.split(view.wants().get(i), width - 10);
            for (int j = 0; j < parts.size(); j++) lines.add(new Line(parts.get(j), i, j == 0));
        }
        ItemStack wantedHover = ItemStack.EMPTY;
        scroll = Math.clamp(scroll, 0, Math.max(0, lines.size() - SHOWN));
        for (int i = 0; i < Math.min(SHOWN, lines.size()); i++) {
            Line line = lines.get(scroll + i);
            int lineY = y + 38 + i * 11;
            int textX = x + TEXT_X + 4;
            if (line.want() >= 0) {
                g.fill(x + TEXT_X, lineY - 2, x + WIDTH - 6, lineY + 9, theme.soft());
                textX += 10;
                var options = view.icons().get(line.want());
                if (!options.isEmpty()) {
                    ItemStack icon = options.get((int) (System.currentTimeMillis() / 1000 % options.size()));
                    if (line.first()) {
                        g.pose().pushPose();
                        g.pose().translate(x + TEXT_X + 2, lineY - 1, 0);
                        g.pose().scale(0.6f, 0.6f, 1);
                        g.renderItem(icon, 0, 0);
                        g.pose().popPose();
                    }
                    if (mouseX >= x + TEXT_X && mouseX < x + WIDTH - 6 && mouseY >= lineY - 2 && mouseY < lineY + 9) {
                        wantedHover = icon;
                    }
                }
            }
            g.drawString(font, line.text(), textX, lineY, Gui.TEXT, false);
        }
        // A subtitle that isn't a piece of the letter is shown as a caption instead.
        if (!cue.isEmpty() && !cueInText) {
            g.fill(x + TEXT_X, y + 145, x + WIDTH - 6, y + 156, 0xF0252C3D);
            g.drawString(font, font.plainSubstrByWidth(cue, WIDTH - TEXT_X - 14), x + TEXT_X + 4, y + 147, 0xFFFFFFFF, false);
        } else if (lines.size() > SHOWN) g.drawString(font, "scroll for more", x + TEXT_X, y + 148, Gui.MUTED, false);

        int next = pill(g, font, x + TEXT_X, y + 158, "+" + view.xp() + " XP", 0xFF7B5FD6);
        pill(g, font, next, y + 158, "$" + view.money(), 0xFF2E9E5B);
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < view.rewards().size(); i++) {
            ItemStack reward = view.rewards().get(i);
            int rx = x + TEXT_X + 1 + i * 20;
            Gui.slot(g, theme, rx, y + 175);
            g.renderItem(reward, rx, y + 175);
            g.renderItemDecorations(font, reward, rx, y + 175);
            if (mouseX >= rx && mouseX < rx + 16 && mouseY >= y + 175 && mouseY < y + 191) hovered = reward;
        }
        if (hovered.isEmpty()) hovered = wantedHover;
        hoveredStack = hovered;
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
        return scroll;
    }
}
