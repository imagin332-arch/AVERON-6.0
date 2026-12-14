package com.averon.hud;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Разбор цен в контейнере (аукцион), который ИГРОК САМ открыл: читает только описание (lore) предметов,
 * которое и так видно в подсказке. Формат цены сервера подстраивается настройкой Keyword.
 */
public final class AuctionScan {
    private AuctionScan() {}

    public record Listing(String name, int count, double price, double unit, int slot) {}

    private static final Pattern NUM = Pattern.compile("([0-9][0-9 ,.'\\u00a0]*)([kKкКmMмМ]?)");

    /** Ищет в lore строку с ключевым словом и возвращает цену (или -1). */
    public static double priceOf(ItemStack s, String keyword) {
        ItemLore lore = s.get(DataComponents.LORE);
        if (lore == null) return -1;
        for (Component c : lore.lines()) {
            String t = c.getString();
            String low = t.toLowerCase(Locale.ROOT);
            boolean match;
            String after = t;
            if (keyword.equals("Auto")) {
                match = low.contains("цен") || low.contains("price") || low.contains("cost") || t.contains("$");
            } else {
                match = low.contains(keyword.toLowerCase(Locale.ROOT));
            }
            if (!match) continue;
            // число ищем после двоеточия, если оно есть
            int colon = t.indexOf(':');
            if (colon >= 0) after = t.substring(colon + 1);
            double v = parseNumber(after);
            if (v > 0) return v;
        }
        return -1;
    }

    /** "1 234 567", "1,234", "1.5k", "2м" -> число; нет числа -> -1. */
    public static double parseNumber(String s) {
        if (s == null) return -1;
        Matcher m = NUM.matcher(s);
        if (!m.find()) return -1;
        String tok = m.group(1).trim();
        String suf = m.group(2);
        // хвостовые разделители не относятся к числу
        while (!tok.isEmpty() && !Character.isDigit(tok.charAt(tok.length() - 1))) tok = tok.substring(0, tok.length() - 1);
        if (tok.isEmpty()) return -1;
        boolean decimal = tok.matches(".*[.,][0-9]{1,2}$") && (!suf.isEmpty() || tok.matches("[0-9]+[.,][0-9]{1,2}"));
        String digits;
        if (decimal) {
            int i = Math.max(tok.lastIndexOf('.'), tok.lastIndexOf(','));
            digits = tok.substring(0, i).replaceAll("[^0-9]", "") + "." + tok.substring(i + 1);
        } else {
            digits = tok.replaceAll("[^0-9]", "");
        }
        double v;
        try {
            v = Double.parseDouble(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
        if (!suf.isEmpty()) {
            char c = Character.toLowerCase(suf.charAt(0));
            v *= (c == 'k' || c == 'к') ? 1_000.0 : 1_000_000.0;
        }
        return v;
    }

    /** Все лоты верхней части меню (без инвентаря игрока), отсортированные по цене за штуку. */
    public static List<Listing> scan(AbstractContainerMenu menu, String keyword) {
        List<Listing> out = new ArrayList<>();
        int total = menu.slots.size() - 36;
        for (int i = 0; i < total; i++) {
            ItemStack s = menu.slots.get(i).getItem();
            if (s.isEmpty()) continue;
            double price = priceOf(s, keyword);
            if (price <= 0) continue;
            int n = Math.max(1, s.getCount());
            out.add(new Listing(s.getHoverName().getString(), n, price, price / n, i + 1));
        }
        out.sort(Comparator.comparingDouble(Listing::unit));
        return out;
    }

    public static String fmt(double v) {
        if (v >= 1_000_000) return String.format(Locale.ROOT, "%.2fM", v / 1_000_000.0);
        if (v >= 10_000) return String.format(Locale.ROOT, "%.1fk", v / 1_000.0);
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
