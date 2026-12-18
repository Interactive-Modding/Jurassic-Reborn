package net.vit.jurassicreborn.releasetest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.File;

/** Capture the real game framebuffer without moving the user's focus. */
final class ClientRenderChecks {
    private static int titleTicks;
    private static boolean captured;

    static void install() {
        NeoForge.EVENT_BUS.addListener(ClientRenderChecks::afterTick);
    }

    private static void afterTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (captured || client.getOverlay() != null
                || !(client.screen instanceof TitleScreen) || ++titleTicks < 20) return;
        captured = true;
        Screenshot.grab(client.gameDirectory, "release-resource-check.png", client.getMainRenderTarget(), message -> {
            File image = new File(client.gameDirectory, "screenshots/release-resource-check.png");
            if (!image.isFile()) throw new IllegalStateException("Client frame capture failed: " + message.getString());
            System.out.println("JR_CLIENT_RENDER_CHECK_OK " + image.getName());
        });
    }
}
