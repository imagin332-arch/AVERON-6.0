package com.averon.config;

import com.averon.core.Module;
import com.averon.core.ModuleManager;
import com.averon.gui.HudLayout;
import com.averon.gui.Theme;
import com.averon.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Конфигурация. Главный файл: .minecraft/config/averon.json (автозагрузка/автосохранение).
 * Именованные конфиги: .minecraft/config/averon/NAME.json (вкладка Configs).
 * Формат старых версий читается без изменений.
 */
public final class Config {
    private Config() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson COMPACT = new Gson();

    private static Path mainFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("averon.json");
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("averon");
    }

    // ---------------------------------------------------------------- сборка / разбор JSON
    public static JsonObject toJson(ModuleManager mm) {
        JsonObject root = new JsonObject();
        root.addProperty("__theme", Theme.mode);
        root.add("__hud", HudLayout.save());
        root.add("__client", ClientSettings.save());
        for (Module m : mm.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("key", m.getKey());
            o.addProperty("favorite", m.isFavorite());
            if (m.persistEnabled()) o.addProperty("enabled", m.isEnabled());
            JsonObject s = new JsonObject();
            for (Setting<?> setting : m.settings()) s.add(setting.name, setting.save());
            o.add("settings", s);
            root.add(m.name, o);
        }
        return root;
    }

    public static void fromJson(ModuleManager mm, JsonObject root) {
        if (root.has("__theme")) Theme.apply(root.get("__theme").getAsInt());
        if (root.has("__client") && root.get("__client").isJsonObject()) {
            ClientSettings.load(root.getAsJsonObject("__client"));
        }
        for (Module m : mm.all()) {
            if (!root.has(m.name) || !root.get(m.name).isJsonObject()) continue;
            JsonObject o = root.getAsJsonObject(m.name);
            if (o.has("key")) m.setKey(o.get("key").getAsInt());
            if (o.has("favorite")) m.setFavorite(o.get("favorite").getAsBoolean());
            if (m.persistEnabled() && o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
            if (o.has("settings") && o.get("settings").isJsonObject()) {
                JsonObject s = o.getAsJsonObject("settings");
                for (Setting<?> setting : m.settings()) {
                    if (s.has(setting.name)) setting.load(s.get(setting.name));
                }
            }
        }
        // раскладки HUD применяем после модулей (элементы уже зарегистрированы)
        if (root.has("__hud") && root.get("__hud").isJsonObject()) HudLayout.load(root.getAsJsonObject("__hud"));
    }

    // ---------------------------------------------------------------- главный файл
    public static void save(ModuleManager mm) {
        try {
            Files.writeString(mainFile(), GSON.toJson(toJson(mm)));
        } catch (Exception e) {
            System.err.println("[AVERON] Config save failed: " + e);
        }
    }

    public static void load(ModuleManager mm) {
        Path p = mainFile();
        if (!Files.exists(p)) return;
        try {
            fromJson(mm, JsonParser.parseString(Files.readString(p)).getAsJsonObject());
        } catch (Exception e) {
            System.err.println("[AVERON] Config load failed: " + e);
        }
    }

    // ---------------------------------------------------------------- именованные конфиги
    /** Оставляет только буквы, цифры, пробел, _ и -. */
    public static String clean(String name) {
        String n = name == null ? "" : name.replaceAll("[^\\p{L}\\p{N}_\\- ]", "").trim();
        if (n.length() > 32) n = n.substring(0, 32).trim();
        return n;
    }

    private static Path named(String name) {
        return dir().resolve(clean(name) + ".json");
    }

    public static boolean saveNamed(ModuleManager mm, String name) {
        if (clean(name).isEmpty()) return false;
        try {
            Files.createDirectories(dir());
            Files.writeString(named(name), GSON.toJson(toJson(mm)));
            return true;
        } catch (Exception e) {
            System.err.println("[AVERON] Save config failed: " + e);
            return false;
        }
    }

    public static boolean loadNamed(ModuleManager mm, String name) {
        try {
            Path p = named(name);
            if (!Files.exists(p)) return false;
            fromJson(mm, JsonParser.parseString(Files.readString(p)).getAsJsonObject());
            save(mm);
            return true;
        } catch (Exception e) {
            System.err.println("[AVERON] Load config failed: " + e);
            return false;
        }
    }

    public static boolean delete(String name) {
        try {
            return Files.deleteIfExists(named(name));
        } catch (Exception e) {
            return false;
        }
    }

    public static List<String> list() {
        List<String> out = new ArrayList<>();
        Path d = dir();
        if (!Files.isDirectory(d)) return out;
        try (Stream<Path> s = Files.list(d)) {
            s.forEach(p -> {
                String f = p.getFileName().toString();
                if (f.endsWith(".json")) out.add(f.substring(0, f.length() - 5));
            });
        } catch (Exception ignored) {
            // пустой список
        }
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    // ---------------------------------------------------------------- импорт / экспорт через буфер обмена
    public static boolean exportToClipboard(ModuleManager mm) {
        try {
            long win = Minecraft.getInstance().getWindow().handle();
            GLFW.glfwSetClipboardString(win, COMPACT.toJson(toJson(mm)));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean importFromClipboard(ModuleManager mm) {
        try {
            long win = Minecraft.getInstance().getWindow().handle();
            String s = GLFW.glfwGetClipboardString(win);
            if (s == null || s.isBlank()) return false;
            fromJson(mm, JsonParser.parseString(s).getAsJsonObject());
            save(mm);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- сброс
    /** Сбрасывает настройки всех модулей к значениям по умолчанию (бинды и избранное не трогает). */
    public static void resetAll(ModuleManager mm) {
        for (Module m : mm.all()) {
            for (Setting<?> s : m.settings()) s.reset();
        }
        save(mm);
    }
}
