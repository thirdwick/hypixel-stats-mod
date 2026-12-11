package com.thirdwick.hypixelatlas.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.thirdwick.hypixelatlas.HypixelAtlas;
import com.thirdwick.hypixelatlas.config.HypixelAtlasConfig;
import com.thirdwick.hypixelatlas.data.PlayerStats;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraft.client.Minecraft;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HypixelApiClient {
    private static final Logger LOGGER = LogManager.getLogger("HypixelAtlas");
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "HypixelAtlas-API");
        thread.setDaemon(true);
        return thread;
    });

    public interface Callback {
        void onSuccess(PlayerStats stats, boolean fromCache, String cacheWarning);

        void onFailure(String message);
    }

    public void lookup(final String playerName, final Callback callback) {
        lookup(playerName, false, callback);
    }

    public void lookup(final String playerName, final boolean forceRefresh, final Callback callback) {
        if (playerName == null || !playerName.matches("[A-Za-z0-9_]{1,16}")) {
            callback.onFailure("Enter a valid Minecraft player name.");
            return;
        }
        String cacheWarning = null;
        if (!forceRefresh) {
            try {
                final PlayerStats cached = HypixelAtlas.playerStore.getCachedPlayer(playerName);
                if (cached != null) {
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(cached, true, null);
                        }
                    });
                    return;
                }
            } catch (IllegalStateException e) {
                LOGGER.error("Could not read the cached profile for {}", playerName, e);
                cacheWarning = "The saved profile was unreadable and will be refreshed.";
            }
        }
        final String cacheReadWarning = cacheWarning;

        final String key = HypixelAtlasConfig.apiKey == null ? "" : HypixelAtlasConfig.apiKey.trim();
        if (key.isEmpty()) {
            String prefix = cacheReadWarning == null ? "" : cacheReadWarning + " ";
            callback.onFailure(prefix + "Set your Hypixel API key in OneConfig before searching.");
            return;
        }

        executor.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    final LookupResult result = requestPlayer(playerName, key);
                    String cacheSaveWarning = null;
                    try {
                        HypixelAtlas.playerStore.cacheProfile(result.stats.getName(), result.profileJson);
                    } catch (IllegalStateException e) {
                        LOGGER.error("Could not save the Hypixel profile cache for {}", result.stats.getName(), e);
                        cacheSaveWarning = "Profile loaded, but its local cache could not be saved.";
                    } catch (IllegalArgumentException e) {
                        LOGGER.error("Could not cache the Hypixel profile for {}", result.stats.getName(), e);
                        cacheSaveWarning = "Profile loaded, but its local cache could not be saved.";
                    }
                    final String warning = appendWarning(cacheReadWarning, cacheSaveWarning);
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(result.stats, false, warning);
                        }
                    });
                } catch (final LookupException e) {
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        @Override
                        public void run() {
                            callback.onFailure(e.getMessage());
                        }
                    });
                }

            }
        });
    }

    private static String appendWarning(String first, String second) {
        if (first == null) {
            return second;
        }
        return second == null ? first : first + " " + second;
    }

    private LookupResult requestPlayer(String playerName, String key) throws LookupException {
        JsonObject profile = getJson("https://api.mojang.com/users/profiles/minecraft/" + playerName,
                "Mojang profile service");
        if (profile == null || !profile.has("id") || profile.get("id").isJsonNull()) {
            throw new LookupException("No Minecraft profile was found for " + playerName + ".");
        }
        String uuid = profile.get("id").getAsString();
        JsonObject response = getJson("https://api.hypixel.net/v2/player?key=" + encode(key) + "&uuid=" + encode(uuid),
                "Hypixel API");
        if (response == null) {
            throw new LookupException("No Hypixel profile was found for " + playerName + ".");
        }
        if (!response.has("success") || !response.get("success").getAsBoolean()) {
            String cause = response.has("cause") ? response.get("cause").getAsString() : "Request was rejected.";
            throw new LookupException("Hypixel API: " + cause);
        }
        if (!response.has("player") || response.get("player").isJsonNull()) {
            throw new LookupException("No Hypixel profile was found for " + playerName + ".");
        }
        JsonObject player = response.getAsJsonObject("player");
        return new LookupResult(PlayerStats.fromApiPlayer(player), player.toString());
    }

    private static final class LookupResult {
        private final PlayerStats stats;
        private final String profileJson;

        private LookupResult(PlayerStats stats, String profileJson) {
            this.stats = stats;
            this.profileJson = profileJson;
        }
    }

    private JsonObject getJson(String address, String service) throws LookupException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "HypixelAtlas/1.0");

            int responseCode = connection.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND || responseCode == 204) {
                return null;
            }
            if (responseCode < 200 || responseCode >= 300) {
                throw new LookupException(service + " returned HTTP " + responseCode + ".");
            }
            InputStream responseStream = responseCode >= 200 && responseCode < 300 ? connection.getInputStream()
                    : connection.getErrorStream();
            if (responseStream == null) {
                throw new LookupException(service + " returned an empty response.");
            }
            JsonElement parsed = new JsonParser().parse(readFully(responseStream));
            if (!parsed.isJsonObject()) {
                throw new LookupException(service + " returned an unreadable response.");
            }
            return parsed.getAsJsonObject();
        } catch (IOException e) {
            throw new LookupException("Could not reach " + service + ". Check your connection and try again.");
        } catch (JsonParseException e) {
            throw new LookupException(service + " returned an unreadable response. Please try again later.");
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String encode(String value) throws LookupException {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (IOException e) {
            throw new LookupException("Could not prepare the API request.");
        }
    }

    private static String readFully(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        }
    }

    private static class LookupException extends Exception {
        private LookupException(String message) {
            super(message);
        }
    }
}
