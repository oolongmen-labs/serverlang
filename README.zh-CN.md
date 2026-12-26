# ServerLang 服务端控制台本地化

[English](README.md)

让 Minecraft **1.20.1 专用服务端**（Fabric + Forge，同一份源码）和 **26.4.x**（Fabric）的控制台说中文——或者任何别的语言。

一条命令切换语言，原版命令反馈、参数错误提示、内置控制台消息全部按所选语言输出；没有对应翻译的内容保持原本的英文。其它模组可以通过一个小接口把自己的翻译接进来。

## 文档索引

| 文档 | 内容 | 什么时候看 |
| --- | --- | --- |
| [docs/COMMANDS.md](docs/COMMANDS.md) | 每个命令与子命令的确切输出、副作用、Tab 补全 | 需要准确语法、或想知道某个子命令会写什么文件时 |
| [docs/ARCHITECTURY.md](docs/ARCHITECTURY.md) | 同一份源码如何同时构建 Fabric 与 Forge：目录结构、三处 loader 专有调用、refmap 与 `MixinConfigs` 要求、26.4 的独立子构建、版本对应表、实跑证据 | 改构建、加平台、或想知道 Forge 端 / 26.4 端为什么不一样时 |
| [docs/STATUS.md](docs/STATUS.md) | 按「产物 → 传输/服务 → 消费端」拆开的每条链路状态与证据，以及只能客户端验证的实机测试清单 | 开服实测前、改完功能后确认进度时、或想知道某条链路到底做到哪一步时 |
| [docs/WINDOWS.md](docs/WINDOWS.md) | Windows 控制台中文：怎么分清「方块/`???`（字体问题）」和「乱码（代码页与 JVM 编码不一致）」，按 JDK 版本给 `start.bat` 写法，以及启动自检会报什么 | Windows 服务器控制台中文显示不对时，或要写 `start.bat` 时 |

## 它做了什么

- 接管服务端命令输出链路（`MinecraftServer#sendMessage(Text)`）。`/help`、`/tp`、`/give`、`/execute`、参数错误、命令错误全部经过这里。
- 可翻译组件按「**API 注册 → `config/serverlang/lang/*.json` → 内置语言文件**」三层查表，再问动态翻译提供者，再退到回退语言，最后才打印键本身。
- 日志行格式完全不变：同一个 logger、同样的前缀，只换文本。
- `en_us` 内置 **1.20.1 原版完整语言文件**（6217 条），并兼作最终兜底：没有中文的键会打印英文原句，而不是裸 key。
- `zh_cn`、`zh_tw` 各 **716 条**：控制台能触达的原版家族（`commands.*`、`command.*`、`argument.*`、`parsing.*`、`chat.*`、`death.*`、`multiplayer.player.*`）加模组自有文案。

## 它做不到什么

- 不翻译模组或库直接写进 `System.out`、`System.err`、SLF4J 的日志行——那些调用根本不带翻译键，也不经过命令输出链路。
- 不翻译崩溃报告、异常栈、Netty/Fabric Loader 的输出。调试信息保持原样是有意为之。
- 不改变玩家看到的内容。`environment: "server"` 表示模组只在专用服务端加载，玩家客户端仍用自己的语言设置。

## 安装

1. Minecraft 1.20.1，Fabric Loader 0.15 及以上，或 Forge 47.x。
2. 把对应加载器的 jar——`serverlang-fabric-<版本>+mc1.20.1.jar` 或 `serverlang-forge-<版本>+mc1.20.1.jar`——和 **Architectury API 9.2.14**（同一加载器版本）丢进 `mods/`。Fabric 端还需要 Fabric API，因为 Architectury API 依赖它。
3. 启动服务器。首次启动即为中文（`config/serverlang.json` 里 `"language": "zh_cn"`）。

## 命令

只有一棵命令树 `/serverlang`，子命令为 `status`、`list`、`set`、`reload`、`missing`。完整说明——语法、实际输出、副作用、Tab 补全——见 [docs/COMMANDS.md](docs/COMMANDS.md)（中英双语）。

## 配置

首次启动生成 `config/serverlang.json`：

```json
{
  "language": "zh_cn",
  "fallbackLanguage": "en_us",
  "translateVanillaCommandFeedback": true,
  "logMissingKeys": false,
  "externalLanguageDirectory": "config/serverlang/lang"
}
```

`translateVanillaCommandFeedback: false` 完全关闭控制台改写（想和原版对照时用）。`logMissingKeys: true` 会为每个退回英文的键打一行日志。

## 添加语言

两种方式，`/serverlang reload` 都能热加载：

1. 放一个 `config/serverlang/lang/<语言码>.json`，内容就是 `{"键": "译文"}` 的普通映射。它会覆盖该语言的内置词条，也会让新语言码出现在 `/serverlang list` 里。
2. 在仓库里内置：把 `<语言码>.json` 放进 `src/main/resources/assets/serverlang/lang/`，并把语言码写进 `index.json`。

