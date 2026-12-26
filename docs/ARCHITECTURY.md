# 跨平台构建：同一份代码跑 Fabric 与 Forge

本目录下的项目已经改成 Architectury 多项目结构。`src/main/java` 里只有一份源码，`fabric` 与 `forge` 两个子项目各自把它编译进自己的 jar，产物行为一致。

## 结论先说

| 项目 | 结果 |
|---|---|
| 1.20.1 + Fabric Loader 0.15.11 + Architectury API 9.2.14 | ✅ 实跑通过 |
| 1.20.1 + Forge 47.4.29 + Architectury API 9.2.14 | ✅ 实跑通过 |
| 同一份源码编译两端 | ✅ 无需条件编译、无需 `#ifdef` 式分支 |
| 映射方案 | 两端统一使用 **Yarn 1.20.1+build.10**，Forge 侧的 SRG 名字由 refmap 处理 |
| 26.4.1 + Fabric Loader 0.20.1（JDK 25） | ✅ 实跑通过（独立子构建） |
| 1.20.2 – 1.21.11 | ⛔ 不在本次范围，将来按 NeoForge 单独开 |

## 目录结构

```
src/main/java/            共享源码（版本无关：配置 / 语言表 / Windows 自检）
src/main/resources/       共享资源：语言包、serverlang.mixins.json（1.20.1 版）
src/mc1201/java/          1.20.1 专有：MessageResolver / 命令 / Mixin / ServerLangApi
fabric/                   仅放 Fabric 入口类 + fabric.mod.json
forge/                    仅放 Forge 入口类 + META-INF/mods.toml
build.gradle              根脚本：共享源目录、映射、refmap、清单属性、`build264` 入口
fabric264/                26.4.x 独立 Gradle 构建（自带 wrapper）+ 26.4 专有源码与资源
```

两端各产出 `fabric/build/libs/serverlang-fabric-<版本>+mc1.20.1.jar` 与 `forge/build/libs/serverlang-forge-<版本>+mc1.20.1.jar`。

**为什么不用 `common` 子项目 + shadow**：官方模板把共享代码放 `common`，再用 shadow 把 `common` 的产物塞进平台 jar。本项目只有一个很小的 mixin 和几个类，改成「平台子项目直接把 `src/main/java` 当自己的源码目录」可以省掉 shadow 插件、`transformProductionFabric` 任务和一层 jar 套 jar，构建链路短一半，出错点也少。代价是共享代码被编译两次（各平台一次），对 40 多个类来说无所谓。

## 三处 Fabric 耦合是怎么处理的

改动前整个模组只有三处 loader 专有 API：

| 原代码 | 改为 | 原因 |
|---|---|---|
| `implements net.fabricmc.api.ModInitializer` | `ServerLang.init()`，由 `ServerLangFabric`（Fabric）和 `ServerLangForge`（Forge）各自调用 | 入口类必须按 loader 分开，逻辑本身不依赖 loader |
| `CommandRegistrationCallback.EVENT.register(...)` | `CommandRegistrationEvent.EVENT.register(...)`（Architectury） | 两者签名同形：`(dispatcher, buildContext, registrationEnvironment)` |
| `FabricLoader.getInstance().getConfigDir()` / `getGameDir()` | `Platform.getConfigFolder()` / `Platform.getGameFolder()` | 配置目录两端语义一致 |

除此之外 `ServerLangApi`、`LanguageStore`、`MessageResolver`、`ServerLangCommand` 的签名一行没改——跨平台改建本身是**二进制兼容**的。

> 2026-12-13 追加：包名已从 `io.github.railwayloverlm.serverlang` 迁到 `com.lamian.serverlang`（避免与他人重名）。这次是**源码级与二进制级都会断**的改动，已对接的模组需要把 `import` 换掉并重新编译；模组 id `serverlang`、配置路径 `config/serverlang.json`、语言资源路径 `assets/serverlang/lang/` 均未变。同一批改动还删掉了 `ServerLangApi` 里会绑错重载的 `translate(language, key, args...)`，只保留 `translate(key, args...)` 与 `translateIn(...)`。

## 两个必须踩过的坑

**1. `architectury { }` 块的作用域。** Architectury 插件在 `allprojects` 里应用（根工程也要有 `java` 插件），否则子项目里的 `architectury { fabric() }` 会落到根工程上，报 `Configuration with name 'compileClasspath' not found`。根工程的 `sourceSets` 必须清空，否则它会把 `src/main/java` 也当自己的源码编译一遍。

**2. Forge 侧的 refmap 与清单。** Yarn 编译出来的 mixin 目标是 `sendMessage(Lnet/minecraft/text/Text;)V`，Forge 运行时是 SRG 名 `m_213846_(Lnet/minecraft/network/chat/Component;)V`。两件事缺一不可：

