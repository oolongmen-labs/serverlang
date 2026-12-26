# ServerLang

[中文说明](README.zh-CN.md)

Server-side console localization for Minecraft **1.20.1** (Fabric + Forge from one source tree) and **26.4.x** (Fabric).

Tell the server console to speak Chinese — or any other language — with one command. Vanilla command feedback, argument errors and the bundled console messages are printed in the selected language; anything without a translation keeps its original English text. Other mods can plug their own keys in through a small public API.

## Documentation

| Document | What it covers | When to read it |
| --- | --- | --- |
| [docs/COMMANDS.md](docs/COMMANDS.md) | Every command and subcommand with its exact output, side effects and tab completion | When you need the exact syntax or want to know what a subcommand writes to disk |
| [docs/STATUS.md](docs/STATUS.md) | Every chain split into artifact → transport → consumer, with a status per link and the list of things only a real client can verify | Before a test session, after changing a feature, or when you need to know how far a chain actually got |
| [docs/ARCHITECTURY.md](docs/ARCHITECTURY.md) | How one source tree builds both loaders: project layout, the three loader-specific call sites, refmap/`MixinConfigs` requirements, the 26.4 nested build, version matrix and the real-run evidence | When touching the build, adding a platform, or wondering why the Forge jar or the 26.4 jar behaves differently |
| [docs/WINDOWS.md](docs/WINDOWS.md) | Chinese on the Windows console: telling boxes/`???` (font) from mojibake (code page vs JVM encoding), the `start.bat` recipes per JDK, and what the startup self-check reports | When Chinese text on a Windows server console looks wrong, or when writing a `start.bat` |

## What it does

- Captures everything routed through the server command output chain (`MinecraftServer#sendMessage(Text)`), which is where `/help`, `/tp`, `/give`, `/execute`, argument errors and command errors all end up.
- Renders translatable components with a translation table layered as **API registrations → `config/serverlang/lang/*.json` → bundled language files**, then dynamic translation providers, then the fallback language, then the raw key.
- Keeps the log line format untouched: the same logger and the same layout, only the text changes.
- `en_us` bundles the **complete vanilla 1.20.1 language file** (6217 keys) and doubles as the last-resort fallback, so a key without a translation prints the English sentence instead of a raw key.
- `zh_cn` and `zh_tw` carry **716 keys** each: every console-reachable vanilla family (`commands.*`, `command.*`, `argument.*`, `parsing.*`, `chat.*`, `death.*`, `multiplayer.player.*`) plus the mod's own messages.

## What it does not do

- It does not translate arbitrary log lines that a mod or library writes straight to `System.out`, `System.err` or SLF4J. Those calls never pass a translation key through the command output chain.
- It does not translate crash reports, exception stack traces or Netty/Fabric Loader output. Debug output stays as it is on purpose.
- It does not change what players see. `environment: "server"` means the mod is only loaded on a dedicated server; player clients keep their own language setting.

## Install

1. Minecraft 1.20.1 with either Fabric Loader 0.15+ or Forge 47.x.
2. Drop the jar for your loader — `serverlang-fabric-<version>+mc1.20.1.jar` or `serverlang-forge-<version>+mc1.20.1.jar` — into `mods/`, together with **Architectury API 9.2.14** for the same loader (Fabric builds also need Fabric API, since Architectury API depends on it).
3. Start the server. The console switches to Chinese on first launch (`config/serverlang.json` → `"language": "zh_cn"`).

## Commands

Only one command tree, `/serverlang`, with the subcommands `status`, `list`, `set`, `reload` and `missing`. The full reference — syntax, exact console output, side effects and tab completion — is in [docs/COMMANDS.md](docs/COMMANDS.md) (English and 中文).

## Configuration

`config/serverlang.json` is created on first start:

```json
{
  "language": "zh_cn",
  "fallbackLanguage": "en_us",
  "translateVanillaCommandFeedback": true,
  "logMissingKeys": false,
  "externalLanguageDirectory": "config/serverlang/lang"
}
```

`translateVanillaCommandFeedback: false` disables the console rewrite entirely (useful when comparing with a vanilla run). `logMissingKeys: true` logs one line per key that fell back to English.

## Adding a language

Two ways, both hot-reloadable with `/serverlang reload`:

1. Drop `config/serverlang/lang/<code>.json` — a plain `{"key": "text"}` map. It overrides bundled entries for that language and adds a new language code to `/serverlang list`.
2. Bundle it in a fork of this repo: add `src/main/resources/assets/serverlang/lang/<code>.json` and list the code in `index.json`.

Placeholders follow Minecraft's own rules: `%s`, `%1$s`, `%2$s` and `%%`. A key missing in the selected language falls back to `fallbackLanguage`, then to the original English text.

## API for other mods

