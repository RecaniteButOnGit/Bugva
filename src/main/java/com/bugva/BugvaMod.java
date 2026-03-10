package com.bugva;

import net.fabricmc.api.ModInitializer;

public class BugvaMod implements ModInitializer {
    @Override
    public void onInitialize() {
        TickFreezeBug.init();
        LagBackBug.init();
        GhostBlockBug.init();
        MineLagBug.init();
        ElytraVoidBug.init();
    }
}
