package com.averon.core;

/**
 * Вкладки меню.
 * NORMAL  — обычная категория модулей (показывается, если в ней есть модули);
 * VIRTUAL — список модулей, собранный на лету (Favorites, Recent);
 * PAGE    — страница из строк-действий (Binds, Configs, Settings).
 */
public enum Category {
    FAVORITES("Favorites", Kind.VIRTUAL),
    RECENT("Recent", Kind.VIRTUAL),
    COMBAT("Combat", Kind.NORMAL),
    MOVEMENT("Movement", Kind.NORMAL),
    PLAYER("Player", Kind.NORMAL),
    RENDER("Render", Kind.NORMAL),
    HUD("HUD", Kind.NORMAL),
    INTERFACE("Interface", Kind.NORMAL),
    WORLD("World", Kind.NORMAL),
    AUCTION("Auction", Kind.NORMAL),
    MISC("Misc", Kind.NORMAL),
    BINDS("Binds", Kind.PAGE),
    CONFIGS("Configs", Kind.PAGE),
    SETTINGS("Settings", Kind.PAGE);

    public enum Kind { NORMAL, VIRTUAL, PAGE }

    public final String title;
    public final Kind kind;

    Category(String title, Kind kind) {
        this.title = title;
        this.kind = kind;
    }
}
