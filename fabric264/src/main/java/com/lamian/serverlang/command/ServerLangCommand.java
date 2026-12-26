package com.lamian.serverlang.command;

import com.lamian.serverlang.ServerLang;
import com.lamian.serverlang.lang.LanguageStore;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** {@code /serverlang} — inspect and switch the console language. */
public final class ServerLangCommand {
    /**
     * 26.4 dropped {@code SharedSuggestionProvider} in favour of {@code SuggestionContext}, and
     * fabric-command-api-v2 only accepts its own suggestion wrappers, so this is a server-only
     * custom suggestion wrapped back into brigadier form.
     */
    private static final SuggestionProvider<CommandSourceStack> LANGUAGE_SUGGESTIONS =
            SuggestionProviders.serverOnly((server, context, builder) ->
                    SuggestionContext.suggest(LanguageStore.get().languages(), builder));

    private ServerLangCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Vanilla replaced numeric permission levels with a permission set; level 2 is the
        // "gamemaster" tier, which is what /serverlang used to require.
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("serverlang")
                // 26.4 checks permissions through a PermissionCheck object; a raw lambda is rejected by
                // fabric-command-api-v2, so use vanilla's own helper for the gamemaster level.
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(ServerLangCommand::status)
                .then(Commands.literal("status").executes(ServerLangCommand::status))
                .then(Commands.literal("list").executes(ServerLangCommand::list))
                .then(Commands.literal("missing").executes(ServerLangCommand::missing))
                .then(Commands.literal("reload").executes(ServerLangCommand::reload))
                .then(Commands.literal("set")
                        .then(Commands.argument("language", StringArgument.word())
                                .suggests(LANGUAGE_SUGGESTIONS)
                                .executes(ServerLangCommand::set)));
        dispatcher.register(root);
    }

    private static void reply(CommandSourceStack source, String key, Object... args) {
        source.sendSuccess(() -> Component.translatable(key, args), false);
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        LanguageStore store = LanguageStore.get();
        String language = ServerLang.config().language;
        reply(
                source,
                "serverlang.command.status",
                language,
                store.size(language),
                ServerLang.config().fallbackLanguage,
                store.languages().size());
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        List<String> languages = LanguageStore.get().languages();
        reply(source, "serverlang.command.list", String.join(", ", languages));
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String requested = StringArgument.getString(context, "language");
        LanguageStore store = LanguageStore.get();
        if (!store.isKnownLanguage(requested)) {
            source.sendFailure(Component.translatable("serverlang.command.unknown_language", requested));
            return 0;
        }
        String canonical = store.canonical(requested);
        ServerLang.config().language = canonical;
        ServerLang.config().save();
        reply(source, "serverlang.command.set", canonical, store.size(canonical));
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        LanguageStore.get().reload();
        reply(context.getSource(), "serverlang.command.reload", LanguageStore.get().languages().size());
        return 1;
    }

    private static int missing(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        LanguageStore store = LanguageStore.get();
        Set<String> missing = store.missingKeys();
        Set<String> fallback = store.fallbackKeys();
        if (missing.isEmpty() && fallback.isEmpty()) {
            reply(source, "serverlang.command.missing.none");
            return 1;
        }
        if (!missing.isEmpty()) {
            reply(source, "serverlang.command.missing.some", missing.size(), sample(missing));
        }
        if (!fallback.isEmpty()) {
            reply(
                    source,
                    "serverlang.command.missing.fallback",
                    fallback.size(),
                    ServerLang.config().fallbackLanguage,
                    sample(fallback));
        }
        return 1;
    }

    private static String sample(Set<String> keys) {
        List<String> sorted = new ArrayList<>(keys);
        sorted.sort(String::compareTo);
        return String.join(", ", sorted.subList(0, Math.min(10, sorted.size())));
    }
}