```java
import com.lamian.serverlang.api.ServerLangApi;

public void onInitialize() {
    ServerLangApi.register("mymod.command.done", "en_us", "Done: %s");
    ServerLangApi.register("mymod.command.done", "zh_cn", "完成：%s");
}
```

> Package note: the API lives in `com.lamian.serverlang.api` (renamed from `io.github.railwayloverlm.serverlang.api`). Mods that already integrated need to update their imports and recompile; the mod id, config path and language asset path are unchanged.

After that, any `Text.translatable("mymod.command.done", value)` that reaches the server console is printed in the console language — no call site has to change. Messages without a registered translation keep their original text, so a partial translation never breaks anything.

Other helpers:

```java
ServerLangApi.translate("mymod.command.done", "3 blocks");  // -> "完成：3 blocks" or null
ServerLangApi.resolve(text);                                // render a whole component tree
ServerLangApi.send(commandOutput, "mymod.command.done", 3); // send already localized
ServerLangApi.registerProvider(provider);                   // dynamic translations
ServerLangApi.languages();                                  // every selectable language
```

Mods that print through their own logger can still opt in by calling `ServerLangApi.send(...)` instead of `LOGGER.info(...)`.

## Version support

| Minecraft | Artifact | Status |
| --- | --- | --- |
| 1.20.1 | `serverlang-fabric-*.jar` / `serverlang-forge-*.jar` | One source tree builds both loader jars, both run-tested |
| 26.4.x | `serverlang-fabric26_4_1-*.jar` | Separate Gradle build under `fabric264/` (Minecraft 26.4 ships deobfuscated, so no mappings); run-tested on 26.4.1 with Fabric Loader 0.20.1 |
| 1.20.2 – 1.21.11 | — | Not supported; Forge split into NeoForge there and 1.21 refactored the text component API, so it needs its own build |

The mod is server-only: `fabric.mod.json` declares `environment: "server"`, and `ServerLang.init()` additionally checks `Platform.getEnvironment() == Env.SERVER`, so a client that somehow loads the jar still gets an untouched console.

## Build

Two builds exist because the toolchains cannot mix: 1.20.1 needs Architectury Loom 1.3 (Gradle 8.7, JDK 17), 26.4 needs Fabric Loom 1.20.2 (Gradle 9.9+, JDK 25).

```bash
# 1.20.1, JDK 17
./gradlew build              # both loaders
./gradlew :fabric:build      # Fabric only
./gradlew :forge:build       # Forge only
# output: fabric/build/libs/serverlang-fabric-<version>+mc1.20.1.jar
#         forge/build/libs/serverlang-forge-<version>+mc1.20.1.jar

# 26.4.x Fabric, JDK 25
./gradlew build264           # forwards to fabric264/
cd fabric264 && ./gradlew build
# output: fabric264/build/libs/serverlang-fabric26_4_1-<version>+mc26.4.1.jar
```

Shared code lives in `src/main/java` (version-independent: config, language store, Windows self-check) and `src/mc1201/java` (the 1.20.1 renderer, command, mixin and API); 26.4 has its own copies of those four files under `fabric264/src/main/java` because the class names differ. See [docs/ARCHITECTURY.md](docs/ARCHITECTURY.md).

Requires JDK 17 for 1.20.1 and JDK 25 for 26.4. GitHub Actions builds both lines on every push ([build.yml](.github/workflows/build.yml) → `build-1-20-1` and `build-26-4`).

**The loader jars are committed**: `fabric/build/libs/*.jar`, `forge/build/libs/*.jar` and `fabric264/build/libs/*.jar` are tracked (only compiler intermediates, loom cache, `*-sources.jar` and `*-dev-shadow.jar` are ignored). Rebuild and commit after code changes so the repo always carries a downloadable jar; the 261 B shell at `build/libs/` is an intermediate and stays out.

## Credits and licensing

Code is MIT licensed. The bundled language files derive from Minecraft's official translations and are included for interoperability with the game they belong to; they are not covered by the MIT grant. See [NOTICE.md](NOTICE.md).

## Changelog

### Unreleased

