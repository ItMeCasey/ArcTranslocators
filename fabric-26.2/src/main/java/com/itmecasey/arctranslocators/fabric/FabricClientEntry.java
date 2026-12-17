package com.itmecasey.arctranslocators.fabric;

import com.itmecasey.arctranslocators.client.TranslocatorsClient;
import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TranslocatorsClient.init();
        if (System.getenv("ARCTRANSLOCATORS_TOUR") != null) {
            FabricEntry.dev("Tour");
        }
    }
}
