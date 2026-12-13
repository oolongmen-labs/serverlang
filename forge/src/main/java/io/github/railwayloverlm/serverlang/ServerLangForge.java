package io.github.railwayloverlm.serverlang;

import net.minecraftforge.fml.common.Mod;

/** Forge entry point. All logic lives in {@link ServerLang}. */
@Mod(ServerLang.MOD_ID)
public final class ServerLangForge {
    public ServerLangForge() {
        ServerLang.init();
    }
}
