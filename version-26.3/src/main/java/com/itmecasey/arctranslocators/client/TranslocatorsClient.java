package com.itmecasey.arctranslocators.client;

import com.itmecasey.arctranslocators.Menus;
import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.plate.PulsePayload;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;

/** The client half of the mod. Call it on the client only. */
public final class TranslocatorsClient {
    private TranslocatorsClient() {
    }

    public static void init() {
        BarelyCoreClient.screen(Menus.PLATE, PlateScreen::new);
        BarelyCoreClient.blockEntityRenderer(ModContent::plateType, context -> new PlateRenderer());
        CurvedBeams.install();
        BarelyCoreClient.tick(Beams::tick);
        PulsePayload.handler = Beams::pulse;
        com.itmecasey.arctranslocators.item.GuideBookItem.opener =
                () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new GuideScreen());
    }
}
