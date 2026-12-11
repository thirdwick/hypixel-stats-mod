package com.thirdwick.hypixelatlas.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PlayerStats {
    private static final int MAX_NETWORK_LEVEL = 250;

    private final String uuid;
    private final String name;
    private final String networkExperience;
    private final String achievementPoints;
    private final String karma;
    private final String rank;
    private final String firstLogin;
    private final String lastLogin;
    private final String networkLevel;
    private final double networkLevelProgress;
    private final String bestDuelsWinstreak;
    private final List<StatLine> generalStats;
    private final List<StatLine> statLines;
    private final List<DuelsModeStats> duelsModeStats;

    public PlayerStats(String uuid, String name, String networkExperience, String achievementPoints, String karma,
            String rank, String firstLogin, String lastLogin, String networkLevel, double networkLevelProgress,
            String bestDuelsWinstreak, List<StatLine> generalStats, List<StatLine> statLines,
            List<DuelsModeStats> duelsModeStats) {
        this.uuid = uuid;
        this.name = name;
        this.networkExperience = networkExperience;
        this.achievementPoints = achievementPoints;
        this.karma = karma;
        this.rank = rank;
        this.firstLogin = firstLogin;
        this.lastLogin = lastLogin;
        this.networkLevel = networkLevel;
        this.networkLevelProgress = networkLevelProgress;
        this.bestDuelsWinstreak = bestDuelsWinstreak;
        this.generalStats = Collections.unmodifiableList(new ArrayList<StatLine>(generalStats));
        this.statLines = Collections.unmodifiableList(new ArrayList<StatLine>(statLines));
        this.duelsModeStats = Collections.unmodifiableList(new ArrayList<DuelsModeStats>(duelsModeStats));
    }

    public String getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public String getNetworkExperience() {
        return networkExperience;
    }

    public String getAchievementPoints() {
        return achievementPoints;
    }

    public String getKarma() {
        return karma;
    }

    public String getRank() {
        return rank;
    }

    public String getFirstLogin() {
        return firstLogin;
    }

    public String getLastLogin() {
        return lastLogin;
    }

    public String getNetworkLevel() {
        return networkLevel;
    }

    public double getNetworkLevelProgress() {
        return networkLevelProgress;
    }

    public String getBestDuelsWinstreak() {
        return bestDuelsWinstreak;
    }

    public List<StatLine> getGeneralStats() {
        return generalStats;
    }

    public List<StatLine> getStatLines() {
        return statLines;
    }

    public List<DuelsModeStats> getDuelsModeStats() {
        return duelsModeStats;
    }

    public static PlayerStats fromApiPlayer(JsonObject player) {
        String uuid = string(player, "uuid", "");
        String name = string(player, "displayname", "Unknown");
        long networkExperienceValue = longValue(player, "networkExp");
        String networkExperience = formatNumber(networkExperienceValue);
        String achievements = number(player, "achievementPoints");
        String karma = number(player, "karma");
        String rank = rank(player);
        String firstLogin = date(player, "firstLogin");
        String lastLogin = date(player, "lastLogin");
        int level = 1;
        long levelRemainder = Math.max(0L, networkExperienceValue);
        long xpToNextLevel = 10000L;
        while (level < MAX_NETWORK_LEVEL && levelRemainder >= xpToNextLevel) {
            levelRemainder -= xpToNextLevel;
            level++;
            xpToNextLevel += 2500L;
        }
        double levelProgress = level >= MAX_NETWORK_LEVEL ? 1.0D : levelRemainder / (double) xpToNextLevel;
        String networkLevel = level >= MAX_NETWORK_LEVEL ? String.valueOf(MAX_NETWORK_LEVEL)
                : String.format(Locale.US, "%.2f", level + levelProgress);
        JsonObject stats = object(player, "stats");
        JsonObject duels = stats == null ? null : object(stats, "Duels");
        String bestDuelsWinstreak = duels == null ? "0" : number(duels, "best_overall_winstreak");
        List<DuelsModeStats> duelsModeStats = duels == null ? new ArrayList<DuelsModeStats>()
                : parseDuelsModeStats(duels);
        if (duelsModeStats.isEmpty()) {
            duelsModeStats.add(new DuelsModeStats("Overall", 0L, 0L, 0L, 0L));
        }

        List<StatLine> generalStats = new ArrayList<StatLine>();
        add(generalStats, "General", "Rank", rank);
        add(generalStats, "General", "Network Level", networkLevel);
        add(generalStats, "General", "Network XP", networkExperience);
        add(generalStats, "General", "Achievement Points", achievements);
        add(generalStats, "General", "Karma", karma);
        add(generalStats, "General", "First Login", firstLogin);
        add(generalStats, "General", "Last Login", lastLogin);
        add(generalStats, "General", "Online Status", onlineStatus(player));
        add(generalStats, "General", "UUID", uuid.isEmpty() ? "Unknown" : uuid);
        addOptional(generalStats, "Coin Multiplier", player, "coinMultiplier", "coin_multiplier");
        addOptional(generalStats, "Quests Completed", player, "totalQuests", "questsCompleted", "total_quests");
        addOptional(generalStats, "Challenges Completed", player, "totalChallenges", "challengesCompleted",
                "total_challenges");
        addOptional(generalStats, "Gifts Sent", player, "giftsGiven", "giftsSent");
        addOptional(generalStats, "Gifts Received", player, "giftsReceived");
        addOptional(generalStats, "Ranks Gifted", player, "ranksGiven", "ranksGifted");
        addOptional(generalStats, "Times Voted", player, "votes", "timesVoted");
        addOptional(generalStats, "Current Daily Streak", player, "dailyStreak", "currentDailyStreak");
        addOptional(generalStats, "Best Daily Streak", player, "bestDailyStreak");

        List<StatLine> lines = new ArrayList<StatLine>();
        if (stats != null) {
            appendBedWars(lines, object(stats, "Bedwars"));
            appendSkyWars(lines, object(stats, "SkyWars"));
            appendDuels(lines, duels);
            for (Map.Entry<String, JsonElement> entry : stats.entrySet()) {
                if (!"Bedwars".equals(entry.getKey()) && !"SkyWars".equals(entry.getKey())
                        && !"Duels".equals(entry.getKey()) && entry.getValue().isJsonObject()) {
                    appendRawStats(lines, modeName(entry.getKey()), entry.getValue().getAsJsonObject());
                }
            }
        }
        return new PlayerStats(uuid, name, networkExperience, achievements, karma, rank, firstLogin, lastLogin,
                networkLevel, levelProgress, bestDuelsWinstreak, generalStats, lines, duelsModeStats);
    }

    private static List<DuelsModeStats> parseDuelsModeStats(JsonObject duels) {
        Map<String, MutableDuelsModeStats> modes = new java.util.LinkedHashMap<String, MutableDuelsModeStats>();
        MutableDuelsModeStats overall = new MutableDuelsModeStats("Overall");
        overall.wins = longValue(duels, "wins");
        overall.losses = longValue(duels, "losses");
        overall.kills = longValue(duels, "kills");
        overall.deaths = longValue(duels, "deaths");

        for (Map.Entry<String, JsonElement> entry : duels.entrySet()) {
            String key = entry.getKey();
            if (entry.getValue() == null || !entry.getValue().isJsonPrimitive()) {
                continue;
            }
            String metric = null;
            String suffix = null;
            if (key.endsWith("_wins")) {
                metric = "wins";
                suffix = "_wins";
            } else if (key.endsWith("_losses")) {
                metric = "losses";
                suffix = "_losses";
            } else if (key.endsWith("_kills")) {
                metric = "kills";
                suffix = "_kills";
            } else if (key.endsWith("_deaths")) {
                metric = "deaths";
                suffix = "_deaths";
            }
            if (suffix == null) {
                continue;
            }
            String prefix = key.substring(0, key.length() - suffix.length());
            MutableDuelsModeStats mode = modes.get(prefix);
            if (mode == null) {
                mode = new MutableDuelsModeStats(duelsModeName(prefix));
                modes.put(prefix, mode);
            }
            long value = longValue(duels, key);
            if ("wins".equals(metric)) {
                mode.wins = value;
                mode.hasWinLossStats = true;
            } else if ("losses".equals(metric)) {
                mode.losses = value;
                mode.hasWinLossStats = true;
            } else if ("kills".equals(metric)) {
                mode.kills = value;
            } else if ("deaths".equals(metric)) {
                mode.deaths = value;
            }
        }

        List<DuelsModeStats> result = new ArrayList<DuelsModeStats>();
        result.add(overall.build());
        for (MutableDuelsModeStats mode : modes.values()) {
            if (mode.hasWinLossStats) {
                result.add(mode.build());
            }
        }
        return result;
    }

    private static String duelsModeName(String prefix) {
        if ("parkour_eight".equals(prefix)) {
            return "Parkour";
        }
        String label = humanize(prefix).replace("Uhc", "UHC").replace("Sw", "SkyWars").replace("Skywars", "SkyWars")
                .replace("Mw", "MegaWalls").replace("Op", "OP").replace("Bowspleef", "BowSpleef");
        if (label.endsWith(" Duel")) {
            return label.substring(0, label.length() - 5) + " 1v1";
        }
        if (label.endsWith(" Doubles")) {
            return label.substring(0, label.length() - 8) + " 2v2";
        }
        if (label.endsWith(" Threes")) {
            return label.substring(0, label.length() - 7) + " 3v3";
        }
        if (label.endsWith(" Four")) {
            return label.substring(0, label.length() - 5) + " 4v4";
        }
        return label;
    }

    public static final class DuelsModeStats {
        private final String name;
        private final long wins;
        private final long losses;
        private final long kills;
        private final long deaths;

        private DuelsModeStats(String name, long wins, long losses, long kills, long deaths) {
            this.name = name;
            this.wins = wins;
            this.losses = losses;
            this.kills = kills;
            this.deaths = deaths;
        }

        public String getName() {
            return name;
        }

        public long getWins() {
            return wins;
        }

        public long getLosses() {
            return losses;
        }

        public long getKills() {
            return kills;
        }

        public long getDeaths() {
            return deaths;
        }

        public long getGamesPlayed() {
            return wins + losses;
        }

        public boolean hasActivity() {
            return wins > 0L || losses > 0L || kills > 0L || deaths > 0L;
        }

        public String getWinLossRatio() {
            return formatRatio(wins, losses);
        }

        public String getKillDeathRatio() {
            return formatRatio(kills, deaths);
        }

        public String getChatSummary() {
            return formatNumber(wins) + " W / " + formatNumber(losses) + " L | W/L " + getWinLossRatio() + " | K/D "
                    + getKillDeathRatio();
        }
    }

    private static final class MutableDuelsModeStats {
        private final String name;
        private long wins;
        private long losses;
        private long kills;
        private long deaths;
        private boolean hasWinLossStats;

        private MutableDuelsModeStats(String name) {
            this.name = name;
        }

        private DuelsModeStats build() {
            return new DuelsModeStats(name, wins, losses, kills, deaths);
        }
    }

    private static String formatRatio(long numerator, long denominator) {
        double ratio = denominator == 0L ? numerator == 0L ? 0.0D : Double.NaN : numerator / (double) denominator;
        return Double.isNaN(ratio) ? "N/A" : String.format(Locale.US, "%.3f", ratio);
    }

    private static void appendBedWars(List<StatLine> lines, JsonObject mode) {
        if (mode == null) {
            return;
        }
        appendRawStats(lines, "BedWars", mode);
        addRatio(lines, "BedWars", "Final K/D Ratio", mode, "final_kills_bedwars", "final_deaths_bedwars");
        addRatio(lines, "BedWars", "W/L Ratio", mode, "wins_bedwars", "losses_bedwars");
        addRatio(lines, "BedWars", "Final Kills / Win", mode, "final_kills_bedwars", "wins_bedwars");
        addRatio(lines, "BedWars", "Final Kills / Game", mode, "final_kills_bedwars", "games_played_bedwars");
        addRatio(lines, "BedWars", "XP / Win", mode, "experience", "wins_bedwars");
        addRatio(lines, "BedWars", "XP / Game", mode, "experience", "games_played_bedwars");
        addRatio(lines, "BedWars", "Beds / Win", mode, "beds_broken_bedwars", "wins_bedwars");
        addRatio(lines, "BedWars", "Beds / Game", mode, "beds_broken_bedwars", "games_played_bedwars");
        addRatio(lines, "BedWars", "Beds Broken / Lost", mode, "beds_broken_bedwars", "beds_lost_bedwars");
    }

    private static void appendSkyWars(List<StatLine> lines, JsonObject mode) {
        if (mode == null) {
            return;
        }
        appendRawStats(lines, "SkyWars", mode);
        addRatio(lines, "SkyWars", "W/L Ratio", mode, "wins", "losses");
        addRatio(lines, "SkyWars", "K/D Ratio", mode, "kills", "deaths");
        addRatio(lines, "SkyWars", "Kills / Win", mode, "kills", "wins");
        addRatio(lines, "SkyWars", "Kills / Game", mode, "kills", "games");
        addRatio(lines, "SkyWars", "Arrows Hit / Miss", mode, "arrows_hit", "arrows_missed");
    }

    private static void appendDuels(List<StatLine> lines, JsonObject mode) {
        if (mode == null) {
            return;
        }
        appendRawStats(lines, "Duels", mode);
        addRatio(lines, "Duels", "W/L Ratio", mode, "wins", "losses");
        addRatio(lines, "Duels", "K/D Ratio", mode, "kills", "deaths");
        addRatio(lines, "Duels", "Melee Hits / Swings", mode, "melee_hits", "melee_swings");
        addRatio(lines, "Duels", "Damage / Health Regenerated", mode, "damage_dealt", "health_regenerated");
    }

    private static void appendRawStats(List<StatLine> lines, String category, JsonObject mode) {
        for (Map.Entry<String, JsonElement> entry : mode.entrySet()) {
            JsonElement value = entry.getValue();
            if (value == null || !value.isJsonPrimitive()) {
                continue;
            }
            if (!value.getAsJsonPrimitive().isNumber()
                    && (!value.getAsJsonPrimitive().isString() || !isNumericString(value.getAsString()))) {
                continue;
            }
            String label = humanize(entry.getKey());
            if (label.length() > 0) {
                add(lines, category, label, formatValue(value));
            }
        }
    }

    private static boolean isNumericString(String value) {
        return value != null && value.matches("-?\\d+(\\.\\d+)?");
    }

    private static void addRatio(List<StatLine> lines, String category, String label, JsonObject values,
            String numeratorKey, String denominatorKey) {
        if (values.has(numeratorKey) && values.has(denominatorKey)) {
            double numerator = doubleValue(values, numeratorKey);
            double denominator = doubleValue(values, denominatorKey);
            String value = denominator == 0.0D ? (numerator == 0.0D ? "0.00" : "N/A")
                    : String.format(Locale.US, "%.3f", numerator / denominator);
            add(lines, category, label, value);
        }
    }

    private static void addOptional(List<StatLine> lines, String label, JsonObject object, String... keys) {
        for (String key : keys) {
            JsonElement value = object.get(key);
            if (value != null && value.isJsonPrimitive()) {
                String formatted = formatValue(value);
                if ("Coin Multiplier".equals(label)) {
                    formatted += "x";
                }
                add(lines, "General", label, formatted);
                return;
            }
        }
    }

    private static void add(List<StatLine> lines, String category, String label, String value) {
        lines.add(new StatLine(category, label, value));
    }

    private static String onlineStatus(JsonObject player) {
        long lastLogin = longValue(player, "lastLogin");
        long lastLogout = longValue(player, "lastLogout");
        if (lastLogin <= 0L) {
            return "Unknown";
        }
        return lastLogout <= 0L || lastLogin > lastLogout ? "Online" : "Offline";
    }

    private static String rank(JsonObject player) {
        String rank = string(player, "rank", "NORMAL");
        if ("NORMAL".equalsIgnoreCase(rank) || "NONE".equalsIgnoreCase(rank) || rank.trim().isEmpty()) {
            String monthlyRank = string(player, "monthlyPackageRank", "");
            if ("SUPERSTAR".equalsIgnoreCase(monthlyRank)) {
                return "MVP++";
            }
            rank = string(player, "newPackageRank", string(player, "packageRank", "Default"));
        }
        if ("MVP_PLUS".equalsIgnoreCase(rank)) {
            return "MVP+";
        }
        if ("SUPERSTAR".equalsIgnoreCase(rank)) {
            return "MVP++";
        }
        if ("VIP_PLUS".equalsIgnoreCase(rank)) {
            return "VIP+";
        }
        if ("NONE".equalsIgnoreCase(rank)) {
            return "Default";
        }
        return rank.replace('_', ' ');
    }

    private static String modeName(String mode) {
        if ("MurderMystery".equals(mode)) {
            return "Murder Mystery";
        }
        if ("BuildBattle".equals(mode)) {
            return "Build Battle";
        }
        if ("SurvivalGames".equals(mode)) {
            return "Survival Games";
        }
        if ("TrueCombat".equals(mode)) {
            return "Crazy Walls";
        }
        if ("TNTGames".equals(mode)) {
            return "TNT Games";
        }
        return mode.replaceAll("([a-z])([A-Z])", "$1 $2");
    }

    private static String humanize(String key) {
        String label = key.replaceAll("_(bedwars|skywars|duels)$", "").replaceAll("([a-z])([A-Z])", "$1 $2")
                .replace('_', ' ').trim();
        if (label.length() == 0) {
            return label;
        }
        StringBuilder result = new StringBuilder();
        for (String word : label.split("\\s+")) {
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(word.substring(0, 1).toUpperCase(Locale.US));
            if (word.length() > 1) {
                result.append(word.substring(1));
            }
        }
        return result.toString();
    }

    private static String formatValue(JsonElement element) {
        if (!element.isJsonPrimitive()) {
            return "";
        }
        if (element.getAsJsonPrimitive().isNumber()) {
            try {
                BigDecimal value = new BigDecimal(element.getAsString());
                if (value.stripTrailingZeros().scale() <= 0) {
                    return NumberFormat.getIntegerInstance(Locale.US).format(value.longValue());
                }
                return value.stripTrailingZeros().toPlainString();
            } catch (NumberFormatException ignored) {
                return element.getAsString();
            }
        }
        if (element.getAsJsonPrimitive().isBoolean()) {
            return element.getAsBoolean() ? "Yes" : "No";
        }
        return element.getAsString().replace('_', ' ');
    }

    private static String number(JsonObject object, String key) {
        return formatNumber(longValue(object, key));
    }

    private static long longValue(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return 0L;
        }
        try {
            return element.getAsLong();
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static double doubleValue(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || element.isJsonNull()) {
            return 0.0D;
        }
        try {
            return element.getAsDouble();
        } catch (NumberFormatException ignored) {
            return 0.0D;
        }
    }

    private static String formatNumber(long value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }

    private static String string(JsonObject object, String key, String fallback) {
        JsonElement element = object.get(key);
        return element == null || element.isJsonNull() ? fallback : element.getAsString();
    }

    private static String date(JsonObject player, String key) {
        JsonElement element = player.get(key);
        if (element == null || element.isJsonNull()) {
            return "Unknown";
        }
        try {
            long timestamp = element.getAsLong();
            return timestamp > 0L ? new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(timestamp))
                    : "Unknown";
        } catch (NumberFormatException ignored) {
            return "Unknown";
        }
    }

    private static JsonObject object(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element == null || !element.isJsonObject() ? null : element.getAsJsonObject();
    }
}
