package com.thirdwick.hypixelatlas.gui;

import com.thirdwick.hypixelatlas.HypixelAtlas;
import com.thirdwick.hypixelatlas.config.HypixelAtlasConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public class AtlasKeybindHandler {
    private boolean targetKeyWasDown;
    private String pendingTargetName;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HypixelAtlas.config == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.currentScreen != null || minecraft.thePlayer == null || minecraft.theWorld == null) {
            resetTargetKeyState();
            return;
        }
        if (HypixelAtlas.config.openAtlasKey.isActive()) {
            HypixelAtlas.config.openAtlasKey.run();
        }

        boolean targetKeyDown = HypixelAtlas.config.lookupTargetKey.isActive();
        if (targetKeyDown && !targetKeyWasDown && HypixelAtlasConfig.lookupTargetOnKeyPress) {
            pendingTargetName = getTargetPlayerName(minecraft);
        } else if (!targetKeyDown && targetKeyWasDown) {
            if (HypixelAtlasConfig.lookupTargetOnKeyPress && pendingTargetName != null) {
                runLookup(minecraft.thePlayer, pendingTargetName);
            }
            pendingTargetName = null;
        }
        targetKeyWasDown = targetKeyDown;
    }

    @SubscribeEvent
    public void onMouseInput(MouseEvent event) {
        if (HypixelAtlas.config == null || event.button < 0 || !event.buttonstate
                || event.button != configuredMouseButton()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.currentScreen != null || minecraft.thePlayer == null || minecraft.theWorld == null
                || !HypixelAtlas.config.lookupTargetKey.isActive()) {
            return;
        }
        String targetName = getTargetPlayerName(minecraft);
        if (targetName != null) {
            pendingTargetName = null;
            runLookup(minecraft.thePlayer, targetName);
        }
    }

    private int configuredMouseButton() {
        return HypixelAtlasConfig.targetClickButton == 1 ? 0 : 1;
    }

    private String getTargetPlayerName(Minecraft minecraft) {
        MovingObjectPosition hit = minecraft.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY
                || !(hit.entityHit instanceof EntityPlayer) || hit.entityHit == minecraft.thePlayer) {
            return null;
        }
        String name = ((EntityPlayer) hit.entityHit).getName();
        return name != null && name.matches("[A-Za-z0-9_]{1,16}") ? name : null;
    }

    private void runLookup(EntityPlayerSP player, String playerName) {
        if (player != null && playerName != null) {
            ClientCommandHandler.instance.executeCommand(player, "/hstats " + playerName);
        }
    }

    private void resetTargetKeyState() {
        targetKeyWasDown = false;
        pendingTargetName = null;
    }
}
