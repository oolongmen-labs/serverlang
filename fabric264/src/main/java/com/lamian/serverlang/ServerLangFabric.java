package com.lamian.serverlang;

import net.fabricmc.api.ModInitializer;

/** Fabric entry point for 26.4.x. All logic lives in {@link ServerLang}. */
public final class ServerLangFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerLang.init();
    }
}
