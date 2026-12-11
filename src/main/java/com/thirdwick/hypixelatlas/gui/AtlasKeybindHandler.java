package com.thirdwick.hypixelatlas.gui;

import com.thirdwick.hypixelatlas.HypixelAtlas;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public class AtlasKeybindHandler {
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HypixelAtlas.config == null
                || Minecraft.getMinecraft().currentScreen != null) {
            return;
        }
        if (HypixelAtlas.config.openAtlasKey.isActive()) {
            HypixelAtlas.config.openAtlasKey.run();
        }
    }
}