占位符沿用原版规则：`%s`、`%1$s`、`%2$s`、`%%`。某个键在当前语言缺失时先退回 `fallbackLanguage`，再退回英文原文。

## 给其它模组的接口

```java
import com.lamian.serverlang.api.ServerLangApi;

public void onInitialize() {
    ServerLangApi.register("mymod.command.done", "en_us", "Done: %s");
    ServerLangApi.register("mymod.command.done", "zh_cn", "完成：%s");
}
```

> 包名提示：接口位于 `com.lamian.serverlang.api`（原 `io.github.railwayloverlm.serverlang.api`）。已对接的模组需要改 `import` 并重新编译；模组 id、配置路径、语言资源路径都没有变。

之后任何走到服务端控制台的 `Text.translatable("mymod.command.done", 参数)` 都会按当前语言打印，调用处一行都不用改。没注册翻译的消息保持原文，所以翻译不全也不会影响功能。

其它方法：

```java
ServerLangApi.translate("mymod.command.done", "3 个方块");  // 返回 "完成：3 个方块"，查不到返回 null
ServerLangApi.resolve(text);                                // 渲染整棵组件树
ServerLangApi.send(commandOutput, "mymod.command.done", 3);  // 已本地化后再发送
ServerLangApi.registerProvider(provider);                   // 运行时动态翻译
ServerLangApi.languages();                                  // 所有可选语言
```

自己用 logger 打印的模组，把 `LOGGER.info(...)` 换成 `ServerLangApi.send(...)` 也能纳入本地化。

## 版本支持

| Minecraft | 产物 | 状态 |
| --- | --- | --- |
| 1.20.1 | `serverlang-fabric-*.jar` / `serverlang-forge-*.jar` | 主目标；同一份源码构建两个 jar，两端均已实跑 |
| 26.4.x | `serverlang-fabric26_4_1-*.jar` | `fabric264/` 下的独立 Gradle 构建（26.4 起游戏已去混淆，因此没有 mappings）；已在 26.4.1 + Fabric Loader 0.20.1 实跑 |
| 1.20.2 – 1.21.11 | — | 暂不支持；Forge 在该版本段分裂为 NeoForge，且 1.21 文本组件 API 大改，将来另开一套 |

模组是服务端专用：`fabric.mod.json` 声明 `environment: "server"`，`ServerLang.init()` 另外校验 `Platform.getEnvironment() == Env.SERVER`，因此即使客户端误装，控制台输出也不会被改写。

## 构建

两条构建线并存，因为工具链版本互斥：1.20.1 要 Architectury Loom 1.3（Gradle 8.7 + JDK 17），26.4 要 Fabric Loom 1.20.2（Gradle 9.9+，JVM 需 Java 25）。

```bash
# 1.20.1，JDK 17
./gradlew build              # 两端一起
./gradlew :fabric:build      # 只构建 Fabric
./gradlew :forge:build       # 只构建 Forge
# 产物：fabric/build/libs/serverlang-fabric-<版本>+mc1.20.1.jar
#       forge/build/libs/serverlang-forge-<版本>+mc1.20.1.jar

# 26.4.x Fabric，JDK 25
./gradlew build264           # 转发到 fabric264/
cd fabric264 && ./gradlew build
# 产物：fabric264/build/libs/serverlang-fabric26_4_1-<版本>+mc26.4.1.jar
```

共享代码在 `src/main/java`（版本无关：配置、语言表、Windows 自检）与 `src/mc1201/java`（1.20.1 的渲染、命令、Mixin、API）；26.4 因为类名不同，在 `fabric264/src/main/java` 下有这四个文件的对应版本。细节见 [docs/ARCHITECTURY.md](docs/ARCHITECTURY.md)。

1.20.1 需要 JDK 17，26.4 需要 JDK 25。每次 push 由 GitHub Actions 分别构建两条线（[build.yml](.github/workflows/build.yml) → `build-1-20-1` 与 `build-26-4`）。

## 授权与致谢

代码使用 MIT 协议。内置语言文件来自 Minecraft 官方翻译，仅为让专用服务端能用非英语打印原版命令反馈而随包分发，**不**在 MIT 授权范围内。详见 [NOTICE.md](NOTICE.md)。

## 更新记录

