package com.itmecasey.arctranslocators.forge;

import com.itmecasey.arctranslocators.ArcTranslocators;
import com.itmecasey.arctranslocators.ModInfo;
import com.itmecasey.arctranslocators.client.TranslocatorsClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(ModInfo.ID)
public final class ForgeEntry {
    public ForgeEntry(FMLJavaModLoadingContext context) {
        ArcTranslocators.init(FMLPaths.GAMEDIR.get());
        boolean client = FMLEnvironment.dist == Dist.CLIENT;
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
            Class.forName("com.itmecasey.arctranslocators.forge.dev." + name).getMethod("install").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + " is not in this build (run with -PdevTools)", e);
        }
    }
}
