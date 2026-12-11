package com.thirdwick.hypixelatlas;

import com.thirdwick.hypixelatlas.api.HypixelApiClient;
import com.thirdwick.hypixelatlas.command.HypixelStatsCommand;
import com.thirdwick.hypixelatlas.config.HypixelAtlasConfig;
import com.thirdwick.hypixelatlas.data.PlayerStore;
import com.thirdwick.hypixelatlas.gui.AtlasKeybindHandler;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

@Mod(modid = HypixelAtlas.MOD_ID, name = HypixelAtlas.NAME, version = HypixelAtlas.VERSION, clientSideOnly = true)
public class HypixelAtlas {
    public static final String MOD_ID = "hypixelatlas";
    public static final String NAME = "Hypixel Atlas";
    public static final String VERSION = "1.0.0";

    public static HypixelAtlasConfig config;
    public static PlayerStore playerStore;
    public static HypixelApiClient apiClient;

    @Mod.EventHandler
    public void onInitialize(FMLInitializationEvent event) {
        config = new HypixelAtlasConfig();
        playerStore = new PlayerStore();
        apiClient = new HypixelApiClient();
        ClientCommandHandler.instance.registerCommand(new HypixelStatsCommand());
        MinecraftForge.EVENT_BUS.register(new AtlasKeybindHandler());
    }
}
