package com.itmecasey.arctranslocators.neoforge;

import com.itmecasey.arctranslocators.ArcTranslocators;
import com.itmecasey.arctranslocators.ModInfo;
import com.itmecasey.arctranslocators.client.TranslocatorsClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(ModInfo.ID)
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        ArcTranslocators.init(net.neoforged.fml.loading.FMLPaths.GAMEDIR.get());
        boolean client = FMLEnvironment.getDist() == Dist.CLIENT;
        if (client) {
            TranslocatorsClient.init();
        }
        if (System.getenv("MOD_SELFTEST") != null) {
            dev("SelfTest");
        }
        if (client && System.getenv("ARCTRANSLOCATORS_TOUR") != null) {
            dev("Tour");
        }
    }

    /** The self test and the client tour only exist in builds made with -PdevTools. */
    private static void dev(String name) {
        try {
            Class.forName("com.itmecasey.arctranslocators.neoforge.dev." + name).getMethod("install").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + " is not in this build (run with -PdevTools)", e);
        }
    }
}
