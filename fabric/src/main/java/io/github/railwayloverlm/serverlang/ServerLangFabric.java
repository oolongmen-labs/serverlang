package io.github.railwayloverlm.serverlang;

import net.fabricmc.api.ModInitializer;

/** Fabric entry point. All logic lives in {@link ServerLang}. */
public final class ServerLangFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerLang.init();
    }
}
