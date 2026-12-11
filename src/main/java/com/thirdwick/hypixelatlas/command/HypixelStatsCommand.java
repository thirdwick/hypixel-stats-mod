package com.thirdwick.hypixelatlas.command;

import com.thirdwick.hypixelatlas.HypixelAtlas;
import com.thirdwick.hypixelatlas.api.HypixelApiClient;
import com.thirdwick.hypixelatlas.data.PlayerStats;
import com.thirdwick.hypixelatlas.data.StatLine;
import com.thirdwick.hypixelatlas.gui.StatsLookupScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HypixelStatsCommand extends CommandBase {
    private static final String USAGE = "\u00a77Usage: \u00a7b/hstats <player> [bedwars|bw|skywars|sw|duels]";

    @Override
    public String getCommandName() {
        return "hstats";
    }

    @Override
    public List<String> getCommandAliases() {
        return Collections.singletonList("hypixelstats");
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return USAGE;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            send("\u00a7bHypixel Atlas \u00a77opened. Enter a player name to search.");
            Minecraft.getMinecraft().displayGuiScreen(new StatsLookupScreen());
            return;
        }
        if (args.length > 2 || !args[0].matches("[A-Za-z0-9_]{1,16}")) {
            send(USAGE);
            return;
        }

        final String playerName = args[0];
        final String mode = args.length == 1 ? "general" : normalizeMode(args[1]);
        if (mode == null) {
            send("\u00a7cUnknown mode. Use general, bedwars (bw), skywars (sw), or duels.");
            return;
        }

        send("\u00a78[Atlas] \u00a77Looking up \u00a7f" + playerName + "\u00a77...");
        HypixelAtlas.apiClient.lookup(playerName, new HypixelApiClient.Callback() {
            @Override
            public void onSuccess(PlayerStats stats, boolean fromCache, String cacheWarning) {
                if (fromCache) {
                    send("\u00a78[Atlas] Using saved stats. Open the GUI and press REFRESH for current data.");
                }
                if (cacheWarning != null) {
                    send("\u00a7c[Atlas] " + cacheWarning);
                }
                try {
                    HypixelAtlas.playerStore.recordLookup(stats.getName());
                } catch (IllegalStateException e) {
                    send("\u00a7c[Atlas] Stats loaded, but lookup history could not be saved: " + e.getMessage());
                }
                if ("general".equals(mode)) {
                    showGeneral(stats);
                } else {
                    showMode(stats, mode);
                }
            }

            @Override
            public void onFailure(String message) {
                send("\u00a7c[Atlas] " + message);
            }
        });
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length <= 1) {
            Set<String> playerNames = new LinkedHashSet<String>();
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft.getNetHandler() != null) {
                for (NetworkPlayerInfo info : minecraft.getNetHandler().getPlayerInfoMap()) {
                    if (info != null && info.getGameProfile() != null) {
                        addPlayerName(playerNames, info.getGameProfile().getName());
                    }
                }
            }
            if (HypixelAtlas.playerStore != null) {
                for (String name : HypixelAtlas.playerStore.getHistory()) {
                    addPlayerName(playerNames, name);
                }
                for (String name : HypixelAtlas.playerStore.getFavorites()) {
                    addPlayerName(playerNames, name);
                }
            }
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<String>();
            for (String name : playerNames) {
                if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    matches.add(name);
                }
            }
            return matches;
        }
        if (args.length == 2) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            String[] modes = { "bedwars", "bw", "skywars", "sw", "duels" };
            List<String> matches = new ArrayList<String>();
            for (String mode : modes) {
                if (mode.startsWith(prefix)) {
                    matches.add(mode);
                }
            }
            return matches;
        }
        return Collections.emptyList();
    }

    private void addPlayerName(Set<String> names, String name) {
        if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) {
            return;
        }
        for (String existing : names) {
            if (existing.equalsIgnoreCase(name)) {
                return;
            }
        }
        names.add(name);
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    private void showGeneral(PlayerStats stats) {
        showHeader(stats, "General Profile");
        for (StatLine line : stats.getGeneralStats()) {
            if (!"Rank".equals(line.getLabel())) {
                send("\u00a73" + line.getLabel() + " \u00a78\u00bb \u00a7f" + line.getValue());
            }
        }
        sendModeSuggestions(stats.getName());
        showFooter();
    }

    private void showMode(PlayerStats stats, String mode) {
        String category = "bedwars".equals(mode) ? "BedWars" : "skywars".equals(mode) ? "SkyWars" : "Duels";
        showHeader(stats, category + " Quick Stats");
        if ("BedWars".equals(category)) {
            if (!hasCategoryStats(stats, category)) {
                send("\u00a77No BedWars stats are available for this profile.");
                showFooter();
                return;
            }
            sendPair("Wins", value(stats, category, "Wins"), "W/L", value(stats, category, "W/L Ratio"));
            sendPair("Final Kills", value(stats, category, "Final Kills"), "Final K/D",
                    value(stats, category, "Final K/D Ratio"));
            sendPair("Beds Broken", value(stats, category, "Beds Broken"), "Beds Lost",
                    value(stats, category, "Beds Lost"));
            sendPair("Games Played", value(stats, category, "Games Played"), null, null);
        } else if ("SkyWars".equals(category)) {
            if (!hasCategoryStats(stats, category)) {
                send("\u00a77No SkyWars stats are available for this profile.");
                showFooter();
                return;
            }
            sendPair("Wins", value(stats, category, "Wins"), "W/L", value(stats, category, "W/L Ratio"));
            sendPair("Kills", value(stats, category, "Kills"), "Deaths", value(stats, category, "Deaths"));
            sendPair("K/D", value(stats, category, "K/D Ratio"), "Souls", value(stats, category, "Souls"));
            sendPair("Games", value(stats, category, "Games"), null, null);
        } else {
            List<PlayerStats.DuelsModeStats> modes = new ArrayList<PlayerStats.DuelsModeStats>();
            PlayerStats.DuelsModeStats overall = null;
            for (PlayerStats.DuelsModeStats duelMode : stats.getDuelsModeStats()) {
                if ("Overall".equals(duelMode.getName())) {
                    overall = duelMode;
                } else if (duelMode.hasActivity()) {
                    modes.add(duelMode);
                }
            }
            if (overall != null && overall.hasActivity()) {
                send("\u00a73Overall \u00a78\u00bb \u00a7f" + overall.getChatSummary());
            }
            Collections.sort(modes, new Comparator<PlayerStats.DuelsModeStats>() {
                @Override
                public int compare(PlayerStats.DuelsModeStats first, PlayerStats.DuelsModeStats second) {
                    if (first.getGamesPlayed() != second.getGamesPlayed()) {
                        return first.getGamesPlayed() > second.getGamesPlayed() ? -1 : 1;
                    }
                    return first.getName().compareToIgnoreCase(second.getName());
                }
            });
            for (int i = 0; i < Math.min(3, modes.size()); i++) {
                PlayerStats.DuelsModeStats duelMode = modes.get(i);
                send("\u00a73" + duelMode.getName() + " \u00a78\u00bb \u00a7f" + duelMode.getChatSummary());
            }
            if ((overall == null || !overall.hasActivity()) && modes.isEmpty()) {
                send("\u00a77No Duels stats are available for this profile.");
            }
        }
        send("\u00a78Tip: open the Atlas GUI for the full mode table.");
        showFooter();
    }

    private String value(PlayerStats stats, String category, String label) {
        for (StatLine line : stats.getStatLines()) {
            if (category.equals(line.getCategory()) && label.equals(line.getLabel())) {
                return line.getValue();
            }
        }
        return "0";
    }

    private boolean hasCategoryStats(PlayerStats stats, String category) {
        for (StatLine line : stats.getStatLines()) {
            if (category.equals(line.getCategory())) {
                return true;
            }
        }
        return false;
    }

    private void sendPair(String firstLabel, String firstValue, String secondLabel, String secondValue) {
        String message = "\u00a73" + firstLabel + " \u00a78\u00bb \u00a7f" + firstValue;
        if (secondLabel != null) {
            message += "  \u00a78|\u00a73 " + secondLabel + " \u00a78\u00bb \u00a7f" + secondValue;
        }
        send(message);
    }

    private void sendModeSuggestions(String playerName) {
        ChatComponentText tip = new ChatComponentText("\u00a78Tip: click a mode to place its command in chat: ");
        tip.appendSibling(modeSuggestion("BW", "/hstats " + playerName + " bw", "BedWars"));
        tip.appendSibling(new ChatComponentText(" "));
        tip.appendSibling(modeSuggestion("SW", "/hstats " + playerName + " sw", "SkyWars"));
        tip.appendSibling(new ChatComponentText(" "));
        tip.appendSibling(modeSuggestion("DUELS", "/hstats " + playerName + " duels", "Duels"));
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.thePlayer != null) {
            minecraft.thePlayer.addChatMessage(tip);
        }
    }

    private ChatComponentText modeSuggestion(String label, String command, String mode) {
        ChatComponentText suggestion = new ChatComponentText("[" + label + "]");
        ChatStyle style = new ChatStyle();
        style.setColor(EnumChatFormatting.AQUA);
        style.setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command));
        style.setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ChatComponentText("Place " + command + " in chat for " + mode + " quick stats.")));
        suggestion.setChatStyle(style);
        return suggestion;
    }

    private void showHeader(PlayerStats stats, String section) {
        send("\u00a78\u00a7m----------------------------------------");
        send("\u00a7b\u00a7lHYPIXEL ATLAS \u00a78/ \u00a7f" + stats.getName() + " \u00a78- \u00a73" + section);
        send("\u00a73Rank \u00a78\u00bb \u00a7f" + stats.getRank());
    }

    private void showFooter() {
        send("\u00a78\u00a7m----------------------------------------");
    }

    private static String normalizeMode(String mode) {
        String normalized = mode.toLowerCase(Locale.ROOT);
        if ("general".equals(normalized) || "profile".equals(normalized)) {
            return "general";
        }
        if ("bedwars".equals(normalized) || "bw".equals(normalized)) {
            return "bedwars";
        }
        if ("skywars".equals(normalized) || "sw".equals(normalized)) {
            return "skywars";
        }
        if ("duels".equals(normalized) || "duel".equals(normalized)) {
            return "duels";
        }
        return null;
    }

    private static void send(String message) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.thePlayer != null) {
            minecraft.thePlayer.addChatMessage(new ChatComponentText(message));
        }
    }
}
