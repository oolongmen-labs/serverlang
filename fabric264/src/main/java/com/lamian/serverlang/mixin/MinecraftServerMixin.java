package com.lamian.serverlang.mixin;

import com.lamian.serverlang.ServerLang;
import com.lamian.serverlang.config.ServerLangConfig;
import com.lamian.serverlang.lang.MessageResolver;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Localizes everything the console prints through the command output chain.
 *
 * <p>Vanilla implements {@code MinecraftServer#sendSystemMessage(Component)} as {@code
 * LOGGER.info(component.getString())}, and the console command source routes every feedback and
 * error message through it. Rendering the component ourselves first keeps the log line format
 * identical (same logger, same layout) while replacing the text.
 *
 * <p>26.4.x flavour: {@code sendMessage(Text)} became {@code sendSystemMessage(Component)} when the
 * game switched to official names.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Shadow @Final private static Logger LOGGER;

    @Inject(
            method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void serverlang$localizeConsoleOutput(Component message, CallbackInfo ci) {
        if (!ServerLang.isActive()) {
            return;
        }
        ServerLangConfig config = ServerLang.config();
        if (config == null || !config.translateVanillaCommandFeedback || message == null) {
            return;
        }
        String resolved;
        try {
            resolved = MessageResolver.resolve(message, config.language);
        } catch (Throwable throwable) {
            // Never break command execution because a translation failed.
            ServerLang.LOGGER.warn("Failed to localize console output, keeping original text", throwable);
            return;
        }
        if (resolved.isEmpty()) {
            return;
        }
        LOGGER.info(resolved);
        ci.cancel();
    }
}
