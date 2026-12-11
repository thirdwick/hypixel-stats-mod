package com.thirdwick.hypixelatlas.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.thirdwick.hypixelatlas.config.HypixelAtlasConfig;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PlayerStore {
    private static final Logger LOGGER = LogManager.getLogger("HypixelAtlas");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_CACHED_PROFILES = 50;

    private final File file;
    private final List<String> history = new ArrayList<String>();
    private final List<String> favorites = new ArrayList<String>();
    private final Map<String, String> cachedProfiles = new LinkedHashMap<String, String>();

    public PlayerStore() {
        File configDirectory = new File(Minecraft.getMinecraft().mcDataDir, "config");
        if (!configDirectory.isDirectory() && !configDirectory.mkdirs()) {
            throw new IllegalStateException("Could not create the Minecraft config directory.");
        }
        file = new File(configDirectory, "hypixelatlas-data.json");
        load();
    }

    public synchronized void recordLookup(String playerName) {
        removeIgnoreCase(history, playerName);
        history.add(0, playerName);
        int limit = Math.max(10, Math.min(100, HypixelAtlasConfig.historyLimit));
        while (history.size() > limit) {
            history.remove(history.size() - 1);
        }
        save();
    }

    public synchronized boolean toggleFavorite(String playerName) {
        int index = indexOfIgnoreCase(favorites, playerName);
        if (index >= 0) {
            favorites.remove(index);
            save();
            return false;
        }
        favorites.add(0, playerName);
        save();
        return true;
    }

    public synchronized boolean isFavorite(String playerName) {
        return indexOfIgnoreCase(favorites, playerName) >= 0;
    }

    public synchronized List<String> getHistory() {
        return Collections.unmodifiableList(new ArrayList<String>(history));
    }

    public synchronized List<String> getFavorites() {
        return Collections.unmodifiableList(new ArrayList<String>(favorites));
    }

    public synchronized PlayerStats getCachedPlayer(String playerName) {
        String profileJson = cachedProfiles.get(cacheKey(playerName));
        if (profileJson == null) {
            return null;
        }
        try {
            JsonElement parsed = new JsonParser().parse(profileJson);
            if (!parsed.isJsonObject()) {
                throw new IllegalStateException(
                        "The saved profile for " + playerName + " is unreadable. Use Refresh to fetch it again.");
            }
            return PlayerStats.fromApiPlayer(parsed.getAsJsonObject());
        } catch (JsonParseException e) {
            throw new IllegalStateException(
                    "The saved profile for " + playerName + " is unreadable. Use Refresh to fetch it again.", e);
        }
    }

    public synchronized void cacheProfile(String playerName, String profileJson) {
        if (playerName == null || !playerName.matches("[A-Za-z0-9_]{1,16}")) {
            throw new IllegalArgumentException("Cannot cache a profile without a valid player name.");
        }
        try {
            JsonElement parsed = new JsonParser().parse(profileJson);
            if (!parsed.isJsonObject()) {
                throw new IllegalArgumentException("Cannot cache an unreadable Hypixel profile.");
            }
            JsonObject profile = parsed.getAsJsonObject();
            if (!profile.has("uuid") || !profile.has("displayname")) {
                throw new IllegalArgumentException("Cannot cache an incomplete Hypixel profile.");
            }
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("Cannot cache an unreadable Hypixel profile.", e);
        }

        String key = cacheKey(playerName);
        cachedProfiles.remove(key);
        cachedProfiles.put(key, profileJson);
        while (cachedProfiles.size() > MAX_CACHED_PROFILES) {
            String oldest = cachedProfiles.keySet().iterator().next();
            cachedProfiles.remove(oldest);
        }
        save();
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        try {
            String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            SavedData data = GSON.fromJson(json, SavedData.class);
            if (data == null) {
                throw new IllegalStateException("The saved lookup data file is empty.");
            }
            copyValidNames(data.history, history);
            copyValidNames(data.favorites, favorites);
            copyValidProfiles(data.cachedProfiles, cachedProfiles);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + file.getAbsolutePath(), e);
        } catch (JsonParseException e) {
            throw new IllegalStateException(
                    "The saved lookup data file contains invalid JSON: " + file.getAbsolutePath(), e);
        }
    }

    private void save() {
        SavedData data = new SavedData();
        data.history = new ArrayList<String>(history);
        data.favorites = new ArrayList<String>(favorites);
        data.cachedProfiles = new LinkedHashMap<String, String>(cachedProfiles);
        try {
            Files.write(file.toPath(), GSON.toJson(data).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOGGER.error("Could not save local player data to {}", file.getAbsolutePath(), e);
            throw new IllegalStateException("Could not save local player data.", e);
        }
    }

    private static void copyValidNames(List<String> source, List<String> destination) {
        if (source == null) {
            return;
        }
        for (String name : source) {
            if (name != null && name.matches("[A-Za-z0-9_]{1,16}") && indexOfIgnoreCase(destination, name) < 0) {
                destination.add(name);
            }
        }
    }

    private static void removeIgnoreCase(List<String> names, String name) {
        int index = indexOfIgnoreCase(names, name);
        if (index >= 0) {
            names.remove(index);
        }
    }

    private static int indexOfIgnoreCase(List<String> names, String name) {
        for (int i = 0; i < names.size(); i++) {
            if (names.get(i).equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    private static void copyValidProfiles(Map<String, String> source, Map<String, String> destination) {
        if (source == null) {
            return;
        }
        for (Map.Entry<String, String> entry : source.entrySet()) {
            if (entry.getKey() != null && entry.getKey().matches("[A-Za-z0-9_]{1,16}") && entry.getValue() != null) {
                destination.put(cacheKey(entry.getKey()), entry.getValue());
            }
        }
        while (destination.size() > MAX_CACHED_PROFILES) {
            destination.remove(destination.keySet().iterator().next());
        }
    }

    private static String cacheKey(String playerName) {
        return playerName == null ? "" : playerName.toLowerCase(Locale.ROOT);
    }

    private static class SavedData {
        private List<String> history = new ArrayList<String>();
        private List<String> favorites = new ArrayList<String>();
        private Map<String, String> cachedProfiles = new LinkedHashMap<String, String>();
    }
}
