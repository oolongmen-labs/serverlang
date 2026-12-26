package com.lamian.serverlang;

import com.lamian.serverlang.command.ServerLangCommand;
import com.lamian.serverlang.config.ServerLangConfig;
import com.lamian.serverlang.console.WindowsConsoleCheck;
import com.lamian.serverlang.lang.LanguageStore;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point of ServerLang, shared by every platform.
 *
 * <p>ServerLang localizes what the dedicated server console prints. Vanilla command feedback is
 * captured at {@code MinecraftServer#sendMessage(Text)} and rendered through a translation table
 * that is bundled with the mod, extendable by other mods through {@link
 * com.lamian.serverlang.api.ServerLangApi}.
 *
 * <p>Loader specific entry points call {@link #init()}; this class itself names no loader API.
 */
public final class ServerLang {
    public static final String MOD_ID = "serverlang";
    public static final Logger LOGGER = LoggerFactory.getLogger("ServerLang");

    private static ServerLangConfig config = new ServerLangConfig();
    private static volatile boolean active;

    private ServerLang() {}

    /** Called once from the loader specific entry point. */
    public static void init() {
        // The mod targets dedicated servers. On a client we stay passive so that an integrated
        // server never gets its console rewritten.
        active = Platform.getEnvironment() == Env.SERVER;
        if (!active) {
            LOGGER.info("ServerLang: client environment detected, console localization stays disabled");
            return;
        }
        config = ServerLangConfig.load();
        LanguageStore.get().reload();
        // Windows only: report a console code page / JVM encoding mismatch. Reports, never changes.
        WindowsConsoleCheck.run();
        CommandRegistrationEvent.EVENT.register(
                (dispatcher, registryAccess, environment) -> ServerLangCommand.register(dispatcher));
        LOGGER.info(
                "ServerLang loaded: console language = {} (fallback = {}, {} available)",
                config.language,
                config.fallbackLanguage,
                LanguageStore.get().languages().size());
    }

    /** Whether console localization is active (dedicated server only). */
    public static boolean isActive() {
        return active;
    }

    /** The live configuration instance. Never {@code null}. */
    public static ServerLangConfig config() {
        return config;
    }
}