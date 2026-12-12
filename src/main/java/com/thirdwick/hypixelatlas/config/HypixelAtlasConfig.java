package com.thirdwick.hypixelatlas.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.KeyBind;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import com.thirdwick.hypixelatlas.HypixelAtlas;
import com.thirdwick.hypixelatlas.gui.StatsLookupScreen;
import net.minecraft.client.Minecraft;

public class HypixelAtlasConfig extends Config {
    @Text(name = "Hypixel API key", category = "API", description = "Stored locally in OneConfig settings. Keep your key and config file private.")
    public static String apiKey = "";

    @Slider(name = "Lookup history size", category = "Lookup", min = 10, max = 100, step = 10)
    public static int historyLimit = 50;

    @Switch(name = "Include player name in copied lines", category = "Lookup")
    public static boolean includePlayerNameInChat = true;

    @Button(name = "Player lookup", text = "OPEN ATLAS", description = "Open the Hypixel Atlas player lookup window.", category = "Lookup")
    public void openAtlas() {
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.displayGuiScreen(new StatsLookupScreen(minecraft.currentScreen));
    }

    @KeyBind(name = "Open Atlas GUI", description = "Open the Hypixel Atlas player lookup window.", category = "Lookup")
    public OneKeyBind openAtlasKey = new OneKeyBind();

    @KeyBind(name = "Lookup targeted player", description = "Hold this key while clicking a player to look them up.", category = "Target lookup")
    public OneKeyBind lookupTargetKey = new OneKeyBind();

    @Dropdown(name = "Target click button", options = {"Right click", "Left click"},
            description = "Mouse button used while holding Lookup targeted player.", category = "Target lookup")
    public static int targetClickButton = 0;

    @Switch(name = "Lookup player on key tap", category = "Target lookup",
            description = "Also look up the player you are aiming at when you tap and release the target keybind.")
    public static boolean lookupTargetOnKeyPress = false;

    public HypixelAtlasConfig() {
        super(new Mod(HypixelAtlas.NAME, ModType.UTIL_QOL), HypixelAtlas.MOD_ID + ".json");
        initialize();
        openAtlasKey.setRunnable(new Runnable() {
            @Override
            public void run() {
                Minecraft.getMinecraft().displayGuiScreen(new StatsLookupScreen());
            }
        });
    }
}