- **支持 Minecraft 26.4.x，采用嵌套构建。** `fabric264/` 是仓库内的第二个 Gradle 构建（自带 wrapper，Gradle 9.9.4 + Fabric Loom 1.20.2 + JDK 25），产出 `serverlang-fabric26_4_1-0.1.0+mc26.4.1.jar`，并通过根工程的 `./gradlew build264` 串起来。26.4 起游戏已去混淆，所以这条线完全不声明 mappings（也不再需要 yarn）。1.20.1 仍留在 Architectury Loom 1.3 / Gradle 8.7 / JDK 17，因为两个 Loom 版本无法共用一个构建。
- 26.4 的三处 API 断裂只在 `fabric264/src` 里处理：权限判断改为 `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)`（`hasPermissionLevel` 已删，且 fabric-command-api-v2 拒绝裸 lambda），参数改用原版 `StringArgument.word()`（brigadier 的 `StringArgumentType` 不再是 `SerializableArgument`，注册即崩），补全改用 `SuggestionProviders.serverOnly(...)`（`SharedSuggestionProvider` 已整个删除）。
- 26.4 把内容访问器改名为 `visitUnbounded(...)`，26.4 的渲染器随之调整；另外新增一层兜底：内置词典与回退语言都查不到时先问原版 `Language` 表，因此 `time set day` 输出 `Set minecraft:overworld to time marker minecraft:day` 而不是裸 key。
- 源码拆成 `src/main/java`（版本无关）、`src/mc1201/java`（1.20.1 专有）、`fabric264/src/main/java`（26.4 专有）；拆分后 1.20.1 的 Fabric 与 Forge jar 均重新构建并实跑，输出与拆分前一致。
- CI 拆成两个 job：`build-1-20-1`（JDK 17）与 `build-26-4`（JDK 25）。

### 未发布

- **构建产物纳入版本库**：`.gitignore` 原本放行整个 `build/`，现在只白名单 `fabric/build/libs/*.jar` 与 `forge/build/libs/*.jar`（中间产物、loom 缓存、`*-sources.jar`、`*-dev-shadow.jar` 仍然忽略），两个 remap 后的 jar 也一并跟踪，这样 GitHub 上始终有一份可直接下载的构建。

- **Windows 控制台自检**：`os.name` 为 Windows 时，读取当前控制台代码页（`cmd /c chcp`）与 JVM 写 `System.out` 用的字符集，打一行 `INFO` 把两者都列出来；两者不可能同时显示中文时，再补一行 `WARN` 给出该加的 JVM 参数。只提示、不改任何东西，异常全部吞掉，非 Windows 平台完全静默。详见 [docs/WINDOWS.md](docs/WINDOWS.md)。
- 新增 `docs/WINDOWS.md`：方块/`???` 是控制台字体没有 CJK 字形，乱码是代码页与 JVM 编码不一致；覆盖 JDK 17 与 18+（`JEP 400`）的差别、两套 `start.bat` 写法，以及为什么调 JVM 参数不会读坏语言文件（读写一律显式 UTF-8）。
- 自检可用 `-Dserverlang.debug.forceWindows`、`-Dserverlang.debug.codepage`、`-Dserverlang.debug.stdoutEncoding` 在任意平台复现；不匹配与匹配两种情况都已在真实 1.20.1 Fabric 服务端上跑过。

- **跨平台构建**：项目改为 Architectury 多项目结构，`src/main/java` 一份源码由 `:fabric` 与 `:forge` 分别编译，产出 `serverlang-fabric-*.jar` 与 `serverlang-forge-*.jar`。Fabric 1.20.1（Loader 0.15.11）与 Forge 1.20.1（47.4.29）均配 Architectury API 9.2.14 实跑通过，两端输出逐行一致。
- 三处 loader 专有调用已替换（`CommandRegistrationEvent`、`Platform#getConfigFolder`/`getGameFolder`、两个薄入口类）。`ServerLangApi` 一行未改，已对接的模组无需重新适配。
- Forge 端需要固定的 refmap 文件名与 `MixinConfigs` 清单属性，缺任一项 mixin 会静默不生效。详见 [docs/ARCHITECTURY.md](docs/ARCHITECTURY.md)。

- 命令说明从 README 移出，独立到 [`docs/COMMANDS.md`](docs/COMMANDS.md)：每个子命令、实际输出、副作用与 Tab 补全，中英双语。

- 没有翻译的键现在打印**英文原句**而不是裸 key：`en_us` 内置 1.20.1 原版完整语言文件，并作为最终兜底。
- `zh_cn` / `zh_tw` 补齐了控制台能触达但此前缺失的家族——`death.*`、`multiplayer.player.*`、其余 `chat.*`，玩家进出服、死亡不再在控制台打印 key。
- 查表顺序改为：当前语言 → 动态翻译提供者 → 回退语言 → 键本身。提供者因此可以覆盖某个语言没翻的原版键。
- `ServerLangApi`：此前两参数调用 `translate("键", 值)` 会绑定到「语言在前」的重载并静默返回 `null`。先用 `translateIn(...)` 规避，后来直接删掉了那个重载。
- `config/serverlang/lang/` 下的坏文件现在只打一行 `WARN` 带原因，不再输出完整 Gson 堆栈。
- `/serverlang missing` 也会报告只能由回退语言回答的键。
- 构建：去掉 `withSourcesJar()`，它会让本地 `./gradlew build` 卡在 `:remapping sources`。

更早的条目归档在 [docs/CHANGELOG_ARCHIVE.md](docs/CHANGELOG_ARCHIVE.md)。