- `loom { mixin { defaultRefmapName = 'serverlang-refmap.json' } }` 固定 refmap 文件名，并在 `serverlang.mixins.json` 里声明 `"refmap": "serverlang-refmap.json"`。Fabric 的 loom 会自己补这个键，Architectury Loom 在 Forge 侧不会，漏了就是启动期 `@Mixin target not found`。
- jar 清单加 `MixinConfigs: serverlang.mixins.json`。Forge 只认清单里列出的 mixin 配置，`mods.toml` 里没有对应的字段。

另外 `serverlang.mixins.json` 要写 `"minVersion": "0.8"`，否则 Forge 启动会打一条 `does not specify "minVersion" property` 的 ERROR（不致命，但日志难看）。

## 版本对应关系

| Minecraft | Architectury API | 备注 |
|---|---|---|
| 1.20 / 1.20.1 | 9.2.14 | 当前使用 |
| 1.20.2 | 10.1.20 | 将来只做 NeoForge |
| 1.20.4 | 11.1.17 | 同上 |
| 1.20.6 | 12.1.4 | 同上 |
| 1.21 / 1.21.1 | 13.0.12 | 同上 |

## 26.4.x Fabric：为什么是独立子构建

26.4 起 Minecraft 服务端**已经去混淆**：Mojang 版本 JSON 没有 `client_mappings`/`server_mappings`，yarn 与 quilt-mappings 都停在 1.21.11，Fabric 的 `intermediary` 对 26.4.1 返回 `0.0.0`。所以 `fabric264/build.gradle` **没有 mappings 行**，源码直接写官方名（`Component`、`getContents`），官方模板 `FabricMC/fabric-example-mod` 的 `26.4` 分支也是这样。

真正的麻烦在工具链版本，两条线互斥：

| 线 | Loom | Gradle | 构建 JVM |
|---|---|---|---|
| 1.20.1 Fabric + Forge | Architectury Loom 1.3（architectury-plugin 3.4） | 8.7 | 17 |
| 26.4.x Fabric | Fabric Loom 1.20.2 | ≥ 9.9（9.9.4 本身要求 Java 25 运行） | 25 |

Loom 1.3 的构建里只要出现由 Loom 1.20 构建过的工件，就会被判 `Mod was built with a newer version of Loom`；把两个 Loom 放在同一个构建的插件 classpath 上，后应用的那个会静默不生效（`modImplementation` 等方法直接不存在）。因此 `fabric264/` 是**同一仓库里的第二个 Gradle 构建**，提交了它自己的 `gradlew` 与 `gradle/wrapper`：

```bash
./gradlew build              # 1.20.1 双端（JDK 17）
./gradlew build264           # 26.4.x Fabric，等价于 cd fabric264 && ./gradlew build（需 JDK 25）
```

26.4 与 1.20.1 的四处 API 差异（都在 `fabric264/src` 里单独实现，共享代码不动）：

1. `Text` → `Component`，`getContent` → `getContents`，`contents.visit(...)` → `contents.visitUnbounded(...)`。
2. 权限：`hasPermissionLevel(2)` 消失，改为 `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)`；fabric-command-api-v2 会拒绝裸 lambda（`Unsupported predicate`）。
3. 参数：`StringArgumentType.word()` 不是 `SerializableArgument`，注册即崩（`Invalid argument type: string()`），改用原版 `StringArgument.word()`。
4. 补全：`SharedSuggestionProvider` 整个删除，`.suggests(...)` 只接受 Fabric 认得的包装，改用 `SuggestionProviders.serverOnly(...)` + `SuggestionContext.suggest(...)`。

另外 Loom 1.20 取消了 `modImplementation` / `modApi` 配置，依赖直接写 `implementation`，remap 自动进行。

缺失键的兜底也多做了一层：1.20.1 的 `en_us` 词典里没有 26.4 新增的键，所以查不到时先问 `Language.getInstance()`，再退回键名——`time set day` 因此输出 `Set minecraft:overworld to time marker minecraft:day`，而不是裸 key。

## 构建与实跑证据

```bash
./gradlew build              # 两端一起
./gradlew :fabric:build      # 只构建 Fabric
./gradlew :forge:build       # 只构建 Forge
```

2026-12-13 在 Linux 无头环境（Temurin 17.0.21.1）实跑，两端各起一个真服务端（Fabric Loader 0.15.11 / Forge 47.4.29，均装 Architectury API 9.2.14 与本模组），喂同一串命令：

