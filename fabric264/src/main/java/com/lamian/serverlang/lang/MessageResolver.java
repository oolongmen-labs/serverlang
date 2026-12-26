package com.lamian.serverlang.lang;

import com.lamian.serverlang.ServerLang;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.Optional;

/**
 * Turns a {@link Component} tree into a plain string in the requested language.
 *
 * <p>Translatable contents are resolved against {@link LanguageStore}; everything else is rendered
 * literally. Vanilla's own server-side resolution is only used when nothing at all is known about a
 * key, so a missing translation degrades to the original text instead of a raw key.
 *
 * <p>26.4.x flavour: the same logic as the 1.20.1 build, against the official names the unobfuscated
 * jar ships with ({@code Text} is {@code Component}, {@code getContent} is {@code getContents}).
 */
public final class MessageResolver {
    private static final int MAX_DEPTH = 32;

    private MessageResolver() {}

    public static String resolve(Component component) {
        return resolve(component, ServerLang.config().language);
    }

    public static String resolve(Component component, String language) {
        if (component == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        append(component, language, out, 0);
        return out.toString();
    }

    private static void append(Component component, String language, StringBuilder out, int depth) {
        if (component == null) {
            return;
        }
        if (depth > MAX_DEPTH) {
            out.append(component.getString());
            return;
        }

        ComponentContents contents = component.getContents();
        if (contents instanceof TranslatableContents translatable) {
            out.append(resolveTranslatable(translatable, language));
        } else if (contents instanceof PlainTextContents literal) {
            out.append(literal.text());
        } else {
            // 26.4 renamed the visit entry point: contents are walked without an iteration bound.
            contents.visitUnbounded(
                    (style, string) -> {
                        out.append(string);
                        return Optional.empty();
                    },
                    Style.EMPTY);
        }

        for (Component sibling : component.getSiblings()) {
            append(sibling, language, out, depth + 1);
        }
    }

    private static String resolveTranslatable(TranslatableContents content, String language) {
        String key = content.getKey();
        Object[] args = content.getArgs();

        // Order matters: the requested language, then dynamic providers, then the fallback
        // language. Providers sit before the fallback so a mod can still override a vanilla key
        // for a language that does not translate it.
        LanguageStore store = LanguageStore.get();
        String pattern = store.patternIn(language, key);
        if (pattern == null) {
            pattern = store.providerTranslate(key, language, args);
        }
        if (pattern == null) {
            pattern = store.fallbackPattern(language, key);
        }
        if (pattern != null) {
            return format(pattern, args, language);
        }

        // Nothing knows this key: ask the game's own language table before giving up. This is what
        // keeps keys a newer Minecraft added (not yet in our bundled files) readable in English
        // instead of being printed as a raw key.
        String vanilla = Language.getInstance().has(key) ? Language.getInstance().getOrDefault(key) : null;
        if (vanilla != null) {
            LanguageStore.get().noteMissing(key);
            return format(vanilla, args, language);
        }

        // Still nothing: keep vanilla behaviour instead of inventing text.
        LanguageStore.get().noteMissing(key);
        if (ServerLang.config().logMissingKeys) {
            ServerLang.LOGGER.info("No translation for key '{}' in {} (keeping original text)", key, language);
        }
        String fallback = content.getFallback();
        if (fallback != null) {
            return format(fallback, args, language);
        }
        return format(key, new Object[0], language);
    }

    /**
     * Formats a translation pattern. Only {@code %s}, {@code %N$s} and {@code %%} are used by
     * Minecraft's language files, so the formatter stays deliberately small instead of relying on
     * {@link String#format} (which would break on mismatched argument types).
     */
    public static String format(String pattern, Object[] args, String language) {
        if (pattern == null) {
            return "";
        }
        if (args == null || args.length == 0) {
            return pattern.replace("%%", "%");
        }
        StringBuilder out = new StringBuilder(pattern.length() + 32);
        int next = 0;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c != '%' || i + 1 >= pattern.length()) {
                out.append(c);
                continue;
            }
            char spec = pattern.charAt(i + 1);
            if (spec == '%') {
                out.append('%');
                i++;
                continue;
            }
            if (spec == 's') {
                out.append(next < args.length ? stringify(args[next], language) : "%s");
                next++;
                i++;
                continue;
            }
            // %N$s — positional argument
            int digitsEnd = i + 1;
            while (digitsEnd < pattern.length() && Character.isDigit(pattern.charAt(digitsEnd))) {
                digitsEnd++;
            }
            if (digitsEnd > i + 1
                    && digitsEnd + 1 < pattern.length()
                    && pattern.charAt(digitsEnd) == '$'
                    && pattern.charAt(digitsEnd + 1) == 's') {
                int index = Integer.parseInt(pattern.substring(i + 1, digitsEnd)) - 1;
                out.append(index >= 0 && index < args.length ? stringify(args[index], language) : "");
                i = digitsEnd + 1;
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private static String stringify(Object arg, String language) {
        if (arg instanceof Component component) {
            return resolve(component, language);
        }
        return String.valueOf(arg);
    }
}
