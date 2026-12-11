package com.thirdwick.hypixelatlas.data;

public class StatLine {
    private final String category;
    private final String label;
    private final String value;

    public StatLine(String category, String label, String value) {
        this.category = category;
        this.label = label;
        this.value = value;
    }

    public String getCategory() {
        return category;
    }

    public String getLabel() {
        return label;
    }

    public String getValue() {
        return value;
    }

    public String toChatLine(String playerName) {
        String identity = com.thirdwick.hypixelatlas.config.HypixelAtlasConfig.includePlayerNameInChat
                ? playerName + " - "
                : "";
        return "\u00a7b[Atlas] \u00a7f" + identity + category + " " + label + ": " + value;
    }
}
