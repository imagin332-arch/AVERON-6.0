package com.averon.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Текстовая настройка. В меню редактируется кликом по строке (Enter / Esc — завершить). */
public class StringSetting extends Setting<String> {
    public final int maxLen;

    public StringSetting(String name, String def, int maxLen) {
        super(name, def);
        this.maxLen = maxLen;
    }

    public void set(String v) {
        if (v == null) v = "";
        value = v.length() > maxLen ? v.substring(0, maxLen) : v;
    }

    @Override
    public JsonElement save() {
        return new JsonPrimitive(value);
    }

    @Override
    public void load(JsonElement e) {
        if (e != null && e.isJsonPrimitive()) set(e.getAsString());
    }
}
