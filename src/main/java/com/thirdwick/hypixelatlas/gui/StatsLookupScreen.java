package com.thirdwick.hypixelatlas.gui;

import com.thirdwick.hypixelatlas.HypixelAtlas;
import com.thirdwick.hypixelatlas.data.PlayerStats;
import com.thirdwick.hypixelatlas.data.StatLine;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ChatComponentText;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class StatsLookupScreen extends GuiScreen {
    private static final int TAB_OVERVIEW = 0;
    private static final int TAB_HISTORY = 1;
    private static final int TAB_FAVORITES = 2;
    private static final int SIDEBAR_WIDTH = 174;
    private static final int QUICK_ACCESS_TOP = 98;
    private static final int QUICK_ACCESS_HEIGHT = 20;
    private static final int GAME_TABS_TOP = 124;
    private static final int OVERVIEW_TOP = 155;
    private static final int[] GAME_TABS = { 0, 1, 2, 3, 4 };
    private static final String[] GAME_TAB_LABELS = { "GENERAL", "BEDWARS", "SKYWARS", "DUELS", "MORE MODES" };
    private static final int GRID_COLUMNS = 3;
    private static final int GRID_ROW_HEIGHT = 44;
    private static final int GRID_CARD_HEIGHT = 38;
    private static final int DUELS_ROWS_TOP = 158;
    private static final int DUELS_ROW_HEIGHT = 22;
    private static final int EXTRA_TABLE_ROW_HEIGHT = 22;
    private static final int EXTRA_SUMMARY_LIMIT = 8;
    private static final int EXTRA_GROUP_LIMIT = 8;
    private static final int EXTRA_GROUP_STAT_LIMIT = 6;
    private static final int EXTRA_TABLE_COLUMN_LIMIT = 9;

    private GuiTextField searchField;
    private PlayerStats currentStats;
    private String status = "Enter a player name to explore their stats.";
    private int selectedTab = TAB_OVERVIEW;
    private int selectedGameTab;
    private int scrollOffset;
    private boolean showAllDuelsModes;
    private boolean showAllBedWarsModes;
    private boolean showAllSkyWarsModes;
    private int selectedExtraModeIndex;
    private boolean extraModePicker = true;
    private PlayerStats cachedExtraPresentationStats;
    private int cachedExtraPresentationIndex = -1;
    private ExtraModePresentation cachedExtraPresentation;
    private boolean loading;
    private final GuiScreen parentScreen;
    private final List<String> tablistPlayers = new ArrayList<String>();
    private int tablistStartIndex;
    private long nextTablistRefreshTime;

    public StatsLookupScreen() {
        this(null);
    }

    public StatsLookupScreen(GuiScreen parentScreen) {
        this.parentScreen = parentScreen;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        refreshTablistPlayers(true);
        int panelX = panelX();
        int panelY = panelY();
        searchField = new GuiTextField(0, fontRendererObj, panelX + SIDEBAR_WIDTH + 22, panelY + 68,
                Math.max(120, width - SIDEBAR_WIDTH - 200), 22);
        searchField.setMaxStringLength(16);
        searchField.setFocused(true);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        refreshTablistPlayers(false);
    }

    public void lookup(String playerName) {
        lookup(playerName, false);
    }

    public void lookup(String playerName, boolean forceRefresh) {
        if (searchField != null) {
            searchField.setText(playerName);
        }
        if (playerName == null || !playerName.matches("[A-Za-z0-9_]{1,16}")) {
            status = "Use a Minecraft player name (1-16 letters, numbers, or underscores).";
            return;
        }
        loading = true;
        status = forceRefresh ? "Refreshing " + playerName + " from Hypixel..." : "Loading " + playerName + "...";
        HypixelAtlas.apiClient.lookup(playerName, forceRefresh,
                new com.thirdwick.hypixelatlas.api.HypixelApiClient.Callback() {
                    @Override
                    public void onSuccess(PlayerStats stats, boolean fromCache, String cacheWarning) {
                        loading = false;
                        currentStats = stats;
                        cachedExtraPresentationStats = null;
                        cachedExtraPresentation = null;
                        selectedTab = TAB_OVERVIEW;
                        selectedGameTab = 0;
                        scrollOffset = 0;
                        showAllDuelsModes = false;
                        showAllBedWarsModes = false;
                        showAllSkyWarsModes = false;
                        selectedExtraModeIndex = 0;
                        extraModePicker = true;
                        status = fromCache ? "Loaded saved stats. Press REFRESH for current data."
                                : "Profile loaded. Click a stat or mode row to put it into chat.";
                        if (cacheWarning != null) {
                            status = cacheWarning;
                        }
                        try {
                            HypixelAtlas.playerStore.recordLookup(stats.getName());
                        } catch (IllegalStateException e) {
                            status = "Profile loaded, but lookup history could not be saved.";
                            if (mc.thePlayer != null) {
                                mc.thePlayer.addChatMessage(
                                        new ChatComponentText("\u00a7cHypixel Atlas: " + e.getMessage()));
                            }
                        }
                    }

                    @Override
                    public void onFailure(String message) {
                        loading = false;
                        status = message;
                    }
                });
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawGradientRect(0, 0, width, height, 0xD90A1020, 0xE6060A12);
        int x = panelX();
        int y = panelY();
        int w = panelWidth();
        int h = panelHeight();

        drawRect(x, y, x + w, y + h, 0xF0111929);
        drawRect(x, y, x + SIDEBAR_WIDTH, y + h, 0xFF0B1220);
        drawRect(x, y, x + w, y + 3, 0xFF35D0B3);
        fontRendererObj.drawStringWithShadow("HYPIXEL ATLAS", x + 20, y + 22, 0xFFF2F7FC);
        fontRendererObj.drawString("PLAYER INTELLIGENCE", x + 20, y + 40, 0xFF75869E);

        drawSidebar(x, y, mouseX, mouseY);
        drawContent(x, y, w, h, mouseX, mouseY);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawSidebar(int x, int y, int mouseX, int mouseY) {
        String[] labels = { "OVERVIEW", "HISTORY", "FAVORITES" };
        for (int i = 0; i < labels.length; i++) {
            int top = y + 84 + i * 44;
            boolean selected = selectedTab == i;
            boolean hovered = mouseX >= x + 12 && mouseX <= x + SIDEBAR_WIDTH - 12 && mouseY >= top
                    && mouseY <= top + 34;
            int background = selected ? 0xFF163B43 : hovered ? 0xFF172235 : 0x00000000;
            drawRect(x + 12, top, x + SIDEBAR_WIDTH - 12, top + 34, background);
            if (selected) {
                drawRect(x + 12, top, x + 15, top + 34, 0xFF35D0B3);
            }
            fontRendererObj.drawString(labels[i], x + 26, top + 12, selected ? 0xFF8BF0D9 : 0xFFB4C0D0);
        }
        fontRendererObj.drawString("HYPIXEL API", x + 20, y + panelHeight() - 55, 0xFF697B94);
        fontRendererObj.drawString("Manual lookups only", x + 20, y + panelHeight() - 39, 0xFF9BAAC0);
    }

    private void drawContent(int x, int y, int w, int h, int mouseX, int mouseY) {
        int contentX = x + SIDEBAR_WIDTH + 22;
        int contentRight = x + w - 22;
        fontRendererObj.drawStringWithShadow(
                selectedTab == TAB_OVERVIEW ? "Player overview"
                        : selectedTab == TAB_HISTORY ? "Recent lookups" : "Saved favorites",
                contentX, y + 25, 0xFFF0F5FB);
        fontRendererObj.drawString("Search a Hypixel player profile", contentX, y + 49, 0xFF8B9AB0);

        int fieldWidth = Math.max(120, contentRight - contentX - 100);
        searchField.xPosition = contentX;
        searchField.yPosition = y + 68;
        searchField.width = fieldWidth;
        searchField.drawTextBox();
        boolean searchHovered = mouseX >= contentRight - 88 && mouseX <= contentRight && mouseY >= y + 68
                && mouseY <= y + 92;
        drawButton(contentRight - 88, y + 68, 88, 24, "LOOK UP", searchHovered, loading);

        if (selectedTab == TAB_OVERVIEW) {
            drawTablistQuickAccess(contentX, y + QUICK_ACCESS_TOP, contentRight, mouseX, mouseY);
            drawGameTabs(contentX, y + GAME_TABS_TOP, contentRight, mouseX, mouseY);
            drawOverview(contentX, y + OVERVIEW_TOP, contentRight, y + h - 48, mouseX, mouseY);
        } else {
            drawPlayerList(contentX, y + 112, contentRight, y + h - 48, mouseX, mouseY,
                    selectedTab == TAB_HISTORY ? HypixelAtlas.playerStore.getHistory()
                            : HypixelAtlas.playerStore.getFavorites());
        }

        drawRect(contentX, y + h - 38, contentRight, y + h - 37, 0xFF253246);
        int statusColor = loading ? 0xFF7EDFCC
                : status.startsWith("Could not") || status.startsWith("Set ") || status.startsWith("No ")
                        || status.startsWith("Hypixel API:") ? 0xFFFF9C8E : 0xFF91A2B8;
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(status, contentRight - contentX - 84), contentX,
                y + h - 26, statusColor);
        fontRendererObj.drawString("ESC  CLOSE", contentRight - 66, y + h - 26, 0xFF64758B);
    }

    private void refreshTablistPlayers(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now < nextTablistRefreshTime) {
            return;
        }
        nextTablistRefreshTime = now + 1000L;

        List<String> latest = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        if (mc.getNetHandler() != null) {
            for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                if (info == null || info.getGameProfile() == null) {
                    continue;
                }
                String name = info.getGameProfile().getName();
                if (name != null && name.matches("[A-Za-z0-9_]{1,16}") && seen.add(name.toLowerCase(Locale.US))) {
                    latest.add(name);
                }
            }
        }
        Collections.sort(latest, String.CASE_INSENSITIVE_ORDER);
        if (!latest.equals(tablistPlayers)) {
            tablistPlayers.clear();
            tablistPlayers.addAll(latest);
            tablistStartIndex = 0;
        }
    }

    private void drawTablistQuickAccess(int left, int top, int right, int mouseX, int mouseY) {
        drawRect(left, top, right, top + QUICK_ACCESS_HEIGHT, 0xFF0F1826);
        fontRendererObj.drawString("ONLINE", left + 4, top + 6, 0xFF8A9BB0);

        int previousX = left + 48;
        int nextX = right - 18;
        int namesLeft = previousX + 22;
        int namesRight = nextX - 4;
        int pageSize = tablistPageSize(left, right);
        normalizeTablistStartIndex(pageSize);
        boolean previousHovered = mouseX >= previousX && mouseX <= previousX + 18 && mouseY >= top
                && mouseY <= top + QUICK_ACCESS_HEIGHT;
        boolean nextHovered = mouseX >= nextX && mouseX <= nextX + 18 && mouseY >= top
                && mouseY <= top + QUICK_ACCESS_HEIGHT;
        drawButton(previousX, top, 18, QUICK_ACCESS_HEIGHT, "<", previousHovered, tablistStartIndex == 0);
        drawButton(nextX, top, 18, QUICK_ACCESS_HEIGHT, ">", nextHovered,
                tablistStartIndex + pageSize >= tablistPlayers.size());

        if (tablistPlayers.isEmpty()) {
            fontRendererObj.drawString("No players in the tablist", namesLeft + 6, top + 6, 0xFF697B94);
            return;
        }

        int availableWidth = Math.max(0, namesRight - namesLeft);
        int gap = 4;
        int chipWidth = Math.max(1, (availableWidth - gap * (pageSize - 1)) / pageSize);
        int visibleCount = Math.min(pageSize, tablistPlayers.size() - tablistStartIndex);
        for (int i = 0; i < visibleCount; i++) {
            int playerIndex = tablistStartIndex + i;
            int chipX = namesLeft + i * (chipWidth + gap);
            boolean hovered = mouseX >= chipX && mouseX <= chipX + chipWidth && mouseY >= top
                    && mouseY <= top + QUICK_ACCESS_HEIGHT;
            drawRect(chipX, top, chipX + chipWidth, top + QUICK_ACCESS_HEIGHT, hovered ? 0xFF26384B : 0xFF172333);
            drawRect(chipX, top, chipX + 2, top + QUICK_ACCESS_HEIGHT, hovered ? 0xFF65DEC4 : 0xFF30485B);
            String name = fontRendererObj.trimStringToWidth(tablistPlayers.get(playerIndex), chipWidth - 10);
            fontRendererObj.drawString(name, chipX + (chipWidth - fontRendererObj.getStringWidth(name)) / 2, top + 6,
                    hovered ? 0xFF9AF3DE : 0xFFD8E1EC);
        }
    }

    private int tablistPageSize(int left, int right) {
        int namesLeft = left + 70;
        int namesRight = right - 22;
        int availableWidth = Math.max(0, namesRight - namesLeft);
        return Math.max(1, (availableWidth + 4) / 96);
    }

    private void normalizeTablistStartIndex(int pageSize) {
        if (tablistPlayers.isEmpty()) {
            tablistStartIndex = 0;
            return;
        }
        int lastPageStart = ((tablistPlayers.size() - 1) / pageSize) * pageSize;
        tablistStartIndex = Math.max(0, Math.min(lastPageStart, tablistStartIndex));
    }

    private int tablistPlayerAtPosition(int left, int right, int mouseX, int mouseY, int top) {
        if (mouseY < top || mouseY > top + QUICK_ACCESS_HEIGHT || tablistPlayers.isEmpty()) {
            return -1;
        }
        int namesLeft = left + 70;
        int namesRight = right - 22;
        int availableWidth = Math.max(0, namesRight - namesLeft);
        int pageSize = tablistPageSize(left, right);
        normalizeTablistStartIndex(pageSize);
        int gap = 4;
        int chipWidth = Math.max(1, (availableWidth - gap * (pageSize - 1)) / pageSize);
        int visibleCount = Math.min(pageSize, tablistPlayers.size() - tablistStartIndex);
        for (int i = 0; i < visibleCount; i++) {
            int chipX = namesLeft + i * (chipWidth + gap);
            if (mouseX >= chipX && mouseX <= chipX + chipWidth) {
                return tablistStartIndex + i;
            }
        }
        return -1;
    }

    private void drawGameTabs(int left, int top, int right, int mouseX, int mouseY) {
        int gap = 5;
        int tabWidth = (right - left - gap * (GAME_TAB_LABELS.length - 1)) / GAME_TAB_LABELS.length;
        for (int i = 0; i < GAME_TAB_LABELS.length; i++) {
            int x = left + i * (tabWidth + gap);
            boolean selected = selectedGameTab == GAME_TABS[i];
            boolean hovered = mouseX >= x && mouseX <= x + tabWidth && mouseY >= top && mouseY <= top + 24;
            drawRect(x, top, x + tabWidth, top + 24, selected ? 0xFF174E50 : hovered ? 0xFF202F42 : 0xFF172333);
            if (selected) {
                drawRect(x, top + 21, x + tabWidth, top + 24, 0xFF35D0B3);
            }
            String label = GAME_TAB_LABELS[i];
            if (i == 4) {
                String beta = "BETA";
                int groupWidth = fontRendererObj.getStringWidth(label) + 8 + fontRendererObj.getStringWidth(beta);
                int textX = x + (tabWidth - groupWidth) / 2;
                fontRendererObj.drawString(label, textX, top + 8, selected ? 0xFF9AF3DE : 0xFFB6C2D2);
                fontRendererObj.drawString(beta, textX + fontRendererObj.getStringWidth(label) + 8, top + 8,
                        0xFFFFC56B);
            } else {
                fontRendererObj.drawString(label, x + (tabWidth - fontRendererObj.getStringWidth(label)) / 2, top + 8,
                        selected ? 0xFF9AF3DE : 0xFFB6C2D2);
            }
        }
    }

    private void drawOverview(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        drawRect(left, top, right, bottom, 0xFF101A29);
        if (currentStats == null) {
            fontRendererObj.drawStringWithShadow("Your next lookup starts here", left + 18, top + 22, 0xFFE2EAF4);
            fontRendererObj.drawString(
                    "Search a player above. General, BedWars, SkyWars, Duels, and additional mode stats", left + 18,
                    top + 45, 0xFF9BAAC0);
            fontRendererObj.drawString("are arranged into compact stat cards. Add an API key in OneConfig to begin.",
                    left + 18, top + 62, 0xFF75869E);
            return;
        }

        drawProfileHeader(left, top, right, mouseX, mouseY);
        if (selectedGameTab == 0) {
            drawGeneralStats(left, top, right, bottom, mouseX, mouseY);
        } else if (selectedGameTab == 1) {
            drawBedWarsPerformance(left, top, right, bottom, mouseX, mouseY);
        } else if (selectedGameTab == 2) {
            drawSkyWarsPerformance(left, top, right, bottom, mouseX, mouseY);
        } else if (selectedGameTab == 3) {
            drawDuelsPerformance(left, top, right, bottom, mouseX, mouseY);
        } else if (selectedGameTab == 4) {
            drawExtraModes(left, top, right, bottom, mouseX, mouseY);
        } else {
            String category = selectedCategory();
            fontRendererObj.drawString(category.toUpperCase() + " PERFORMANCE", left + 14, top + 66, 0xFF65DEC4);
            fontRendererObj.drawString("Showing populated performance stats.", right - 245, top + 66, 0xFF788BA2);
            List<StatLine> lines = statsForCategory(category);
            drawStatGrid(lines, left, top + 86 - scrollOffset, right, top + 78, bottom, mouseX, mouseY);
            if (lines.isEmpty()) {
                fontRendererObj.drawString("No " + category + " stats were returned for this profile.", left + 14,
                        top + 96, 0xFF9BAAC0);
            }
        }
    }

    private void drawDuelsPerformance(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        fontRendererObj.drawString("DUELS PERFORMANCE", left + 14, top + 66, 0xFF65DEC4);
        int unplayedModes = getUnplayedDuelsModeCount();
        String toggleLabel = showAllDuelsModes ? "PLAYED ONLY" : "SHOW ALL (" + unplayedModes + ")";
        boolean toggleHovered = mouseX >= right - 126 && mouseX <= right - 14 && mouseY >= top + 58
                && mouseY <= top + 80;
        drawButton(right - 126, top + 58, 112, 22, toggleLabel, toggleHovered, false);

        drawDuelsSummary(left, top + 84, right);
        drawDuelsTable(left, top + 139, right, bottom, mouseX, mouseY);
    }

    private void drawDuelsSummary(int left, int top, int right) {
        String[] labels = { "WINS", "WIN / LOSS", "KILL / DEATH", "BEST STREAK" };
        String[] values = { NumberFormat.getIntegerInstance(Locale.US).format(getOverallDuelsMode().getWins()),
                getOverallDuelsMode().getWinLossRatio(), getOverallDuelsMode().getKillDeathRatio(),
                currentStats.getBestDuelsWinstreak() };
        int gap = 8;
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int cardWidth = (innerRight - innerLeft - gap * 3) / 4;
        for (int i = 0; i < labels.length; i++) {
            int x = innerLeft + i * (cardWidth + gap);
            drawRect(x, top, x + cardWidth, top + 44, 0xFF1A2939);
            drawRect(x, top, x + 3, top + 44, 0xFF35D0B3);
            fontRendererObj.drawString(labels[i], x + 10, top + 6, 0xFF9EADC0);
            fontRendererObj.drawStringWithShadow(values[i], x + 10, top + 23, 0xFFF0F5FB);
        }
    }

    private void drawDuelsTable(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int tableWidth = innerRight - innerLeft;
        int modeWidth = tableWidth * 30 / 100;
        int metricWidth = (tableWidth - modeWidth) / 6;
        String[] headers = { "MODE", "WINS", "LOSSES", "W/L", "KILLS", "DEATHS", "K/D" };
        int headerY = top;
        drawRect(innerLeft, headerY, innerRight, headerY + 18, 0xFF243448);
        int columnX = innerLeft;
        for (int i = 0; i < headers.length; i++) {
            int columnWidth = i == 0 ? modeWidth : metricWidth;
            String header = headers[i];
            fontRendererObj.drawString(header, columnX + (columnWidth - fontRendererObj.getStringWidth(header)) / 2,
                    headerY + 5, 0xFFAEBFD1);
            columnX += columnWidth;
        }

        List<PlayerStats.DuelsModeStats> rows = getDuelsTableRows();
        int rowsTop = top + 19;
        int viewportTop = top + DUELS_ROWS_TOP - 139;
        boolean hasPlayedMode = false;
        for (PlayerStats.DuelsModeStats mode : currentStats.getDuelsModeStats()) {
            if (!"Overall".equals(mode.getName()) && mode.hasActivity()) {
                hasPlayedMode = true;
                break;
            }
        }
        if (!hasPlayedMode) {
            fontRendererObj.drawString("No Duels match activity was returned for this profile.", innerLeft + 8,
                    rowsTop + 8, 0xFF9BAAC0);
        }
        for (int i = 0; i < rows.size(); i++) {
            PlayerStats.DuelsModeStats row = rows.get(i);
            int y = rowsTop + i * DUELS_ROW_HEIGHT - scrollOffset;
            if (y < viewportTop || y + DUELS_ROW_HEIGHT > bottom - 8) {
                continue;
            }
            boolean hovered = mouseX >= innerLeft && mouseX <= innerRight && mouseY >= y
                    && mouseY <= y + DUELS_ROW_HEIGHT;
            int background = hovered ? 0xFF26384B : i % 2 == 0 ? 0xFF1A2939 : 0xFF172535;
            drawRect(innerLeft, y, innerRight, y + DUELS_ROW_HEIGHT - 1, background);
            int textColor = "Overall".equals(row.getName()) ? 0xFF9AF3DE : 0xFFD8E1EC;
            columnX = innerLeft;
            String[] values = { row.getName(), NumberFormat.getIntegerInstance(Locale.US).format(row.getWins()),
                    NumberFormat.getIntegerInstance(Locale.US).format(row.getLosses()), row.getWinLossRatio(),
                    NumberFormat.getIntegerInstance(Locale.US).format(row.getKills()),
                    NumberFormat.getIntegerInstance(Locale.US).format(row.getDeaths()), row.getKillDeathRatio() };
            for (int column = 0; column < values.length; column++) {
                int columnWidth = column == 0 ? modeWidth : metricWidth;
                String value = fontRendererObj.trimStringToWidth(values[column], columnWidth - 8);
                int textX = column == 0 ? columnX + 6
                        : columnX + (columnWidth - fontRendererObj.getStringWidth(value)) / 2;
                fontRendererObj.drawString(value, textX, y + 7, textColor);
                columnX += columnWidth;
            }
        }
        if (!hasPlayedMode) {
            fontRendererObj.drawString("No played modes yet. Use SHOW ALL to inspect returned modes.", innerLeft + 8,
                    rowsTop + DUELS_ROW_HEIGHT + 5, 0xFF9BAAC0);
        }
    }

    private List<PlayerStats.DuelsModeStats> getDuelsTableRows() {
        List<PlayerStats.DuelsModeStats> activeModes = new ArrayList<PlayerStats.DuelsModeStats>();
        PlayerStats.DuelsModeStats overall = getOverallDuelsMode();
        for (PlayerStats.DuelsModeStats mode : currentStats.getDuelsModeStats()) {
            if (!"Overall".equals(mode.getName()) && (showAllDuelsModes || mode.hasActivity())) {
                activeModes.add(mode);
            }
        }
        Collections.sort(activeModes, new Comparator<PlayerStats.DuelsModeStats>() {
            @Override
            public int compare(PlayerStats.DuelsModeStats first, PlayerStats.DuelsModeStats second) {
                if (first.getGamesPlayed() != second.getGamesPlayed()) {
                    return first.getGamesPlayed() > second.getGamesPlayed() ? -1 : 1;
                }
                return first.getName().compareToIgnoreCase(second.getName());
            }
        });
        List<PlayerStats.DuelsModeStats> rows = new ArrayList<PlayerStats.DuelsModeStats>();
        rows.add(overall);
        rows.addAll(activeModes);
        return rows;
    }

    private PlayerStats.DuelsModeStats getOverallDuelsMode() {
        for (PlayerStats.DuelsModeStats mode : currentStats.getDuelsModeStats()) {
            if ("Overall".equals(mode.getName())) {
                return mode;
            }
        }
        return currentStats.getDuelsModeStats().get(0);
    }

    private int getUnplayedDuelsModeCount() {
        int unplayed = 0;
        for (PlayerStats.DuelsModeStats mode : currentStats.getDuelsModeStats()) {
            if (!"Overall".equals(mode.getName()) && !mode.hasActivity()) {
                unplayed++;
            }
        }
        return unplayed;
    }

    private void drawBedWarsPerformance(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        List<PerformanceModeRow> rows = getPerformanceTableRows("BedWars");
        PerformanceModeRow overall = rows.get(0);
        drawModePageHeading("BEDWARS PERFORMANCE", "BedWars", left, top, right, mouseX, mouseY);
        drawModeSummaryCards(left, top + 84, right, new String[] { "WINS", "WIN / LOSS", "FINAL K/D", "BEDS BROKEN" },
                new String[] { formatCount(overall.wins), formatRatio(overall.wins, overall.losses),
                        formatRatio(overall.finalKills, overall.finalDeaths), formatCount(overall.bedsBroken) });
        drawPerformanceTable(left, top + 139, right, bottom, mouseX, mouseY,
                new String[] { "MODE", "WINS", "LOSSES", "W/L", "FINAL KILLS", "FINAL K/D", "BEDS" }, rows, "BedWars");
    }

    private void drawSkyWarsPerformance(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        List<PerformanceModeRow> rows = getPerformanceTableRows("SkyWars");
        PerformanceModeRow overall = rows.get(0);
        drawModePageHeading("SKYWARS PERFORMANCE", "SkyWars", left, top, right, mouseX, mouseY);
        drawModeSummaryCards(left, top + 84, right, new String[] { "WINS", "WIN / LOSS", "KILL / DEATH", "SOULS" },
                new String[] { formatCount(overall.wins), formatRatio(overall.wins, overall.losses),
                        formatRatio(overall.kills, overall.deaths), getModeStatValue("SkyWars", "Souls", "0") });
        drawPerformanceTable(left, top + 139, right, bottom, mouseX, mouseY,
                new String[] { "MODE", "WINS", "LOSSES", "W/L", "KILLS", "DEATHS", "K/D" }, rows, "SkyWars");
    }

    private void drawModePageHeading(String title, String category, int left, int top, int right, int mouseX,
            int mouseY) {
        fontRendererObj.drawString(title, left + 14, top + 66, 0xFF65DEC4);
        int unplayedModes = getUnplayedModeCount(category);
        boolean showAll = isShowingAllModes(category);
        String label = showAll ? "PLAYED ONLY" : "SHOW ALL (" + unplayedModes + ")";
        boolean hovered = mouseX >= right - 126 && mouseX <= right - 14 && mouseY >= top + 58 && mouseY <= top + 80;
        drawButton(right - 126, top + 58, 112, 22, label, hovered, false);
    }

    private void drawModeSummaryCards(int left, int top, int right, String[] labels, String[] values) {
        int gap = 8;
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int cardWidth = (innerRight - innerLeft - gap * (labels.length - 1)) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            int x = innerLeft + i * (cardWidth + gap);
            drawRect(x, top, x + cardWidth, top + 44, 0xFF1A2939);
            drawRect(x, top, x + 3, top + 44, 0xFF35D0B3);
            fontRendererObj.drawString(labels[i], x + 10, top + 6, 0xFF9EADC0);
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(values[i], cardWidth - 20), x + 10,
                    top + 23, 0xFFF0F5FB);
        }
    }

    private void drawPerformanceTable(int left, int top, int right, int bottom, int mouseX, int mouseY,
            String[] headers, List<PerformanceModeRow> rows, String category) {
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int tableWidth = innerRight - innerLeft;
        int modeWidth = tableWidth * 30 / 100;
        int metricWidth = (tableWidth - modeWidth) / (headers.length - 1);
        int columnX = innerLeft;
        drawRect(innerLeft, top, innerRight, top + 18, 0xFF243448);
        for (int i = 0; i < headers.length; i++) {
            int columnWidth = i == 0 ? modeWidth : metricWidth;
            String header = fontRendererObj.trimStringToWidth(headers[i], columnWidth - 6);
            fontRendererObj.drawString(header, columnX + (columnWidth - fontRendererObj.getStringWidth(header)) / 2,
                    top + 5, 0xFFAEBFD1);
            columnX += columnWidth;
        }

        int rowsTop = top + 19;
        int viewportTop = top + DUELS_ROWS_TOP - 139;
        for (int i = 0; i < rows.size(); i++) {
            PerformanceModeRow row = rows.get(i);
            int y = rowsTop + i * DUELS_ROW_HEIGHT - scrollOffset;
            if (y < viewportTop || y + DUELS_ROW_HEIGHT > bottom - 8) {
                continue;
            }
            boolean hovered = mouseX >= innerLeft && mouseX <= innerRight && mouseY >= y
                    && mouseY <= y + DUELS_ROW_HEIGHT;
            int background = hovered ? 0xFF26384B : i % 2 == 0 ? 0xFF1A2939 : 0xFF172535;
            drawRect(innerLeft, y, innerRight, y + DUELS_ROW_HEIGHT - 1, background);
            int textColor = "Overall".equals(row.name) ? 0xFF9AF3DE : 0xFFD8E1EC;
            String[] values = row.getCells(category);
            columnX = innerLeft;
            for (int column = 0; column < values.length; column++) {
                int columnWidth = column == 0 ? modeWidth : metricWidth;
                String value = fontRendererObj.trimStringToWidth(values[column], columnWidth - 8);
                int textX = column == 0 ? columnX + 6
                        : columnX + (columnWidth - fontRendererObj.getStringWidth(value)) / 2;
                fontRendererObj.drawString(value, textX, y + 7, textColor);
                columnX += columnWidth;
            }
        }
    }

    private List<PerformanceModeRow> getPerformanceTableRows(String category) {
        return getPerformanceTableRows(category, isShowingAllModes(category));
    }

    private List<PerformanceModeRow> getPerformanceTableRows(String category, boolean includeUnplayed) {
        Map<String, PerformanceModeRow> byMode = new LinkedHashMap<String, PerformanceModeRow>();
        PerformanceModeRow overall = new PerformanceModeRow("Overall");
        byMode.put(overall.name, overall);
        String[] metrics = { "Final Kills", "Final Deaths", "Beds Broken", "Wins", "Losses", "Kills", "Deaths" };
        for (StatLine line : currentStats.getStatLines()) {
            if (!category.equals(line.getCategory())) {
                continue;
            }
            String label = line.getLabel();
            for (String metric : metrics) {
                String modeName = getModeNameForMetric(label, metric, category);
                if (modeName != null && isValidTableMode(category, modeName)) {
                    PerformanceModeRow row = byMode.get(modeName);
                    if (row == null) {
                        row = new PerformanceModeRow(modeName);
                        byMode.put(modeName, row);
                    }
                    row.set(metric, parseCount(line.getValue()));
                    break;
                }
            }
        }

        List<PerformanceModeRow> rows = new ArrayList<PerformanceModeRow>();
        for (PerformanceModeRow row : byMode.values()) {
            if ("Overall".equals(row.name) || includeUnplayed || row.hasActivity()) {
                rows.add(row);
            }
        }
        Collections.sort(rows.subList(1, rows.size()), new Comparator<PerformanceModeRow>() {
            @Override
            public int compare(PerformanceModeRow first, PerformanceModeRow second) {
                if (first.gamesPlayed() != second.gamesPlayed()) {
                    return first.gamesPlayed() > second.gamesPlayed() ? -1 : 1;
                }
                return first.name.compareToIgnoreCase(second.name);
            }
        });
        return rows;
    }

    private boolean isValidTableMode(String category, String modeName) {
        if ("Overall".equals(modeName)) {
            return true;
        }
        if ("BedWars".equals(category)) {
            String[] modes = { "Solo", "Doubles", "3v3v3v3", "4v4v4v4", "4v4", "Castle", "Armed", "Rush",
                    "Lucky Blocks", "Ultimate", "Voidless", "Swap", "Underworld", "Capture", "Relic" };
            for (String mode : modes) {
                if (mode.equalsIgnoreCase(modeName) || modeName.startsWith(mode + " ")) {
                    return true;
                }
            }
            return false;
        }
        if ("SkyWars".equals(category)) {
            String[] modes = { "Mini", "Ranked", "Mega", "Tournament" };
            for (String mode : modes) {
                if (mode.equalsIgnoreCase(modeName)) {
                    return true;
                }
            }
            return modeName.matches("(?i)^(Solo|Team) (Overall|Normal|Insane)$");
        }
        return false;
    }

    private String getModeNameForMetric(String label, String metric, String category) {
        if (label.indexOf('/') >= 0) {
            return null;
        }
        String normalized = label.toLowerCase(Locale.US);
        String target = metric.toLowerCase(Locale.US);
        if (normalized.equals(target)) {
            return "Overall";
        }
        if (normalized.startsWith(target + " ")) {
            return normalizeModeName(label.substring(metric.length() + 1), category);
        }
        if (normalized.endsWith(" " + target)) {
            return normalizeModeName(label.substring(0, label.length() - metric.length() - 1), category);
        }
        return null;
    }

    private String normalizeModeName(String name, String category) {
        String normalized = name.trim();
        if ("Eight One".equalsIgnoreCase(normalized)) {
            return "Solo";
        }
        if ("Eight Two".equalsIgnoreCase(normalized)) {
            return "Doubles";
        }
        if ("Four Three".equalsIgnoreCase(normalized)) {
            return "3v3v3v3";
        }
        if ("Four Four".equalsIgnoreCase(normalized)) {
            return "4v4v4v4";
        }
        if ("Two Four".equalsIgnoreCase(normalized)) {
            return "4v4";
        }
        if ("Solo".equalsIgnoreCase(normalized) && "SkyWars".equals(category)) {
            return "Solo Overall";
        }
        if (("Team".equalsIgnoreCase(normalized) || "Teams".equalsIgnoreCase(normalized))
                && "SkyWars".equals(category)) {
            return "Team Overall";
        }
        return normalized;
    }

    private String getModeStatValue(String category, String label, String fallback) {
        for (StatLine line : currentStats.getStatLines()) {
            if (category.equals(line.getCategory()) && label.equals(line.getLabel())) {
                return line.getValue();
            }
        }
        return fallback;
    }

    private boolean isShowingAllModes(String category) {
        return "BedWars".equals(category) ? showAllBedWarsModes
                : "SkyWars".equals(category) ? showAllSkyWarsModes : showAllDuelsModes;
    }

    private int getUnplayedModeCount(String category) {
        int count = 0;
        for (PerformanceModeRow row : getPerformanceTableRows(category, true)) {
            if (!"Overall".equals(row.name) && !row.hasActivity()) {
                count++;
            }
        }
        return count;
    }

    private String formatCount(long value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }

    private String formatRatio(long numerator, long denominator) {
        if (denominator == 0L) {
            return numerator == 0L ? "0.000" : "N/A";
        }
        return String.format(Locale.US, "%.3f", numerator / (double) denominator);
    }

    private long parseCount(String value) {
        try {
            return Long.parseLong(value.replace(",", "").trim());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private final class PerformanceModeRow {
        private final String name;
        private long wins;
        private long losses;
        private long kills;
        private long deaths;
        private long finalKills;
        private long finalDeaths;
        private long bedsBroken;

        private PerformanceModeRow(String name) {
            this.name = name;
        }

        private void set(String metric, long value) {
            if ("Final Kills".equals(metric)) {
                finalKills = value;
            } else if ("Final Deaths".equals(metric)) {
                finalDeaths = value;
            } else if ("Beds Broken".equals(metric)) {
                bedsBroken = value;
            } else if ("Wins".equals(metric)) {
                wins = value;
            } else if ("Losses".equals(metric)) {
                losses = value;
            } else if ("Kills".equals(metric)) {
                kills = value;
            } else if ("Deaths".equals(metric)) {
                deaths = value;
            }
        }

        private long gamesPlayed() {
            return wins + losses;
        }

        private boolean hasActivity() {
            return wins > 0L || losses > 0L || kills > 0L || deaths > 0L || finalKills > 0L || finalDeaths > 0L
                    || bedsBroken > 0L;
        }

        private String[] getCells(String category) {
            if ("BedWars".equals(category)) {
                return new String[] { name, formatCount(wins), formatCount(losses), formatRatio(wins, losses),
                        formatCount(finalKills), formatRatio(finalKills, finalDeaths), formatCount(bedsBroken) };
            }
            return new String[] { name, formatCount(wins), formatCount(losses), formatRatio(wins, losses),
                    formatCount(kills), formatCount(deaths), formatRatio(kills, deaths) };
        }

        private String getChatSummary(String category) {
            if ("BedWars".equals(category)) {
                return formatCount(wins) + " W / " + formatCount(losses) + " L | W/L " + formatRatio(wins, losses)
                        + " | Final K/D " + formatRatio(finalKills, finalDeaths) + " | Beds " + formatCount(bedsBroken);
            }
            return formatCount(wins) + " W / " + formatCount(losses) + " L | W/L " + formatRatio(wins, losses)
                    + " | K/D " + formatRatio(kills, deaths);
        }
    }

    private void drawProfileHeader(int left, int top, int right, int mouseX, int mouseY) {
        fontRendererObj.drawStringWithShadow(currentStats.getName(), left + 16, top + 12, 0xFFF4F7FC);
        fontRendererObj.drawString(currentStats.getRank(), left + 16, top + 31, 0xFF65DEC4);
        String details = "UUID  " + currentStats.getUuid() + "   \u2022   Joined  " + currentStats.getFirstLogin()
                + "   \u2022   Last seen  " + currentStats.getLastLogin();
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(details, right - left - 310), left + 100, top + 31,
                0xFF8394AA);

        boolean favorite = HypixelAtlas.playerStore.isFavorite(currentStats.getName());
        String label = favorite ? "\u2605 SAVED" : "\u2606 SAVE";
        boolean hovered = mouseX >= right - 94 && mouseX <= right - 12 && mouseY >= top + 8 && mouseY <= top + 31;
        boolean refreshHovered = mouseX >= right - 196 && mouseX <= right - 106 && mouseY >= top + 8
                && mouseY <= top + 31;
        drawButton(right - 196, top + 7, 90, 24, "REFRESH", refreshHovered, loading);
        drawButton(right - 94, top + 7, 82, 24, label, hovered, false);
        drawRect(left + 12, top + 50, right - 12, top + 51, 0xFF263448);
    }

    private void drawGeneralStats(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        String levelText = "NETWORK LEVEL  " + currentStats.getNetworkLevel() + "     "
                + currentStats.getNetworkExperience() + " XP";
        fontRendererObj.drawString(levelText, left + 14, top + 61, 0xFFCFD9E7);
        drawProgressBar(left + 14, top + 77, right - left - 28, 10, currentStats.getNetworkLevelProgress());
        fontRendererObj.drawString("Progress to next level", left + 14, top + 91, 0xFF7F91A7);
        List<StatLine> lines = new ArrayList<StatLine>();
        for (StatLine line : currentStats.getGeneralStats()) {
            if (!"Rank".equals(line.getLabel()) && !"First Login".equals(line.getLabel())
                    && !"Last Login".equals(line.getLabel()) && !"UUID".equals(line.getLabel())
                    && !"Network Level".equals(line.getLabel()) && !"Network XP".equals(line.getLabel())) {
                lines.add(line);
            }
        }
        drawStatGrid(lines, left, top + 112 - scrollOffset, right, top + 106, bottom, mouseX, mouseY);
    }

    private void drawProgressBar(int x, int y, int width, int height, double progress) {
        drawRect(x, y, x + width, y + height, 0xFF303A65);
        int fillWidth = (int) Math.round(width * Math.max(0.0D, Math.min(1.0D, progress)));
        if (fillWidth > 0) {
            drawRect(x, y, x + fillWidth, y + height, 0xFF20BFAE);
        }
    }

    private void drawExtraModes(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        List<Map.Entry<String, List<StatLine>>> groups = extraModeEntries();
        if (groups.isEmpty()) {
            fontRendererObj.drawString("MORE HYPIXEL MODES", left + 14, top + 66, 0xFF65DEC4);
            fontRendererObj.drawString("No additional mode stats were returned for this profile.", left + 14, top + 96,
                    0xFF9BAAC0);
            return;
        }
        selectedExtraModeIndex = Math.max(0, Math.min(selectedExtraModeIndex, groups.size() - 1));
        if (extraModePicker) {
            fontRendererObj.drawString("MORE HYPIXEL MODES", left + 14, top + 66, 0xFF65DEC4);
            fontRendererObj.drawString("Choose a game to view its notable stats.", left + 14, top + 83, 0xFF8A9BB0);
            drawExtraModePicker(groups, left, top, right, bottom, mouseX, mouseY);
            return;
        }
        Map.Entry<String, List<StatLine>> selected = groups.get(selectedExtraModeIndex);
        fontRendererObj.drawString(selected.getKey().toUpperCase() + " PERFORMANCE", left + 14, top + 66, 0xFF65DEC4);
        boolean backHovered = mouseX >= right - 118 && mouseX <= right - 10 && mouseY >= top + 58 && mouseY <= top + 80;
        drawButton(right - 118, top + 58, 108, 22, "ALL MODES", backHovered, false);
        drawExtraModeDetails(getExtraModePresentation(), left, top, right, bottom, mouseX, mouseY);
    }

    private void drawExtraModePicker(List<Map.Entry<String, List<StatLine>>> groups, int left, int top, int right,
            int bottom, int mouseX, int mouseY) {
        int gap = 8;
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int columns = 3;
        int tileWidth = (innerRight - innerLeft - gap * (columns - 1)) / columns;
        int tileHeight = 34;
        int rowStep = 42;
        int gridTop = top + 105 - scrollOffset;
        for (int i = 0; i < groups.size(); i++) {
            int column = i % columns;
            int row = i / columns;
            int x = innerLeft + column * (tileWidth + gap);
            int y = gridTop + row * rowStep;
            if (y < top + 98 || y + tileHeight > bottom - 8) {
                continue;
            }
            boolean hovered = mouseX >= x && mouseX <= x + tileWidth && mouseY >= y && mouseY <= y + tileHeight;
            drawRect(x, y, x + tileWidth, y + tileHeight, hovered ? 0xFF26384B : 0xFF1A2939);
            drawRect(x, y, x + 3, y + tileHeight, hovered ? 0xFF65DEC4 : 0xFF30485B);
            String name = groups.get(i).getKey();
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(name, tileWidth - 22), x + 10, y + 13,
                    hovered ? 0xFF9AF3DE : 0xFFD8E1EC);
        }
    }

    private void drawExtraModeDetails(ExtraModePresentation presentation, int left, int top, int right, int bottom,
            int mouseX, int mouseY) {
        ExtraModeLayout layout = getExtraModeLayout(presentation);
        int contentTop = top + 86;
        int viewportTop = contentTop;
        int scrollTop = contentTop - scrollOffset;

        if (!presentation.summary.isEmpty()) {
            drawExtraSectionHeading("QUICK STATS", left + 14, scrollTop + layout.summaryHeadingTop, viewportTop,
                    bottom);
            drawStatGrid(presentation.summary, left, scrollTop + layout.summaryGridTop, right, viewportTop, bottom,
                    mouseX, mouseY);
        }

        if (presentation.table != null) {
            drawExtraSectionHeading(presentation.table.title, left + 14, scrollTop + layout.tableHeadingTop,
                    viewportTop, bottom);
            drawExtraModeTable(presentation.table, left, scrollTop + layout.tableTop, right, bottom, viewportTop,
                    mouseX, mouseY);
        }

        for (int i = 0; i < presentation.additionalGroups.size(); i++) {
            ExtraModeStatGroup group = presentation.additionalGroups.get(i);
            int headingTop = layout.additionalHeadingTops.get(i);
            int gridTop = layout.additionalGridTops.get(i);
            drawExtraSectionHeading(group.name.toUpperCase(Locale.US), left + 14, scrollTop + headingTop, viewportTop,
                    bottom);
            drawStatGrid(group.lines, left, scrollTop + gridTop, right, viewportTop, bottom, mouseX, mouseY);
        }

        if (presentation.summary.isEmpty() && presentation.table == null && presentation.additionalGroups.isEmpty()) {
            fontRendererObj.drawString("No notable stats are available for this mode.", left + 14, top + 96,
                    0xFF9BAAC0);
        }
    }

    private void drawExtraSectionHeading(String title, int x, int y, int viewportTop, int bottom) {
        if (y >= viewportTop && y + 10 <= bottom - 8) {
            fontRendererObj.drawString(title, x, y, 0xFF65DEC4);
        }
    }

    private void drawExtraModeTable(ExtraModeTable table, int left, int top, int right, int bottom, int viewportTop,
            int mouseX, int mouseY) {
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int tableWidth = innerRight - innerLeft;
        int columnCount = table.columns.size() + 1;
        int modeWidth = Math.max(78, tableWidth / 5);
        modeWidth = Math.min(modeWidth, tableWidth / columnCount + 24);
        int valueWidth = (tableWidth - modeWidth) / Math.max(1, table.columns.size());
        if (top >= viewportTop && top + 18 <= bottom - 8) {
            drawRect(innerLeft, top, innerRight, top + 18, 0xFF243448);
            fontRendererObj.drawString("MODE", innerLeft + 6, top + 5, 0xFFAEBFD1);
            int x = innerLeft + modeWidth;
            drawRect(x, top, x + 1, top + 18, 0xFF34465A);
            for (int column = 0; column < table.columns.size(); column++) {
                String label = fontRendererObj.trimStringToWidth(table.columns.get(column).label, valueWidth - 8);
                fontRendererObj.drawString(label, x + 4, top + 5, 0xFFAEBFD1);
                x += valueWidth;
                drawRect(x, top, x + 1, top + 18, 0xFF34465A);
            }
        }

        for (int row = 0; row < table.rows.size(); row++) {
            int y = top + 18 + row * EXTRA_TABLE_ROW_HEIGHT;
            if (y < viewportTop || y + EXTRA_TABLE_ROW_HEIGHT > bottom - 8) {
                continue;
            }
            boolean hovered = mouseX >= innerLeft && mouseX <= innerRight && mouseY >= y
                    && mouseY <= y + EXTRA_TABLE_ROW_HEIGHT;
            drawRect(innerLeft, y, innerRight, y + EXTRA_TABLE_ROW_HEIGHT - 1,
                    hovered ? 0xFF26384B : row % 2 == 0 ? 0xFF1A2939 : 0xFF172535);
            int separatorX = innerLeft + modeWidth;
            for (int column = 0; column < table.columns.size(); column++) {
                drawRect(separatorX, y, separatorX + 1, y + EXTRA_TABLE_ROW_HEIGHT - 1, 0xFF304257);
                separatorX += valueWidth;
            }
            ExtraModeTableRow tableRow = table.rows.get(row);
            String mode = fontRendererObj.trimStringToWidth(tableRow.name, modeWidth - 10);
            fontRendererObj.drawString(mode, innerLeft + 6, y + 7, 0xFFD8E1EC);
            int x = innerLeft + modeWidth;
            for (int column = 0; column < table.columns.size(); column++) {
                ExtraModeTableColumn tableColumn = table.columns.get(column);
                StatLine line = tableRow.values.get(tableColumn.key);
                if (line != null) {
                    String value = fontRendererObj.trimStringToWidth(line.getValue(), valueWidth - 8);
                    fontRendererObj.drawString(value, x + 4, y + 7, 0xFFF0F5FB);
                }
                x += valueWidth;
            }
        }
    }

    private StatLine extraModeStatAtPosition(ExtraModeTable table, int left, int top, int right, int bottom,
            int viewportTop, int mouseX, int mouseY) {
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int rowsTop = top + 18;
        if (mouseX < innerLeft || mouseX >= innerRight || mouseY < rowsTop || mouseY >= bottom - 8) {
            return null;
        }
        int row = (mouseY - rowsTop) / EXTRA_TABLE_ROW_HEIGHT;
        if (row < 0 || row >= table.rows.size() || rowsTop + row * EXTRA_TABLE_ROW_HEIGHT < viewportTop
                || rowsTop + (row + 1) * EXTRA_TABLE_ROW_HEIGHT > bottom - 8) {
            return null;
        }
        int tableWidth = innerRight - innerLeft;
        int columnCount = table.columns.size() + 1;
        int modeWidth = Math.max(78, tableWidth / 5);
        modeWidth = Math.min(modeWidth, tableWidth / columnCount + 24);
        int x = mouseX - innerLeft;
        ExtraModeTableRow tableRow = table.rows.get(row);
        if (x < modeWidth) {
            return tableRow.firstStat();
        }
        int valueWidth = (tableWidth - modeWidth) / Math.max(1, table.columns.size());
        int column = (x - modeWidth) / valueWidth;
        if (column < 0 || column >= table.columns.size()) {
            return null;
        }
        return tableRow.values.get(table.columns.get(column).key);
    }

    private int drawStatGrid(List<StatLine> lines, int left, int top, int right, int viewportTop, int bottom,
            int mouseX, int mouseY) {
        int gap = 8;
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int cardWidth = (innerRight - innerLeft - gap * (GRID_COLUMNS - 1)) / GRID_COLUMNS;
        int rows = (lines.size() + GRID_COLUMNS - 1) / GRID_COLUMNS;
        for (int i = 0; i < lines.size(); i++) {
            int column = i % GRID_COLUMNS;
            int row = i / GRID_COLUMNS;
            int x = innerLeft + column * (cardWidth + gap);
            int y = top + row * GRID_ROW_HEIGHT;
            if (y < viewportTop || y + GRID_CARD_HEIGHT > bottom - 8) {
                continue;
            }
            boolean hovered = mouseX >= x && mouseX <= x + cardWidth && mouseY >= y && mouseY <= y + GRID_CARD_HEIGHT;
            drawRect(x, y, x + cardWidth, y + GRID_CARD_HEIGHT, hovered ? 0xFF26384B : 0xFF1A2939);
            drawRect(x, y, x + 3, y + GRID_CARD_HEIGHT, hovered ? 0xFF65DEC4 : 0xFF30485B);
            StatLine line = lines.get(i);
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(line.getLabel(), cardWidth - 20), x + 10,
                    y + 5, 0xFF9EADC0);
            String value = fontRendererObj.trimStringToWidth(line.getValue(), cardWidth - 20);
            fontRendererObj.drawStringWithShadow(value, x + 10, y + 21, 0xFFF0F5FB);
        }
        return rows * GRID_ROW_HEIGHT;
    }

    private List<StatLine> statsForCategory(String category) {
        List<StatLine> result = new ArrayList<StatLine>();
        for (StatLine line : currentStats.getStatLines()) {
            if (category.equals(line.getCategory()) && isUsefulModeStat(line)) {
                result.add(line);
            }
        }
        return result;
    }

    private boolean isUsefulModeStat(StatLine line) {
        return isUsefulModeStat(line, false);
    }

    private boolean isUsefulExtraModeStat(StatLine line) {
        return isUsefulModeStat(line, true);
    }

    private boolean isUsefulModeStat(StatLine line, boolean includeZeroValues) {
        String label = line.getLabel().toLowerCase(Locale.US);
        String value = line.getValue();
        if ((!includeZeroValues && isZeroStatValue(value)) || "No".equals(value) || label.startsWith("toggle ")
                || label.contains("cosmetic") || label.contains("selected") || label.contains("unlocked")
                || label.contains("perk") || label.contains("setting") || label.contains("option")) {
            return false;
        }
        String[] usefulTerms = { "win", "loss", "kill", "death", "final", "bed", "winstreak", "games", "coins", "gold",
                "token", "experience", "xp", "souls", "head", "arrow", "assist", "captur", "flag", "wool", "shot",
                "throw", "bow", "knife", "powerup", "score", "level", "ratio", "damage", "goal", "round", "time",
                "point" };
        for (String term : usefulTerms) {
            if (label.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private boolean isZeroStatValue(String value) {
        return "0".equals(value) || "0.00".equals(value) || "0.000".equals(value);
    }

    private Map<String, List<StatLine>> extraModeGroups() {
        Map<String, List<StatLine>> groups = new LinkedHashMap<String, List<StatLine>>();
        Set<String> activeCategories = new HashSet<String>();
        for (StatLine line : currentStats.getStatLines()) {
            if ("BedWars".equals(line.getCategory()) || "SkyWars".equals(line.getCategory())
                    || "Duels".equals(line.getCategory())) {
                continue;
            }
            if (!isUsefulExtraModeStat(line)) {
                continue;
            }
            List<StatLine> group = groups.get(line.getCategory());
            if (group == null) {
                group = new ArrayList<StatLine>();
                groups.put(line.getCategory(), group);
            }
            group.add(line);
            if (isUsefulModeStat(line)) {
                activeCategories.add(line.getCategory());
            }
        }
        for (String category : new ArrayList<String>(groups.keySet())) {
            if (!activeCategories.contains(category)) {
                groups.remove(category);
            }
        }
        return groups;
    }

    private List<Map.Entry<String, List<StatLine>>> extraModeEntries() {
        return new ArrayList<Map.Entry<String, List<StatLine>>>(extraModeGroups().entrySet());
    }

    private ExtraModePresentation getExtraModePresentation() {
        List<Map.Entry<String, List<StatLine>>> groups = extraModeEntries();
        if (groups.isEmpty()) {
            return new ExtraModePresentation();
        }
        selectedExtraModeIndex = Math.max(0, Math.min(selectedExtraModeIndex, groups.size() - 1));
        if (cachedExtraPresentation != null && cachedExtraPresentationStats == currentStats
                && cachedExtraPresentationIndex == selectedExtraModeIndex) {
            return cachedExtraPresentation;
        }
        Map.Entry<String, List<StatLine>> selected = groups.get(selectedExtraModeIndex);
        cachedExtraPresentation = buildExtraModePresentation(selected.getKey(), selected.getValue());
        cachedExtraPresentationStats = currentStats;
        cachedExtraPresentationIndex = selectedExtraModeIndex;
        return cachedExtraPresentation;
    }

    private ExtraModePresentation buildExtraModePresentation(String category, List<StatLine> lines) {
        ExtraModePresentation presentation = new ExtraModePresentation();
        Map<String, ExtraModeCandidate> candidatesByName = new LinkedHashMap<String, ExtraModeCandidate>();
        Set<StatLine> candidateLines = new HashSet<StatLine>();
        for (StatLine line : lines) {
            String cleanedLabel = stripCategoryName(line.getLabel(), category);
            String[] words = cleanedLabel.split("\\s+");
            for (int split = 1; split < words.length; split++) {
                String metric = joinWords(words, 0, split);
                String modeName = joinWords(words, split, words.length);
                if (!isPlausibleTableMetric(metric) || !isPlausibleModeSuffix(modeName)) {
                    continue;
                }
                String modeKey = normalizeStatKey(modeName);
                ExtraModeCandidate candidate = candidatesByName.get(modeKey);
                if (candidate == null) {
                    candidate = new ExtraModeCandidate(modeKey, formatExtraModeName(modeName));
                    candidatesByName.put(modeKey, candidate);
                }
                candidate.addMetric(metric, line);
            }
        }

        for (ExtraModeCandidate candidate : candidatesByName.values()) {
            if (candidate.metrics.size() >= 2) {
                candidateLines.addAll(candidate.metrics.values());
            }
        }

        Map<String, StatLine> overallStats = new LinkedHashMap<String, StatLine>();
        Set<StatLine> overallSourceLines = new HashSet<StatLine>();
        for (StatLine line : lines) {
            if (!candidateLines.contains(line)) {
                String cleanedLabel = stripCategoryName(line.getLabel(), category);
                overallStats.put(normalizeStatKey(cleanedLabel), new StatLine(category, cleanedLabel, line.getValue()));
                overallSourceLines.add(line);
            }
        }
        addDerivedRatios(overallStats, category);

        List<StatLine> summary = new ArrayList<StatLine>(overallStats.values());
        Collections.sort(summary, new Comparator<StatLine>() {
            @Override
            public int compare(StatLine first, StatLine second) {
                int firstPriority = extraStatPriority(first.getLabel());
                int secondPriority = extraStatPriority(second.getLabel());
                if (firstPriority != secondPriority) {
                    return firstPriority - secondPriority;
                }
                return first.getLabel().compareToIgnoreCase(second.getLabel());
            }
        });
        if (summary.size() > EXTRA_SUMMARY_LIMIT) {
            summary = new ArrayList<StatLine>(summary.subList(0, EXTRA_SUMMARY_LIMIT));
        }
        presentation.summary.addAll(summary);

        List<ExtraModeCandidate> candidates = new ArrayList<ExtraModeCandidate>(candidatesByName.values());
        Collections.sort(candidates, new Comparator<ExtraModeCandidate>() {
            @Override
            public int compare(ExtraModeCandidate first, ExtraModeCandidate second) {
                if (first.metrics.size() != second.metrics.size()) {
                    return second.metrics.size() - first.metrics.size();
                }
                int firstWords = first.modeName.split("\\s+").length;
                int secondWords = second.modeName.split("\\s+").length;
                if (firstWords != secondWords) {
                    return secondWords - firstWords;
                }
                return first.modeName.compareToIgnoreCase(second.modeName);
            }
        });

        List<ExtraModeFamily> families = buildExtraModeFamilies(candidates);
        ExtraModeFamily bestFamily = chooseExtraModeTableFamily(families);
        Set<StatLine> usedLines = new HashSet<StatLine>();
        if (bestFamily != null) {
            presentation.table = createExtraModeTable(category, bestFamily, overallStats, candidates);
            for (ExtraModeCandidate candidate : bestFamily.rows.values()) {
                usedLines.addAll(candidate.metrics.values());
            }
        }
        usedLines.addAll(overallSourceLines);

        for (ExtraModeCandidate candidate : candidates) {
            if (bestFamily != null && bestFamily.rows.containsKey(candidate.key)) {
                continue;
            }
            List<StatLine> groupLines = new ArrayList<StatLine>();
            List<StatLine> sourceGroupLines = new ArrayList<StatLine>();
            for (Map.Entry<String, StatLine> metric : candidate.metrics.entrySet()) {
                StatLine line = metric.getValue();
                if (!usedLines.contains(line) && !sourceGroupLines.contains(line)) {
                    sourceGroupLines.add(line);
                    groupLines.add(new StatLine(line.getCategory(), candidate.metricLabels.get(metric.getKey()),
                            line.getValue()));
                }
            }
            if (groupLines.size() < 2 || presentation.additionalGroups.size() >= EXTRA_GROUP_LIMIT) {
                continue;
            }
            Collections.sort(groupLines, new Comparator<StatLine>() {
                @Override
                public int compare(StatLine first, StatLine second) {
                    int firstPriority = extraStatPriority(first.getLabel());
                    int secondPriority = extraStatPriority(second.getLabel());
                    return firstPriority != secondPriority ? firstPriority - secondPriority
                            : first.getLabel().compareToIgnoreCase(second.getLabel());
                }
            });
            if (groupLines.size() > EXTRA_GROUP_STAT_LIMIT) {
                groupLines = new ArrayList<StatLine>(groupLines.subList(0, EXTRA_GROUP_STAT_LIMIT));
            }
            presentation.additionalGroups.add(new ExtraModeStatGroup(candidate.modeName, groupLines));
            usedLines.addAll(sourceGroupLines);
        }

        List<StatLine> remaining = new ArrayList<StatLine>();
        for (StatLine line : lines) {
            if (!usedLines.contains(line) && !remaining.contains(line)) {
                remaining.add(new StatLine(line.getCategory(), stripCategoryName(line.getLabel(), category),
                        line.getValue()));
            }
        }
        if (!remaining.isEmpty() && presentation.additionalGroups.size() < EXTRA_GROUP_LIMIT) {
            Collections.sort(remaining, new Comparator<StatLine>() {
                @Override
                public int compare(StatLine first, StatLine second) {
                    int firstPriority = extraStatPriority(first.getLabel());
                    int secondPriority = extraStatPriority(second.getLabel());
                    return firstPriority != secondPriority ? firstPriority - secondPriority
                            : first.getLabel().compareToIgnoreCase(second.getLabel());
                }
            });
            if (remaining.size() > EXTRA_GROUP_STAT_LIMIT) {
                remaining = new ArrayList<StatLine>(remaining.subList(0, EXTRA_GROUP_STAT_LIMIT));
            }
            presentation.additionalGroups.add(new ExtraModeStatGroup("OTHER STATS", remaining));
        }
        return presentation;
    }

    private List<ExtraModeFamily> buildExtraModeFamilies(List<ExtraModeCandidate> candidates) {
        List<ExtraModeFamily> families = new ArrayList<ExtraModeFamily>();
        for (ExtraModeCandidate candidate : candidates) {
            if (candidate.metrics.size() < 2) {
                continue;
            }
            ExtraModeFamily bestMatch = null;
            int bestOverlap = 1;
            for (ExtraModeFamily family : families) {
                int overlap = family.metricOverlap(candidate);
                if (overlap > bestOverlap) {
                    bestOverlap = overlap;
                    bestMatch = family;
                }
            }
            if (bestMatch == null) {
                ExtraModeFamily family = new ExtraModeFamily();
                family.add(candidate);
                families.add(family);
            } else {
                bestMatch.add(candidate);
            }
        }
        return families;
    }

    private ExtraModeFamily chooseExtraModeTableFamily(List<ExtraModeFamily> families) {
        ExtraModeFamily best = null;
        int bestScore = 0;
        for (ExtraModeFamily family : families) {
            if (family.rows.size() < 2) {
                continue;
            }
            int commonMetrics = family.getCommonMetricCount();
            if (commonMetrics < 2) {
                continue;
            }
            int score = family.rows.size() * commonMetrics;
            if (score > bestScore) {
                best = family;
                bestScore = score;
            }
        }
        return best;
    }

    private ExtraModeTable createExtraModeTable(String category, ExtraModeFamily family,
            Map<String, StatLine> overallStats, List<ExtraModeCandidate> candidates) {
        Map<String, Integer> frequencies = new LinkedHashMap<String, Integer>();
        Map<String, String> displayNames = new LinkedHashMap<String, String>();
        for (ExtraModeCandidate candidate : family.rows.values()) {
            Map<String, StatLine> values = withDerivedRatios(candidate.metrics, category);
            for (Map.Entry<String, StatLine> entry : values.entrySet()) {
                Integer count = frequencies.get(entry.getKey());
                frequencies.put(entry.getKey(), count == null ? 1 : count + 1);
                String metricLabel = candidate.metricLabels.get(entry.getKey());
                displayNames.put(entry.getKey(), metricLabel == null ? entry.getValue().getLabel() : metricLabel);
            }
        }
        List<String> metricKeys = new ArrayList<String>(frequencies.keySet());
        Collections.sort(metricKeys, new Comparator<String>() {
            @Override
            public int compare(String first, String second) {
                int firstPriority = extraStatPriority(first);
                int secondPriority = extraStatPriority(second);
                return firstPriority != secondPriority ? firstPriority - secondPriority : first.compareTo(second);
            }
        });
        if (metricKeys.size() > EXTRA_TABLE_COLUMN_LIMIT) {
            metricKeys = new ArrayList<String>(metricKeys.subList(0, EXTRA_TABLE_COLUMN_LIMIT));
        }
        List<ExtraModeTableColumn> columns = new ArrayList<ExtraModeTableColumn>();
        for (String key : metricKeys) {
            columns.add(new ExtraModeTableColumn(key, displayNames.get(key)));
        }

        List<ExtraModeTableRow> rows = new ArrayList<ExtraModeTableRow>();
        Map<String, StatLine> overallValues = withDerivedRatios(overallStats, category);
        if (containsAnyMetric(overallValues, metricKeys)) {
            rows.add(new ExtraModeTableRow("Overall", selectTableValues(overallValues, metricKeys)));
        }
        List<ExtraModeTableRow> modeRows = new ArrayList<ExtraModeTableRow>();
        for (ExtraModeCandidate candidate : family.rows.values()) {
            Map<String, StatLine> values = withDerivedRatios(candidate.metrics, category);
            modeRows.add(new ExtraModeTableRow(candidate.modeName, selectTableValues(values, metricKeys)));
        }
        Collections.sort(modeRows, new Comparator<ExtraModeTableRow>() {
            @Override
            public int compare(ExtraModeTableRow first, ExtraModeTableRow second) {
                StatLine firstWins = first.values.get("wins");
                StatLine secondWins = second.values.get("wins");
                if (firstWins != null && secondWins != null) {
                    long firstCount = parseCount(firstWins.getValue());
                    long secondCount = parseCount(secondWins.getValue());
                    if (firstCount != secondCount) {
                        return firstCount > secondCount ? -1 : 1;
                    }
                }
                return first.name.compareToIgnoreCase(second.name);
            }
        });
        rows.addAll(modeRows);

        String title = inferExtraModeTableTitle(family, candidates, metricKeys);
        return new ExtraModeTable(title, columns, rows);
    }

    private Map<String, StatLine> selectTableValues(Map<String, StatLine> values, List<String> keys) {
        Map<String, StatLine> selected = new LinkedHashMap<String, StatLine>();
        for (String key : keys) {
            StatLine line = values.get(key);
            if (line != null) {
                selected.put(key, line);
            }
        }
        return selected;
    }

    private boolean containsAnyMetric(Map<String, StatLine> values, List<String> keys) {
        for (String key : keys) {
            if (values.containsKey(key)) {
                return true;
            }
        }
        return false;
    }

    private String inferExtraModeTableTitle(ExtraModeFamily family, List<ExtraModeCandidate> candidates,
            List<String> tableMetrics) {
        String bestTitle = "MODE BREAKDOWN";
        int bestOverlap = 1;
        Set<String> rowNames = new HashSet<String>(family.rows.keySet());
        for (ExtraModeCandidate candidate : candidates) {
            if (rowNames.contains(candidate.key)) {
                continue;
            }
            int overlap = 0;
            for (String metric : candidate.metrics.keySet()) {
                if (tableMetrics.contains(metric)) {
                    overlap++;
                }
            }
            if (overlap > bestOverlap) {
                bestOverlap = overlap;
                bestTitle = candidate.modeName.toUpperCase(Locale.US);
            }
        }
        return bestTitle;
    }

    private Map<String, StatLine> withDerivedRatios(Map<String, StatLine> source, String category) {
        Map<String, StatLine> values = new LinkedHashMap<String, StatLine>(source);
        addDerivedRatios(values, category);
        return values;
    }

    private void addDerivedRatios(Map<String, StatLine> values, String category) {
        addDerivedRatio(values, category, "wins", "losses", "w/l ratio", "W/L Ratio");
        addDerivedRatio(values, category, "kills", "deaths", "k/d ratio", "K/D Ratio");
    }

    private void addDerivedRatio(Map<String, StatLine> values, String category, String numeratorKey,
            String denominatorKey, String ratioKey, String ratioLabel) {
        StatLine numerator = values.get(numeratorKey);
        StatLine denominator = values.get(denominatorKey);
        if (numerator == null || denominator == null) {
            return;
        }
        values.put(ratioKey, new StatLine(category, ratioLabel,
                formatRatio(parseCount(numerator.getValue()), parseCount(denominator.getValue()))));
    }

    private int extraStatPriority(String label) {
        String key = normalizeStatKey(label);
        String[] priorities = { "wins", "losses", "w/l ratio", "final kills", "final deaths", "kills", "deaths",
                "k/d ratio", "beds broken", "beds lost", "goals", "assists", "captures", "coins", "gold", "tokens",
                "souls", "heads", "games", "score", "fastest", "longest", "time" };
        for (int i = 0; i < priorities.length; i++) {
            if (key.equals(priorities[i]) || key.startsWith(priorities[i] + " ")) {
                return i;
            }
        }
        return priorities.length;
    }

    private boolean isPlausibleTableMetric(String metric) {
        String key = normalizeStatKey(metric);
        String[] terms = { "win", "loss", "kill", "death", "assist", "captur", "goal", "coin", "gold", "arrow", "bow",
                "knife", "streak", "surviv", "infect", "murder", "detective", "score", "round", "game", "token", "soul",
                "head", "point", "flag", "wool", "time", "damage", "shot", "hit", "swing", "rescue", "block", "tear",
                "powerup", "objective", "loot", "fastest", "longest", "experience", " xp", "level", "tnt" };
        for (String term : terms) {
            if (key.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private boolean isPlausibleModeSuffix(String suffix) {
        String key = normalizeStatKey(suffix);
        if (key.isEmpty() || key.split("\\s+").length > 4) {
            return false;
        }
        String[] genericSuffixes = { "time", "ratio", "pickedup", "collected", "earned", "total", "best", "fastest",
                "longest", "games", "game", "played", "per", "wins", "losses", "kills", "deaths", "level", "xp",
                "experience", "multiplier", "score", "points", "tokens", "coins", "heads", "souls", "as", "in", "on",
                "by", "with", "from", "to", "of", "and" };
        for (String generic : genericSuffixes) {
            if (key.equals(generic)) {
                return false;
            }
        }
        return true;
    }

    private String stripCategoryName(String label, String category) {
        String lowerLabel = label.toLowerCase(Locale.US);
        String lowerCategory = category.toLowerCase(Locale.US);
        int index = lowerLabel.indexOf(lowerCategory);
        if (index < 0) {
            return label.trim();
        }
        String result = label.substring(0, index) + " " + label.substring(index + category.length());
        return result.replaceAll("\\s+", " ").trim();
    }

    private String normalizeStatKey(String label) {
        return label.toLowerCase(Locale.US).replaceAll("[^a-z0-9/]+", " ").replaceAll("\\s+", " ").trim();
    }

    private String formatExtraModeName(String modeName) {
        String normalized = normalizeStatKey(modeName);
        if ("tntrun".equals(normalized)) {
            return "TNT Run";
        }
        if ("pvprun".equals(normalized)) {
            return "PVP Run";
        }
        if ("bowspleef".equals(normalized)) {
            return "Bow Spleef";
        }
        if ("tnttag".equals(normalized)) {
            return "TNT Tag";
        }
        return modeName;
    }

    private String joinWords(String[] words, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (int i = start; i < end; i++) {
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(words[i]);
        }
        return result.toString();
    }

    private ExtraModeLayout getExtraModeLayout(ExtraModePresentation presentation) {
        ExtraModeLayout layout = new ExtraModeLayout();
        int y = 0;
        if (!presentation.summary.isEmpty()) {
            layout.summaryHeadingTop = y;
            layout.summaryGridTop = y + 18;
            y = layout.summaryGridTop + getGridContentHeight(presentation.summary) + 8;
        }
        if (presentation.table != null) {
            layout.tableHeadingTop = y;
            layout.tableTop = y + 18;
            y = layout.tableTop + 18 + presentation.table.rows.size() * EXTRA_TABLE_ROW_HEIGHT + 8;
        }
        for (ExtraModeStatGroup group : presentation.additionalGroups) {
            layout.additionalHeadingTops.add(y);
            int gridTop = y + 18;
            layout.additionalGridTops.add(gridTop);
            y = gridTop + getGridContentHeight(group.lines) + 8;
        }
        layout.contentHeight = y;
        return layout;
    }

    private int getGridContentHeight(List<StatLine> lines) {
        int rows = (lines.size() + GRID_COLUMNS - 1) / GRID_COLUMNS;
        return rows * GRID_ROW_HEIGHT;
    }

    private String selectedCategory() {
        return selectedGameTab == 1 ? "BedWars" : selectedGameTab == 2 ? "SkyWars" : "Duels";
    }

    private void drawPlayerList(int left, int top, int right, int bottom, int mouseX, int mouseY, List<String> names) {
        drawRect(left, top, right, bottom, 0xFF101A29);
        if (names.isEmpty()) {
            String empty = selectedTab == TAB_HISTORY ? "Your successful lookups will appear here."
                    : "Save a player from their overview to add a favorite.";
            fontRendererObj.drawString(empty, left + 16, top + 18, 0xFF9BAAC0);
            return;
        }
        int rowY = top + 8;
        int visible = Math.max(0, (bottom - rowY) / 34);
        for (int i = scrollOffset; i < names.size() && i < scrollOffset + visible; i++) {
            String name = names.get(i);
            boolean hovered = mouseX >= left + 10 && mouseX <= right - 10 && mouseY >= rowY && mouseY <= rowY + 28;
            drawRect(left + 10, rowY, right - 10, rowY + 28, hovered ? 0xFF26384B : 0xFF1A2939);
            drawRect(left + 10, rowY, left + 13, rowY + 28, 0xFF35D0B3);
            fontRendererObj.drawStringWithShadow(name, left + 22, rowY + 10, 0xFFE7EEF8);
            fontRendererObj.drawString("OPEN", right - 50, rowY + 10, 0xFF65DEC4);
            rowY += 34;
        }
    }

    private void drawButton(int x, int y, int w, int h, String label, boolean hovered, boolean disabled) {
        drawRect(x, y, x + w, y + h, disabled ? 0xFF205047 : hovered ? 0xFF2AB69D : 0xFF1D8D7D);
        int textColor = disabled ? 0xFFB9E4DC : 0xFFFFFFFF;
        fontRendererObj.drawString(label, x + (w - fontRendererObj.getStringWidth(label)) / 2,
                y + (h - fontRendererObj.FONT_HEIGHT) / 2, textColor);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        searchField.mouseClicked(mouseX, mouseY, mouseButton);
        int x = panelX();
        int y = panelY();
        int w = panelWidth();
        int h = panelHeight();
        int contentX = x + SIDEBAR_WIDTH + 22;
        int contentRight = x + w - 22;

        if (mouseX >= x + 12 && mouseX <= x + SIDEBAR_WIDTH - 12) {
            for (int i = 0; i < 3; i++) {
                int top = y + 84 + i * 44;
                if (mouseY >= top && mouseY <= top + 34) {
                    selectedTab = i;
                    scrollOffset = 0;
                    return;
                }
            }
        }

        if (mouseY >= y + 68 && mouseY <= y + 92 && mouseX >= contentRight - 88 && mouseX <= contentRight) {
            lookup(searchField.getText().trim());
            return;
        }

        if (selectedTab == TAB_OVERVIEW) {
            int quickAccessTop = y + QUICK_ACCESS_TOP;
            if (mouseY >= quickAccessTop && mouseY <= quickAccessTop + QUICK_ACCESS_HEIGHT) {
                int previousX = contentX + 48;
                int nextX = contentRight - 18;
                int pageSize = tablistPageSize(contentX, contentRight);
                normalizeTablistStartIndex(pageSize);
                if (mouseX >= previousX && mouseX <= previousX + 18) {
                    tablistStartIndex = Math.max(0, tablistStartIndex - pageSize);
                    return;
                }
                if (mouseX >= nextX && mouseX <= nextX + 18) {
                    tablistStartIndex += pageSize;
                    normalizeTablistStartIndex(pageSize);
                    return;
                }
                int playerIndex = tablistPlayerAtPosition(contentX, contentRight, mouseX, mouseY, quickAccessTop);
                if (playerIndex >= 0) {
                    lookup(tablistPlayers.get(playerIndex));
                }
                return;
            }
            if (currentStats == null) {
                return;
            }
            int tabsTop = y + GAME_TABS_TOP;
            if (mouseY >= tabsTop && mouseY <= tabsTop + 24) {
                int gap = 5;
                int tabWidth = (contentRight - contentX - gap * (GAME_TAB_LABELS.length - 1)) / GAME_TAB_LABELS.length;
                for (int i = 0; i < GAME_TABS.length; i++) {
                    int tabX = contentX + i * (tabWidth + gap);
                    if (mouseX >= tabX && mouseX <= tabX + tabWidth) {
                        selectedGameTab = GAME_TABS[i];
                        scrollOffset = 0;
                        return;
                    }
                }
            }
            if (mouseX >= contentRight - 196 && mouseX <= contentRight - 106 && mouseY >= y + OVERVIEW_TOP + 8
                    && mouseY <= y + OVERVIEW_TOP + 31) {
                if (!loading) {
                    lookup(currentStats.getName(), true);
                }
                return;
            }
            if (mouseX >= contentRight - 94 && mouseX <= contentRight - 12 && mouseY >= y + OVERVIEW_TOP + 8
                    && mouseY <= y + OVERVIEW_TOP + 31) {
                boolean saved = HypixelAtlas.playerStore.toggleFavorite(currentStats.getName());
                status = saved ? currentStats.getName() + " added to favorites."
                        : currentStats.getName() + " removed from favorites.";
                return;
            }
            if (selectedGameTab == 3 && mouseX >= contentRight - 126 && mouseX <= contentRight - 14
                    && mouseY >= y + OVERVIEW_TOP + 58 && mouseY <= y + OVERVIEW_TOP + 80) {
                showAllDuelsModes = !showAllDuelsModes;
                scrollOffset = 0;
                return;
            }
            if ((selectedGameTab == 1 || selectedGameTab == 2) && mouseX >= contentRight - 126
                    && mouseX <= contentRight - 14 && mouseY >= y + OVERVIEW_TOP + 58
                    && mouseY <= y + OVERVIEW_TOP + 80) {
                if (selectedGameTab == 1) {
                    showAllBedWarsModes = !showAllBedWarsModes;
                } else {
                    showAllSkyWarsModes = !showAllSkyWarsModes;
                }
                scrollOffset = 0;
                return;
            }
            if (selectedGameTab == 4 && !extraModePicker && mouseX >= contentRight - 118 && mouseX <= contentRight - 10
                    && mouseY >= y + OVERVIEW_TOP + 58 && mouseY <= y + OVERVIEW_TOP + 80) {
                extraModePicker = true;
                scrollOffset = 0;
                return;
            }
            handleStatCardClick(contentX, y + OVERVIEW_TOP, contentRight, y + h - 48, mouseX, mouseY);
        } else {
            List<String> names = selectedTab == TAB_HISTORY ? HypixelAtlas.playerStore.getHistory()
                    : HypixelAtlas.playerStore.getFavorites();
            int rowY = y + 112 + 8;
            int visible = Math.max(0, (y + h - 48 - rowY) / 34);
            for (int i = scrollOffset; i < names.size() && i < scrollOffset + visible; i++) {
                if (mouseX >= contentX + 10 && mouseX <= contentRight - 10 && mouseY >= rowY && mouseY <= rowY + 28) {
                    selectedTab = TAB_OVERVIEW;
                    selectedGameTab = 0;
                    lookup(names.get(i));
                    return;
                }
                rowY += 34;
            }
        }
    }

    private void handleStatCardClick(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        if (selectedGameTab == 3) {
            PlayerStats.DuelsModeStats clicked = duelsModeAtPosition(left, top, right, bottom, mouseX, mouseY);
            if (clicked != null) {
                openChatLine(new StatLine("Duels", clicked.getName(), clicked.getChatSummary()));
            }
            return;
        }
        if (selectedGameTab == 1 || selectedGameTab == 2) {
            String category = selectedCategory();
            PerformanceModeRow clicked = performanceModeAtPosition(category, left, top, right, bottom, mouseX, mouseY);
            if (clicked != null) {
                openChatLine(new StatLine(category, clicked.name, clicked.getChatSummary(category)));
            }
            return;
        }
        List<StatLine> lines = getSelectedLines();
        if (selectedGameTab == 4) {
            if (extraModePicker) {
                selectExtraModeAtPosition(left, top, right, bottom, mouseX, mouseY);
                return;
            }
            ExtraModePresentation presentation = getExtraModePresentation();
            ExtraModeLayout layout = getExtraModeLayout(presentation);
            int contentTop = top + 86;
            int viewportTop = contentTop;
            int scrollTop = contentTop - scrollOffset;
            StatLine clicked = presentation.table == null ? null
                    : extraModeStatAtPosition(presentation.table, left, scrollTop + layout.tableTop, right, bottom,
                            viewportTop, mouseX, mouseY);
            if (clicked == null && !presentation.summary.isEmpty()) {
                clicked = statAtGridPosition(presentation.summary, left, scrollTop + layout.summaryGridTop, right,
                        viewportTop, bottom, mouseX, mouseY);
            }
            for (int i = 0; clicked == null && i < presentation.additionalGroups.size(); i++) {
                clicked = statAtGridPosition(presentation.additionalGroups.get(i).lines, left,
                        scrollTop + layout.additionalGridTops.get(i), right, viewportTop, bottom, mouseX, mouseY);
            }
            if (clicked != null) {
                openChatLine(clicked);
            }
            return;
        }
        int gridTop = top + (selectedGameTab == 0 ? 112 : 86) - scrollOffset;
        int viewportTop = top + (selectedGameTab == 0 ? 106 : 78);
        StatLine clicked = statAtGridPosition(lines, left, gridTop, right, viewportTop, bottom, mouseX, mouseY);
        if (clicked != null) {
            openChatLine(clicked);
        }
    }

    private void selectExtraModeAtPosition(int left, int top, int right, int bottom, int mouseX, int mouseY) {
        List<Map.Entry<String, List<StatLine>>> groups = extraModeEntries();
        int gap = 8;
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int columns = 3;
        int tileWidth = (innerRight - innerLeft - gap * (columns - 1)) / columns;
        int tileHeight = 34;
        int rowStep = 42;
        int gridTop = top + 105 - scrollOffset;
        for (int i = 0; i < groups.size(); i++) {
            int column = i % columns;
            int row = i / columns;
            int x = innerLeft + column * (tileWidth + gap);
            int y = gridTop + row * rowStep;
            if (y >= top + 98 && y + tileHeight <= bottom - 8 && mouseX >= x && mouseX <= x + tileWidth && mouseY >= y
                    && mouseY <= y + tileHeight) {
                selectedExtraModeIndex = i;
                extraModePicker = false;
                scrollOffset = 0;
                return;
            }
        }
    }

    private PerformanceModeRow performanceModeAtPosition(String category, int left, int top, int right, int bottom,
            int mouseX, int mouseY) {
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int rowsTop = top + DUELS_ROWS_TOP;
        if (mouseX < innerLeft || mouseX > innerRight) {
            return null;
        }
        List<PerformanceModeRow> rows = getPerformanceTableRows(category);
        for (int i = 0; i < rows.size(); i++) {
            int rowY = rowsTop + i * DUELS_ROW_HEIGHT - scrollOffset;
            if (rowY >= rowsTop && rowY + DUELS_ROW_HEIGHT <= bottom - 8 && mouseY >= rowY
                    && mouseY <= rowY + DUELS_ROW_HEIGHT) {
                return rows.get(i);
            }
        }
        return null;
    }

    private PlayerStats.DuelsModeStats duelsModeAtPosition(int left, int top, int right, int bottom, int mouseX,
            int mouseY) {
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int rowsTop = top + DUELS_ROWS_TOP;
        if (mouseX < innerLeft || mouseX > innerRight) {
            return null;
        }
        List<PlayerStats.DuelsModeStats> rows = getDuelsTableRows();
        for (int i = 0; i < rows.size(); i++) {
            int rowY = rowsTop + i * DUELS_ROW_HEIGHT - scrollOffset;
            if (rowY >= rowsTop && rowY + DUELS_ROW_HEIGHT <= bottom - 8 && mouseY >= rowY
                    && mouseY <= rowY + DUELS_ROW_HEIGHT) {
                return rows.get(i);
            }
        }
        return null;
    }

    private StatLine statAtGridPosition(List<StatLine> lines, int left, int top, int right, int viewportTop, int bottom,
            int mouseX, int mouseY) {
        int gap = 8;
        int innerLeft = left + 12;
        int innerRight = right - 12;
        int cardWidth = (innerRight - innerLeft - gap * (GRID_COLUMNS - 1)) / GRID_COLUMNS;
        for (int i = 0; i < lines.size(); i++) {
            int column = i % GRID_COLUMNS;
            int row = i / GRID_COLUMNS;
            int cardX = innerLeft + column * (cardWidth + gap);
            int cardY = top + row * GRID_ROW_HEIGHT;
            if (cardY < viewportTop || cardY + GRID_CARD_HEIGHT > bottom - 8) {
                continue;
            }
            if (mouseX >= cardX && mouseX <= cardX + cardWidth && mouseY >= cardY
                    && mouseY <= cardY + GRID_CARD_HEIGHT) {
                return lines.get(i);
            }
        }
        return null;
    }

    private List<StatLine> getSelectedLines() {
        if (selectedGameTab == 0) {
            List<StatLine> lines = new ArrayList<StatLine>();
            for (StatLine line : currentStats.getGeneralStats()) {
                if (!"Rank".equals(line.getLabel()) && !"First Login".equals(line.getLabel())
                        && !"Last Login".equals(line.getLabel()) && !"UUID".equals(line.getLabel())
                        && !"Network Level".equals(line.getLabel()) && !"Network XP".equals(line.getLabel())) {
                    lines.add(line);
                }
            }
            return lines;
        }
        if (selectedGameTab == 4) {
            return new ArrayList<StatLine>();
        }
        return statsForCategory(selectedCategory());
    }

    private void openChatLine(StatLine line) {
        mc.displayGuiScreen(new GuiChat(line.toChatLine(currentStats.getName())));
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parentScreen);
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN && searchField.isFocused()) {
            lookup(searchField.getText().trim());
            return;
        }
        if (searchField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int direction = wheel > 0 ? -1 : 1;
        if (selectedTab == TAB_OVERVIEW && currentStats != null) {
            int top = panelY() + OVERVIEW_TOP;
            int bottom = panelY() + panelHeight() - 48;
            int step = selectedGameTab == 4 && !extraModePicker ? EXTRA_TABLE_ROW_HEIGHT : 36;
            scrollOffset = Math.max(0, Math.min(maxOverviewScroll(top, bottom), scrollOffset + direction * step));
        } else if (selectedTab == TAB_HISTORY || selectedTab == TAB_FAVORITES) {
            int count = selectedTab == TAB_HISTORY ? HypixelAtlas.playerStore.getHistory().size()
                    : HypixelAtlas.playerStore.getFavorites().size();
            int visible = Math.max(0, (panelHeight() - 168) / 34);
            scrollOffset = Math.max(0, Math.min(Math.max(0, count - visible), scrollOffset + direction));
        }
    }

    private int maxOverviewScroll(int top, int bottom) {
        int contentHeight;
        if (selectedGameTab == 0) {
            contentHeight = 112 + getGridContentHeight(getSelectedLines());
        } else if (selectedGameTab == 1 || selectedGameTab == 2) {
            contentHeight = DUELS_ROWS_TOP + getPerformanceTableRows(selectedCategory()).size() * DUELS_ROW_HEIGHT;
        } else if (selectedGameTab == 3) {
            contentHeight = DUELS_ROWS_TOP + getDuelsTableRows().size() * DUELS_ROW_HEIGHT;
        } else if (selectedGameTab == 4) {
            if (extraModePicker) {
                int rows = (extraModeEntries().size() + 2) / 3;
                contentHeight = 105 + rows * 42;
            } else {
                contentHeight = 86 + getExtraModeLayout(getExtraModePresentation()).contentHeight;
            }
        } else {
            contentHeight = 86 + getGridContentHeight(getSelectedLines());
        }
        int maxScroll = Math.max(0, contentHeight - (bottom - top - 8));
        if (selectedGameTab == 4 && !extraModePicker && maxScroll > 0) {
            maxScroll = ((maxScroll + EXTRA_TABLE_ROW_HEIGHT - 1) / EXTRA_TABLE_ROW_HEIGHT) * EXTRA_TABLE_ROW_HEIGHT;
        }
        return maxScroll;
    }

    private static final class ExtraModePresentation {
        private final List<StatLine> summary = new ArrayList<StatLine>();
        private final List<ExtraModeStatGroup> additionalGroups = new ArrayList<ExtraModeStatGroup>();
        private ExtraModeTable table;
    }

    private static final class ExtraModeLayout {
        private final List<Integer> additionalHeadingTops = new ArrayList<Integer>();
        private final List<Integer> additionalGridTops = new ArrayList<Integer>();
        private int summaryHeadingTop;
        private int summaryGridTop;
        private int tableHeadingTop;
        private int tableTop;
        private int contentHeight;
    }

    private static final class ExtraModeCandidate {
        private final String key;
        private final String modeName;
        private final Map<String, StatLine> metrics = new LinkedHashMap<String, StatLine>();
        private final Map<String, String> metricLabels = new LinkedHashMap<String, String>();

        private ExtraModeCandidate(String key, String modeName) {
            this.key = key;
            this.modeName = modeName;
        }

        private void addMetric(String metric, StatLine line) {
            String key = metric.toLowerCase(Locale.US).replaceAll("[^a-z0-9/]+", " ").replaceAll("\\s+", " ").trim();
            if (!metrics.containsKey(key)) {
                metrics.put(key, line);
                metricLabels.put(key, metric);
            }
        }
    }

    private static final class ExtraModeFamily {
        private final Map<String, ExtraModeCandidate> rows = new LinkedHashMap<String, ExtraModeCandidate>();

        private void add(ExtraModeCandidate candidate) {
            if (!rows.containsKey(candidate.key)) {
                rows.put(candidate.key, candidate);
            }
        }

        private int metricOverlap(ExtraModeCandidate candidate) {
            Set<String> metrics = new HashSet<String>();
            for (ExtraModeCandidate row : rows.values()) {
                metrics.addAll(row.metrics.keySet());
            }
            int overlap = 0;
            for (String metric : candidate.metrics.keySet()) {
                if (metrics.contains(metric)) {
                    overlap++;
                }
            }
            return overlap;
        }

        private int getCommonMetricCount() {
            Map<String, Integer> frequencies = new LinkedHashMap<String, Integer>();
            for (ExtraModeCandidate row : rows.values()) {
                for (String metric : row.metrics.keySet()) {
                    Integer count = frequencies.get(metric);
                    frequencies.put(metric, count == null ? 1 : count + 1);
                }
            }
            int common = 0;
            for (Integer count : frequencies.values()) {
                if (count >= 2) {
                    common++;
                }
            }
            return common;
        }
    }

    private static final class ExtraModeStatGroup {
        private final String name;
        private final List<StatLine> lines;

        private ExtraModeStatGroup(String name, List<StatLine> lines) {
            this.name = name;
            this.lines = lines;
        }
    }

    private static final class ExtraModeTableColumn {
        private final String key;
        private final String label;

        private ExtraModeTableColumn(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    private static final class ExtraModeTable {
        private final String title;
        private final List<ExtraModeTableColumn> columns;
        private final List<ExtraModeTableRow> rows;

        private ExtraModeTable(String title, List<ExtraModeTableColumn> columns, List<ExtraModeTableRow> rows) {
            this.title = title;
            this.columns = columns;
            this.rows = rows;
        }
    }

    private static final class ExtraModeTableRow {
        private final String name;
        private final Map<String, StatLine> values;

        private ExtraModeTableRow(String name, Map<String, StatLine> values) {
            this.name = name;
            this.values = values;
        }

        private StatLine firstStat() {
            return values.isEmpty() ? null : values.values().iterator().next();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private int panelWidth() {
        return Math.min(900, width - 32);
    }

    private int panelHeight() {
        return Math.min(560, height - 32);
    }

    private int panelX() {
        return (width - panelWidth()) / 2;
    }

    private int panelY() {
        return (height - panelHeight()) / 2;
    }
}
