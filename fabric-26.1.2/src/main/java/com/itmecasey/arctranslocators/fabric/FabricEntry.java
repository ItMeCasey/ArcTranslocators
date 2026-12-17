package com.itmecasey.arctranslocators.fabric;

import com.itmecasey.arctranslocators.ArcTranslocators;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricEntry implements ModInitializer {
    @Override
    public void onInitialize() {
        ArcTranslocators.init(FabricLoader.getInstance().getGameDir());
        if (System.getenv("MOD_SELFTEST") != null) {
            dev("SelfTest");
        }
    }

    /** The self test and the client tour only exist in builds made with -PdevTools. */
    static void dev(String name) {
        try {
            Class.forName("com.itmecasey.arctranslocators.fabric.dev." + name).getMethod("install").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + " is not in this build (run with -PdevTools)", e);
        }
    }
}