- **Minecraft 26.4.x support, as a nested build.** `fabric264/` is a second Gradle build (own wrapper, Gradle 9.9.4 + Fabric Loom 1.20.2 + JDK 25) producing `serverlang-fabric26_4_1-0.1.0+mc26.4.1.jar`, wired into the 1.20.1 build through `./gradlew build264`. 26.4 ships deobfuscated, so that build declares no mappings at all; 1.20.1 stays on Architectury Loom 1.3 / Gradle 8.7 / JDK 17 because the two Loom versions cannot share one build.
- Three 26.4 API breaks are handled in `fabric264/src` only: `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)` replaces `hasPermissionLevel` (fabric-command-api-v2 rejects raw lambda predicates), `StringArgument.word()` replaces brigadier `StringArgumentType` (not a `SerializableArgument`), and `SuggestionProviders.serverOnly(...)` replaces the removed `SharedSuggestionProvider`.
- 26.4 renamed the content visitor to `visitUnbounded(...)`, so the 26.4 renderer uses that; keys that neither the bundled files nor the fallback language know now ask vanilla's own `Language` table first, so `time set day` prints `Set minecraft:overworld to time marker minecraft:day` instead of a raw key.
- Sources were split into `src/main/java` (version-independent), `src/mc1201/java` (1.20.1-only) and `fabric264/src/main/java` (26.4-only); the 1.20.1 Fabric and Forge jars were rebuilt and re-run after the move with unchanged output.
- CI now has two jobs (`build-1-20-1` on JDK 17, `build-26-4` on JDK 25).

- **Loader jars are committed.** `.gitignore` used to let the whole `build/` directory through; it now whitelists only `fabric/build/libs/*.jar` and `forge/build/libs/*.jar` (intermediates, loom cache, `*-sources.jar`, `*-dev-shadow.jar` stay ignored), and both remapped jars are tracked so GitHub always carries a downloadable build.

- **Windows console self-check.** When `os.name` says Windows, the mod reads the active console code page (`cmd /c chcp`) and the charset the JVM uses for `System.out`, prints one `INFO` line with both, and adds one `WARN` with the exact JVM flags when the pair cannot render Chinese. It only reports — nothing is changed, all failures are swallowed, and nothing is printed off Windows. See [docs/WINDOWS.md](docs/WINDOWS.md).
- Added `docs/WINDOWS.md`: boxes/`???` mean the console font has no CJK glyphs, mojibake means code page and JVM encoding disagree; covers JDK 17 vs 18+ (`JEP 400`), two `start.bat` recipes, and why language files are safe (they are read and written as explicit UTF-8).
- The check can be exercised on any platform with `-Dserverlang.debug.forceWindows`, `-Dserverlang.debug.codepage` and `-Dserverlang.debug.stdoutEncoding`; both the mismatch and the match case were run against a real 1.20.1 Fabric server.
- **Package renamed** to `com.lamian.serverlang` (`io.github.railwayloverlm.serverlang` before) to avoid collisions. Breaking for source and binary: integrated mods must update imports and recompile. Mod id, `config/serverlang.json` and `assets/serverlang/lang/` are unchanged. Both jars were rebuilt and re-run on Fabric 1.20.1 and Forge 47.4.29 with unchanged output.
- **`ServerLangApi` cleaned up**: the language-first `translate(language, key, args...)` overload and the fixed-arity `translate(key, arg)` are gone. Only `translate(key, args...)` (console language) and `translateIn(language, key, args...)` remain, so `translate("key", value)` can no longer bind to the wrong overload and return `null`. `API_VERSION` is now `0.2`.
- **Cross-platform build.** The project is now an Architectury multi-project build: one source tree under `src/main/java`, compiled by `:fabric` and `:forge`, producing `serverlang-fabric-*.jar` and `serverlang-forge-*.jar`. Fabric 1.20.1 (Loader 0.15.11) and Forge 1.20.1 (47.4.29) were both run for real with Architectury API 9.2.14 and produced identical console output.
- The three loader-specific call sites were replaced (`CommandRegistrationEvent`, `Platform#getConfigFolder`/`getGameFolder`, two thin entry classes). `ServerLangApi` is unchanged, so mods already compiling against it keep working.
- Forge needed a fixed refmap name plus the `MixinConfigs` manifest attribute; without either the console mixin silently misses its target. Documented in [docs/ARCHITECTURY.md](docs/ARCHITECTURY.md).

- Command reference moved out of the README into [`docs/COMMANDS.md`](docs/COMMANDS.md): every subcommand, its exact console output, side effects and tab completion, in English and Chinese.

- Untranslated keys now print the **English original** instead of the raw key: `en_us` bundles the complete vanilla 1.20.1 language file and is used as the last-resort fallback.
- `zh_cn` / `zh_tw` gained the console-reachable families that were missing — `death.*`, `multiplayer.player.*`, the rest of `chat.*` — so a player joining, leaving or dying no longer prints a key on the console.
- Lookup order is now requested language → translation providers → fallback language → raw key, so a provider can override a vanilla key for a language that does not translate it.
- `ServerLangApi`: two-argument calls such as `translate("key", value)` used to bind to a language-first overload and silently return `null`. First worked around with `translateIn(...)`; that overload has since been removed outright.
- A broken file in `config/serverlang/lang/` now logs one `WARN` line with the reason instead of a full Gson stack trace.

Earlier entries are archived in [docs/CHANGELOG_ARCHIVE.md](docs/CHANGELOG_ARCHIVE.md).
