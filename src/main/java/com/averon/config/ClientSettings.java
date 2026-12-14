package com.averon.config;

import com.google.gson.JsonObject;

/** Общие настройки клиента (страница Settings). Сохраняются в averon.json под ключом __client. */
public final class ClientSettings {
    private ClientSettings() {}

    public static boolean autoSave = true;
    public static boolean notifications = true;

    public static JsonObject save() {
        JsonObject o = new JsonObject();
        o.addProperty("autoSave", autoSave);
        o.addProperty("notifications", notifications);
        return o;
    }

    public static void load(JsonObject o) {
        if (o == null) return;
        if (o.has("autoSave")) autoSave = o.get("autoSave").getAsBoolean();
        if (o.has("notifications")) notifications = o.get("notifications").getAsBoolean();
    }
}