| 命令 | Fabric 输出 | Forge 输出 |
|---|---|---|
| `serverlang status` | 控制台语言：zh_cn（已加载 716 条）。回退语言：en_us。共 3 种语言可用。 | 同左 |
| `serverlang list` | 可用语言：en_us, zh_cn, zh_tw | 同左 |
| `time set day` | 已将时间设为1000 | 同左 |
| `gamerule doDaylightCycle` | 游戏规则doDaylightCycle目前为：true | 同左 |
| `serverlang set zh_tw` + `time set night` | 控制台語言已切換為 zh_tw（716 條）。/ 設定時間為 13000 | 同左 |
| `serverlang set en_us` + `time set noon` | Console language switched to en_us (6225 entries). / Set the time to 6000 | 同左 |
| `serverlang missing` | No missing translation keys recorded since startup. | 同左 |
| `serverlang reload` | Language files reloaded, 3 language(s) available. | 同左 |
| `serverlang set xx_yy` | Unknown language: xx_yy | 同左 |

两端 mixin 都真实生效（不是只在日志里写一句），日志前缀格式与原版一致。

## 已知边界

- **Yarn + Forge 不是官方推荐组合。** Architectury Loom 支持它，本次也实跑通过，但社区主流是两端统一用 Mojang 官方映射。若将来上游改行为，代价是重写所有 MC 类引用（`Text`→`Component`、`ServerCommandSource`→`CommandSourceStack` 等）。现在不动，是因为这套代码已有第三方模组按现签名对接。
- **没有 access widener / access transformer。** 当前只需要拦一个 public 方法，用不上。
- **客户端环境被动跳过。** `ServerLang.init()` 用 `Platform.getEnvironment() == Env.SERVER` 判定，客户端即使加载了本模组也不会改写任何控制台输出。Fabric 侧另有 `environment: "server"` 双重保证，Forge 侧没有等价的元数据字段，行为完全相同但加载器层面不会被跳过。
- **1.20.1 双端 + 26.4.x Fabric 两条线。** 1.20.2 – 1.21.11 这段跳过（Forge 在那段分裂为 NeoForge，且 1.21 起文本组件 API 大改，需要另开一套构建）；26.x 单独用去混淆的官方名写。
- **26.4 的 `ServerLangApi` 与 1.20.1 不是同一份签名。** 26.4 用 `CommandSource` + `sendSystemMessage`（1.20.1 是 `CommandOutput` + `sendMessage`），`API_VERSION` 同为 `"0.2"` 但类型跟着版本走；对接方需要按版本各编一次。
---

## English summary

ServerLang is now an Architectury multi-project build: one source tree under `src/main/java`, compiled independently by `:fabric` and `:forge`, producing `serverlang-fabric-*.jar` and `serverlang-forge-*.jar` with identical behaviour.

- Only three loader-specific call sites existed; they were replaced by `CommandRegistrationEvent`, `Platform#getConfigFolder`/`getGameFolder`, and two thin entry classes (`ServerLangFabric`, `ServerLangForge`). The public API for other mods is unchanged.
- Shared sources are wired into both subprojects via `srcDirs` instead of a `common` project plus shadow, which removes the shadow plugin and the jar-in-jar layer for a mod this small.
- The Java package is `com.lamian.serverlang`; the mod id, config path and asset path are still `serverlang`.
- Two requirements are easy to miss on Forge: a fixed refmap name declared in `serverlang.mixins.json`, and the `MixinConfigs` jar manifest attribute. Without them the mixin silently misses its target on Forge.
- Both sides were run for real on 2026-12-13 (Fabric Loader 0.15.11 / Forge 47.4.29, both with Architectury API 9.2.14) and produced identical console output for `status`, `list`, `set`, `reload`, `missing`, `time set` and `gamerule`.
- Yarn mappings are used on both platforms; Forge SRG names are resolved through the generated refmap. This is supported by Architectury Loom but is not the community default (most projects use official Mojang mappings).
- Minecraft 26.4.x is a **second Gradle build** in the same repository (`fabric264/`, own wrapper): 26.4 needs Fabric Loom 1.20 (Gradle ≥ 9.9, Java 25) while 1.20.1 needs Architectury Loom 1.3 (Gradle 8.7, Java 17), and two Loom versions cannot coexist in one build. Root `./gradlew build264` forwards to it. Since 26.4 ships deobfuscated, that build declares no mappings.
- Four API shifts are handled inside `fabric264/src` only: `Component`/`getContents`/`visitUnbounded`, `Commands.hasPermission(LEVEL_GAMEMASTERS)` instead of `hasPermissionLevel` (raw lambdas are rejected by fabric-command-api-v2), `StringArgument.word()` instead of brigadier's `StringArgumentType` (not a `SerializableArgument`), and `SuggestionProviders.serverOnly(...)` instead of `SharedSuggestionProvider` (removed).
- 1.20.2 – 1.21.11 is out of scope: Forge split into NeoForge there, so it needs a separate build later.
