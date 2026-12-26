# 链路状态与实机测试清单

这份文档回答两件事：

1. **各条链路现在做到哪了**——按「产物 → 传输/服务 → 消费端」拆开，每一环标注状态与证据。
2. **哪些必须真人客户端测**——服务端能验证的（构建、命令注册、控制台输出、日志、配置文件读写）不重复列。

状态口径：

| 标记 | 含义 |
|---|---|
| ✅ 已实现 | 代码完整，且服务端已实跑验证过，或有可复现的机器证据（构建输出、脚本统计、映射核对） |
| 🟡 待实机 | 代码完整，但结论只能靠运行时确认，而该运行时还没跑过 |
| 🟠 部分 | 主体可用，但明确少了某一段 |
| ⛔ 未实现 | 只在文档/讨论里出现过 |

> 约定：每次功能改动，除了 README 的变更记录，这里的状态列也要跟着改；新增链路补一张表，测完把 🟡 改 ✅ 并在「说明 / 证据」里写清实测环境。
>
> **当前事实**：2026-12-11 与 2026-12-12 各做过一次专用服务端实跑（Fabric Loader 0.15.11 + Minecraft 1.20.1 + fabric-api 0.92.2，JDK 17，Linux 无头），控制台侧与 API 侧的环节已按实跑输出核对；2026-12-26 又跑了 Minecraft 26.4.1 的 Fabric 服务端（Loader 0.20.1 + fabric-api 0.170.1+26.4.1 + architectury-fabric 23.3.6，JDK 25）。**仍无任何玩家客户端联调记录**，所以玩家侧一律 🟡。

---

## 一、链路状态

### 1. 原版命令反馈链路（核心）

```
/give、/tp、/execute… ──[Brigadier 解析]──> ServerCommandSource.sendFeedback(Text)
                                              └─> MinecraftServer#sendMessage(Text)   ← Mixin 在此改写
                                                    └─> LOGGER.info(本地化文本) ──> 控制台
```

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| Mixin 命中点存在 | ✅ 已实现 | `javap` + Yarn 1.20.1+build.10 映射核对：`MinecraftServer` 实现 `CommandOutput`，`sendMessage(Text)` 声明在本类，方法体是 `LOGGER.info(text.getString())` |
| Mixin 改写控制台输出 | ✅ 已实现 | 实跑：`give Steve stone` → `未找到玩家`（原生为 `No player was found`），启动日志无 mixin 报错 |
| 组件树渲染（可翻译内容 / 字面内容 / 兄弟节点） | ✅ 已实现 | 实跑：`gamerule foo` 输出两行——`错误的命令参数` + `gamerule foo<--[此处]`，即「可翻译 + 字面 + 可翻译」链被正确拼接与换行 |
| 占位符 `%s`、`%N$s`、`%%` | ✅ 已实现 | 实跑：`list` → `当前共有0名玩家在线（最大玩家数为2）：`（两个 `%s` 顺序填充）；静态扫描 580 条原版键只出现这三种写法 |
| 未注册翻译 → 保留原文 | ✅ 已实现 | 实跑：把语言切到一个空语言 `zz_empty`，`gamerule foo` 仍输出 `Incorrect argument for command` + `<--[HERE]`，即回退到内置完整 `en_us`；只有连 `en_us` 都没有的键才会打印 key 本身 |
| 日志行格式不变 | ✅ 已实现 | 实跑：前缀仍是 `[23:06:07] [Server thread/INFO]:`，与原生行格式逐字一致，仅文本变化 |
| 命令错误（`sendError`）同样被本地化 | ✅ 已实现 | 实跑三种：`未找到玩家`、`错误的命令参数`、`应为浮点型`（`argument.float`） |
| 纯 `LOGGER.*` / `System.out` 输出 | ⛔ 未实现 | 实跑可见旁证：模组自身的启动行仍是英文（`ServerLang loaded 3 language(s)`），因为这些走 logger 不走命令链；已写进 README「它做不到什么」 |

### 2. 内置语言包链路

```
Minecraft 1.20.1 官方语言文件 ──[筛选 commands./command./argument./parsing./chat.type.]──>
    assets/serverlang/lang/{en_us,zh_cn,zh_tw}.json ──[LanguageStore.reload]──> 运行时查表
```

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| 键集合与数量 | ✅ 已实现 | `en_us` = 原版 1.20.1 完整语言文件 6217 条 + 模组自有 8 条 = 6225；`zh_cn` / `zh_tw` = 716 条（控制台可触达家族 `commands.*`、`command.*`、`argument.*`、`parsing.*`、`chat.*`、`death.*`、`multiplayer.player.*` + 模组文案） |
| `zh_cn` 覆盖率 | ✅ 已实现 | 716 条；命令族只剩 `commands.advancement.advancementNotFound` 一条官方中文本身没有，其余未覆盖的键（界面类等）走英文回退 |
| `zh_tw` 覆盖率 | ✅ 已实现 | 716 条，缺口同上 |
| 占位符一致性 | ✅ 已实现 | 脚本比对：中英 `%s` 数量差异 0 条 |
| 语言索引 `index.json` | ✅ 已实现 | 列出 `en_us`、`zh_cn`、`zh_tw`；缺失时回落到代码内置列表 |
| 资源路径与代码常量一致 | ✅ 已实现 | `/assets/serverlang/lang/` 与 `LanguageStore.RESOURCE_ROOT` 同源；`unzip -l` 确认四个 json 全部在 jar 内 |
| 语言包被打进 jar | ✅ 已实现 | `unzip -l build/libs/serverlang-0.1.0+mc1.20.1.jar`：`assets/serverlang/lang/{index,en_us,zh_cn,zh_tw}.json` 齐全 |
| 加载后条数正确（`/serverlang status`） | ✅ 已实现 | 实跑：`控制台语言：zh_cn（已加载 716 条）。回退语言：en_us。共 5 种语言可用。`（5 = 3 内置 + 1 外部测试语言 + 1 测试模组注册的语言） |

### 3. 外部语言文件链路

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| 扫描 `config/serverlang/lang/*.json` | ✅ 已实现 | 实跑：放入 `xx_test.json` 后 `serverlang reload` → `loaded 4 language(s): [en_us, xx_test, zh_cn, zh_tw]` |
| 新语言出现在 `/serverlang list` 与 `set` 补全里 | ✅ 已实现 | 实跑：`可用语言：en_us, xx_test, zh_cn, zh_tw`；`set xx_test` 成功 |
| 优先级 API > 外部 > 内置 | ✅ 已实现 | 实跑：`xx_test` 只写一条 `commands.list.players`，`set xx_test` 后 `list` 输出被外部文件覆盖，其余键回退到 `en_us` 英文 |
| 文件损坏不崩服务端 | ✅ 已实现 | 实跑：塞入截断 JSON → 单行 `WARN Failed to read external language file ... (EOFException: ...), skipping it`，服务端继续，reload 正常返回 |
| 缺失文件静默跳过 | ✅ 已实现 | 实跑：目录下只有一个自定义文件时无任何告警 |

### 4. 其他模组 API 链路

```
别的模组 ──[ServerLangApi.register(key, lang, pattern)]──> 注册表 ──[查表]──> 控制台
          └─ 或 Text.translatable(key, args) 原样发出，由 §1 的出口接手
```

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| 查找顺序：当前语言 → provider → 回退语言 → 键 | ✅ 已实现 | 实跑：`zz_empty` 下 `list` 输出 provider 的 `[API动态] 在线 0，上限 2`，而 `gamerule foo` 走 `en_us` 英文 |
| `register` / `registerAll` | ✅ 已实现 | 实跑测试模组：注册覆盖 `serverlang.command.list` 后控制台输出 `[API静态] 语言有：...` |
| `registerProvider` 动态翻译 | ✅ 已实现 | 实跑测试模组：provider 接管 `commands.list.players` |
| 模组注册新语言 | ✅ 已实现 | 实跑：测试模组注册 `mod_lang` 后出现在 `/serverlang list` 与 `set` 补全里 |
| `translate` / `translateIn` / `hasTranslation` | ✅ 已实现 | `hasTranslation` 为 true；`translate("键",值)` 走当前语言，`translateIn("zh_cn","键",值)` 走指定语言。`API_VERSION` 升至 `0.2` |
| 重载二义性（`translate(key,args)` vs `translate(language,key,args)`） | ✅ 已实现 | 已删除「语言在前」的 `translate` 重载与固定参数 `translate(key,arg)`，只保留 `translate(String, Object...)` + `translateIn(String,String,Object...)`。`javap` 确认 jar 内 `translate` 只剩一个签名，编译期无法再绑错 |

### 5. 命令与配置链路

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| `/serverlang status|list|set|reload|missing` 注册 | ✅ 已实现 | 实跑五个子命令全部响应，`help` 里能看到 `/serverlang [status|list|missing|reload|set]` |
| `set` 写回 `config/serverlang.json` | ✅ 已实现 | 实跑：`set en_us` 后文件内 `"language": "en_us"` 已落盘 |
| 权限等级 2 | 🟡 待实机 | 代码要求 level 2；控制台是 level 4，服务端侧无法构造「不足权限」的对照，需玩家账号验证 |
| 配置默认值与缺字段补齐 | 🟡 待实机 | 首次启动确实生成了 `config/serverlang.json`，但「删字段后自动补默认」未单独验 |
| `translateVanillaCommandFeedback=false` 完全关闭改写 | ✅ 已实现 | 实跑：开关置 false 重启后，`give Steve stone` / `gamerule foo` / `list` 全部回到原版英文 |
| `missing` 统计 | ✅ 已实现 | 实跑：`zz_empty` 下输出 `Additionally 3 key(s) had no entry in the console language and fell back to en_us (sample: ...)`；无缺口时输出 `自启动以来没有记录到缺失的翻译键。` |

### 6. 构建与发布链路

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| Gradle 8.7 + Architectury Loom 1.3 + Architectury Plugin 3.4 + Yarn 1.20.1+build.10 组合可用 | ✅ 已实现 | `./gradlew :fabric:build :forge:build` 成功，两端各出 jar；构建日志 `Architect Plugin: 3.4.138 / Architectury Loom: 1.4.383` |
| 本地构建不再卡死 | ✅ 已实现 | 已从 `build.gradle` 去掉 `withSourcesJar()`（卡在 `SourceRemapper.createMercuryWithClassPath`）；本地 `./gradlew build` 41 秒完成，连续三次构建均成功 |
| CI 构建（`./gradlew build` + 上传产物） | ✅ 已实现 | GitHub Actions `build` 工作流在 main 上 passing（含 Run 22）；2026-12-26 起拆成 `build-1-20-1`（JDK 17）与 `build-26-4`（JDK 25）两个 job，见 §10 |
| 产物命名 | ✅ 已实现 | 改建后为两个产物：`fabric/build/libs/serverlang-fabric-0.1.0+mc1.20.1.jar`、`forge/build/libs/serverlang-forge-0.1.0+mc1.20.1.jar` |
| 版本约束（`>=1.20 <1.20.2`） | ✅ 已实现 | `fabric.mod.json` 静态声明 |
| 1.20.2 – 1.20.6 兼容 | ⛔ 未实现 | 该版本段 Forge 分裂为 NeoForge，已定为以后单独做；`fabric.mod.json` 的 `minecraft: >=1.20 <1.20.2` 会让不支持的版本在加载期明确拒绝，属预期内的优雅失败 |
| 1.21+ | ⛔ 未实现 | 文本组件 API 已重构，需要单独分支 |

### 7. 跨平台构建链路（Architectury，同一份源码 → 两个 jar）

```
src/main/java（唯一一份源码）
   ├─ :fabric  → serverlang-fabric-<ver>+mc1.20.1.jar  → Fabric Loader 0.15.11
   └─ :forge   → serverlang-forge-<ver>+mc1.20.1.jar   → Forge 47.4.29
```

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| 共享源码被两端各自编译 | ✅ 已实现 | `build.gradle` 用 `srcDirs = [rootProject.src/main/java, <platform>/src/main/java]`；两端 `./gradlew build` 均成功，产物各含完整 `com/lamian/serverlang/**` |
| 根工程不再重复编译共享源码 | ✅ 已实现 | `rootProject.sourceSets.main.{java,resources}.srcDirs = []`，否则根工程会报缺 Minecraft 依赖 |
| 入口拆分（`ServerLangFabric` / `ServerLangForge`） | ✅ 已实现 | 实跑：Fabric 日志 `ServerLang loaded 3 language(s)`；Forge 日志同句（`modloading-worker-0` 线程） |
| 命令注册改为 `CommandRegistrationEvent` | ✅ 已实现 | 实跑两端 `/serverlang status|list|set|reload|missing` 全部响应 |
| 配置目录改为 `Platform#getConfigFolder` | ✅ 已实现 | 实跑两端首启生成 `config/serverlang.json`，`set` 后落盘 |
| 客户端环境被动跳过 | 🟡 待实机 | `Platform.getEnvironment() == Env.SERVER` 才置 `active`，mixin 首行即返回；服务端无法构造客户端对照，需真人客户端装 Forge 版验证 |
| Forge 侧 refmap 生效 | ✅ 已实现 | `serverlang-refmap.json` 内 `sendMessage(...)V → m_213846_(Component)V`；实跑 `time set day` 输出中文，证明 mixin 真的命中（未命中会因 `defaultRequire: 1` 直接崩） |
| Forge 侧 `MixinConfigs` 清单属性 | ✅ 已实现 | `unzip -p ... META-INF/MANIFEST.MF` 可见 `MixinConfigs: serverlang.mixins.json`；移除此属性前实跑会出现 `@Mixin target ... was not found` |
| Fabric 侧 mixin 仍自动带 refmap | ✅ 已实现 | Fabric jar 的 `serverlang.mixins.json` 含 `"refmap": "serverlang-refmap.json"` 且文件存在 |
| `serverlang.mixins.json` 声明 `minVersion` | ✅ 已实现 | 加入 `"minVersion": "0.8"` 后 Forge 启动不再打 `does not specify "minVersion"` 的 ERROR |
| 两端命令输出逐行一致 | ✅ 已实现 | 同一串 9 条命令，两端 `status/list/time set/gamerule/set zh_tw/time set night/set en_us/missing/reload/set xx_yy` 输出文本完全相同 |
| 第三方模组 API 二进制兼容（跨平台改建本身） | ✅ 已实现 | `ServerLangApi`、`TranslationProvider` 签名未改；仅 `ServerLang` 内部由 `implements ModInitializer` 改为静态 `init()`（模组内部类，非公开接口） |
| 包名迁移后两端仍可用 | ✅ 已实现 | 包名 `io.github.railwayloverlm.serverlang` → `com.lamian.serverlang`；两端重新构建并实跑（2026-12-13 复测），`status`/`time set`/`set zh_tw`/`reload` 输出正常，refmap 指向 `com/lamian/serverlang/mixin/MinecraftServerMixin`。**这对已对接模组是破坏性改动**，需改 `import` 后重新编译 |
| 1.20.2+ / NeoForge | ⛔ 未实现 | 未立项；需要新的一套构建与映射 |

### 8. 玩家侧隔离链路

```
玩家客户端 ──[自己执行命令/收广播]──> 客户端语言渲染（不受本模组影响）
```

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| `environment: "server"`，客户端不加载 | 🟡 待实机 | `fabric.mod.json` 已声明；缺客户端实机：装进客户端 `mods/` 应被跳过 |
| 玩家自己的命令反馈不被改写 | 🟡 待实机 | 只拦 `MinecraftServer#sendMessage`，玩家走 `ServerPlayerEntity.sendMessage`；缺客户端实机确认 |
| OP 不会收到 `/serverlang` 的广播回显 | 🟡 待实机 | 回显统一 `sendFeedback(..., false)`；缺客户端实机确认 |
| `/serverlang` 的 Tab 补全 | 🟡 待实机 | 语言列表由 `CommandSource.suggestMatching` 提供；缺客户端实机 |

---

### 9. Windows 控制台显示链路（乱码与字体）

```
模组输出 ──> 原版 Log4j 控制台 appender ──> JVM System.out 字符集（JDK 17 跟随系统代码页 / 18+ 恒 UTF-8）
                                                      └─> 控制台按「当前代码页」解码 ──> 窗口字体渲染字形
```

前两环决定会不会乱码（模组只能检测、不能改），最后一环决定会不会是方块（模组检测不到）。

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| 启动自检入口（仅 `os.name` 为 Windows，`init()` 内一行调用） | ✅ 已实现（服务端已跑过） | `docs/WINDOWS.md` 有调试开关；非 Windows 实跑（A 组）无任何与 Windows 相关的输出，见下文实测记录 |
| 读取控制台代码页（`ProcessBuilder("cmd","/c","chcp")` + 超时强杀） | 🟠 部分 | 代码已写；Linux 上无法执行 `cmd`，真机上 `chcp` 的实际输出解析（含中文标签「活动代码页」）仍未验，只跑过 `-Dserverlang.debug.codepage` 注入路径 |
| 读取 JVM `System.out` 字符集（`stdout.encoding` → `sun.stdout.encoding` → `Charset.defaultCharset()`） | 🟠 部分 | 三级回退代码已写；实跑用的是 `-Dserverlang.debug.stdoutEncoding` 注入，真实属性读取未在 Windows JDK 17/21 上验 |
| 不匹配判定（65001 / 936 / 950 / 932 / 949 / 54936 / 其他） | 🟠 部分 | 两种组合实跑：`936 + UTF-8` 出 WARN（B 组），`65001 + UTF-8` 只有 INFO 不出 WARN（C 组）；其余代码页分支与「`65001` + GBK」反向组合未跑 |
| 启动时的 INFO 一行（代码页 + JVM 编码 + 文档指路） | ✅ 已实现（服务端已跑过） | B 组日志第 68 行：`Windows console detected (code page 936, JVM writes UTF-8)…` |
| 不匹配时的 WARN 一行（含该加的 JVM 参数） | ✅ 已实现（服务端已跑过） | B 组日志第 69 行，原文见 `docs/WINDOWS.md` 第 3 节 |
| 只提示不干预（不设属性、不改代码页、不写文件） | ✅ 已实现（服务端已跑过） | 全类唯一外部调用是只读的 `cmd /c chcp`；无 `System.setProperty`、无配置写入 |
| 异常不影响启动（外层 `catch (Throwable)`） | 🟠 部分 | 兜底已写；未构造异常场景（`cmd` 不存在、超时、非数字输出）实测 |
| 字体问题（`□□□` / `???`） | ⛔ 未实现 | Java 拿不到控制台字体，无法自动检测；只在 `docs/WINDOWS.md` 里给了处置办法，WARN 文案里带一句指向 |

---

### 10. Minecraft 26.4.x Fabric 链路（新增，独立子构建）

```
src/main/java（版本无关：配置 / 语言表 / 自检）
   + fabric264/src/main/java（26.4 专用：入口 / 命令 / 渲染 / Mixin / API）  ── 无 mappings（游戏已去混淆）
        └─ fabric264/gradlew build（Gradle 9.9.4 + Fabric Loom 1.20.2 + JDK 25）
             └─ fabric264/build/libs/serverlang-fabric26_4_1-0.1.0+mc26.4.1.jar ──> Fabric Loader 0.20.1 / MC 26.4.1
```

| 环节 | 状态 | 说明 / 证据 |
|---|---|---|
| 26.4 生态事实核对 | ✅ 已实现 | `meta.fabricmc.net` 有 `26.4`/`26.4.1`；yarn、quilt-mappings 都停在 1.21.11，`intermediary` 对 26.4.1 返回 `0.0.0`（无混淆）；Mojang 版本 JSON 无 `client_mappings`/`server_mappings`，`javaVersion=25`；官方模板 `FabricMC/fabric-example-mod` 分支 `26.4` 的 `build.gradle` 也没有 mappings 行 |
| 构建可用 | ✅ 已实现 | `cd fabric264 && ./gradlew build` 成功（Gradle 9.9.4 / Fabric Loom 1.20.2 / JDK 25.0.5.1）。日志：`BUILD SUCCESSFUL`，产物 182 KB |
| 为什么是独立构建而不是 `:fabric264` 子项目 | ✅ 已实现 | 26.4 需要 Fabric Loom 1.20（要求 Gradle ≥9.9 且构建 JVM 为 Java 25），1.20.1 需要 Architectury Loom 1.3（Gradle 8.7 + JDK 17）。同一 Gradle 构建里换版本会让 Loom 报 `Mod was built with a newer version of Loom` 或使插件静默不生效，因此 `fabric264/` 自带 wrapper，根工程提供 `./gradlew build264` 作为统一入口 |
| `fabric264/build.gradle` 的依赖写法 | ✅ 已实现 | Loom 1.20 取消了 `modImplementation`/`modApi` 配置，改为普通 `implementation`（自动 remap）；沿用旧写法会报 `Could not find method modImplementation()` |
| 构建脚本与 1.20.1 共用源码目录 | ✅ 已实现 | `sourceSets.main.java.srcDirs = [../src/main/java, ./src/main/java]`，resources 同理；`processResources` 排除 1.20.1 的 `serverlang.mixins.json` |
| jar 内容完整 | ✅ 已实现 | `unzip -l`：`com/lamian/serverlang/**` 全部类 + `serverlang-264.mixins.json` + `assets/serverlang/lang/{index,en_us,zh_cn,zh_tw}.json` + `fabric.mod.json`（`environment: server`、`minecraft: ~26.4`、`java: >=25`）+ LICENSE |
| 服务端真机加载 | ✅ 已实现 | Fabric 26.4.1 服务端（Loader 0.20.1，JDK 25，Linux 无头）+ fabric-api 0.170.1+26.4.1 + architectury-fabric 23.3.6：启动日志 `ServerLang loaded 3 language(s): [en_us, zh_cn, zh_tw]`、`console language = zh_cn (fallback = en_us, 3 available)`，无 mixin 报错 |
| Mixin 命中（`sendSystemMessage(Component)` HEAD） | ✅ 已实现 | 实跑 `list` → `当前共有0名玩家在线（最大玩家数为20）：`（原生为英文），证明改写生效 |
| `/serverlang` 五个子命令 | ✅ 已实现 | 实跑：`status` → `控制台语言：zh_cn（已加载 716 条）。回退语言：en_us。共 3 种语言可用。`；`set zh_cn`/`set zh_tw` 成功写回；`list` → `可用语言：en_us, zh_cn, zh_tw`；`missing` → `有 1 个键没有翻译，前几个：commands.time.set.time_marker`；`reload` → `语言文件已重载，共 3 种语言可用。` |
| 26.4 权限谓词改造 | ✅ 已实现 | 26.4 删掉 `hasPermissionLevel`，且 fabric-command-api-v2 拒绝裸 lambda（`Unsupported predicate`）。改为 `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)`，服务端注册通过 |
| 26.4 参数类型改造 | ✅ 已实现 | `StringArgumentType.word()` 不是 `SerializableArgument`，注册即崩（`Invalid argument type: string()`）。改用原版 `StringArgument.word()` / `StringArgument.getString(...)` |
| 26.4 补全改造 | 🟡 待实机 | `SharedSuggestionProvider` 已在 26.4 删除，且 `.suggests(...)` 只接受 Fabric 认得的包装（`Invalid suggestion type`）。现用 `SuggestionProviders.serverOnly(...)` + `SuggestionContext.suggest(...)`；服务端注册已通过，**补全列表本身只有玩家客户端按 Tab 才能看到** |
| 缺失键的原版兜底 | ✅ 已实现 | 26.4 新增了 1.20.1 词典里没有的键（如 `commands.time.set.time_marker`）。缺失时先查 `Language.getInstance()`，再退回键名：实跑 `time set day` → `Set minecraft:overworld to time marker minecraft:day`（修复前为裸 key），`missing` 仍计入统计 |
| 26.4 渲染路径改造 | ✅ 已实现 | `Text`→`Component`、`getContent`→`getContents`、`contents.visit(...)` 在 26.4 改名 `visitUnbounded(...)`；编译与实跑均通过（`list`、`time set`、`set zh_tw` 三条命令含可翻译+占位符+字面三种内容） |
| `ServerLangApi` 在 26.4 的类型替换 | 🟠 部分 | 26.4 用 `CommandSource` + `sendSystemMessage`（1.20.1 是 `CommandOutput` + `sendMessage`），`API_VERSION` 仍是 `"0.2"` 但签名类型随版本不同。已对接 1.20.1 的模组不能用同一份源码同时编两个版本；26.4 侧暂无第三方模组实测 |
| CI 构建 26.4 | ✅ 已实现 | `.github/workflows/build.yml` 拆成 `build-1-20-1`（JDK 17）与 `build-26-4`（JDK 25，`working-directory: fabric264`）两个 job；提交 `335663e` 的 Run 22 在 main 上 passing，两条线各上传一个 artifact |
| 26.4.1 以外的小版本（26.4.x） | 🟠 部分 | `fabric.mod.json` 声明 `minecraft: ~26.4`，理论上覆盖 26.4.x；只实跑过 26.4.1 |

---

## 二、实机测试清单

> 只列**客户端才能验证**的项。服务端能验的（启动日志、控制台输出、命令返回值、配置文件读写、jar 内容）不在这里重复，已在上面的状态表里给了实跑证据。
> 目前这些项一条都没测过。

### P0 不测就可能坏 / 影响核心体验

- [ ] 玩家执行 `/give`、`/tp` 后，自己聊天栏仍是客户端语言，没有被服务端中文顶掉
- [ ] 服务端切到 `zh_cn` 时，在线玩家界面无异常：不出现未翻译 key、不出现乱码方块
- [ ] 中文客户端 + 英文服务端（`language=en_us`）同时成立时，玩家侧仍全中文
- [ ] 多名玩家在线时切换控制台语言，任何玩家界面都不受影响、不重连

### P1 边界与回归

- [ ] OP 玩家能看到 `/serverlang` 的 Tab 补全，且补全列表与 `/serverlang list` 一致
- [ ] OP 玩家执行 `/serverlang set zh_cn` 时，自己聊天栏**不**出现该命令的回显（`broadcastToOps=false` 的预期表现）
- [ ] 非 OP 玩家执行 `/serverlang` → 客户端提示无权限（对应状态表里「权限等级 2」那条）
- [ ] 把本模组丢进客户端 `mods/` 启动，加载器跳过它、无报错（`environment: "server"` 的预期表现）
- [ ] 玩家发出含中文的命令参数（如 `/say 你好`）时，控制台与玩家侧都正常显示，不乱码

### P2 顺手看

- [ ] 装了 ModMenu 的客户端不列出 ServerLang
- [ ] Forge 客户端误装 `serverlang-forge` 后能正常进游戏（Forge 没有 `environment` 元数据字段，靠 `Env.SERVER` 运行时判断跳过），控制台输出不受影响
- [ ] 玩家断线重连后界面正常，无残留提示
- [ ] 服务端把语言来回切几次（`zh_cn` ↔ `en_us`），客户端表现始终一致
- [ ] 26.4.1 客户端进服后，OP 按 Tab 应看到 `status/list/missing/reload/set` 与语言代码补全（状态表 §10「26.4 补全改造」那条只能这样验）

---

## 三、实测记录（测完往这里填）

| 日期 | 环境（服务端版本 / 客户端版本 / 语言对） | 结果 | 备注 |
|---|---|---|---|
| 2026-12-11 | Fabric Loader 0.15.11 + MC 1.20.1 + fabric-api 0.92.2，JDK 17，Linux 无头；无客户端 | 控制台侧全项通过，发现 3 个问题（1 个已修） | 见下方「本轮实跑发现」；全程无玩家连接 |
| 2026-12-12 | 同上 + 自建 API 测试模组 `serverlang-api-test` | API 链路全通；回退到英文、provider 优先级、坏文件降噪、`missing` 双计数均按预期 | 死亡消息与进出服文案只做了静态核对（键在、占位符对），没有真人客户端触发 |
| 2026-12-13 | Fabric Loader 0.15.11 + MC 1.20.1 + Architectury API 9.2.14 + fabric-api 0.92.2，JDK 17，Linux 无头 | 跨平台改建后 Fabric 端 9 条命令全通过，mixin 生效 | 首启需下载 loader 与 MC 服务端，约 2 分钟 |
| 2026-12-13 | Forge 1.20.1-47.4.29 + Architectury API 9.2.14，JDK 17，Linux 无头 | Forge 端同一串命令输出与 Fabric 逐行一致 | 首次启动曾因首启工件（`ImmediateWindowHandler` 阶段 coremod 报错）崩一次，二次启动即正常；无模组/仅 Architectury/两者齐装三种组合均已对照 |
| 2026-12-13 | 包名迁移后复测：Fabric Loader 0.15.11 / Forge 47.4.29，各装 Architectury API 9.2.14 | 两端均正常，mixin 仍命中，输出与迁移前一致 | 迁移只动 Java 包名，模组 id、配置路径、语言资源路径未变 |
| 2026-12-13 | 包名定为 `com.lamian.serverlang` + 清理 `translate` 重载后复测：同上两端 | 两端 `status`/`time set`/`set zh_tw`/`time set night`/`reload` 全部正常，输出与清理前一致 | 折叠重载只影响 API 使用者，不影响命令链路；`javap` 确认只剩一个 `translate` 签名 |
| 2026-12-26 | Fabric Loader 0.15.11 + MC 1.20.1 + fabric-api 0.92.2 + Architectury API 9.1.12，JDK 17，Linux 无头；无客户端 | A 组（无调试开关）Windows 自检完全静默，`status`/`list` 输出与改前一致 | 证明非 Windows 分支不产生任何额外输出 |
| 2026-12-26 | 同上，`-Dserverlang.debug.forceWindows=true -Dserverlang.debug.codepage=936 -Dserverlang.debug.stdoutEncoding=UTF-8` | B 组：INFO 一行列出代码页 936 与 JVM UTF-8，随后 WARN 一行给出 `chcp 65001` / `-Dstdout.encoding=GBK` 两种改法 | 复现了「简体中文 Windows + JDK 18+」这一最常见乱码组合；输出原文见 `docs/WINDOWS.md` |
| 2026-12-26 | 同上，`-Dserverlang.debug.codepage=65001 -Dserverlang.debug.stdoutEncoding=UTF-8` | C 组：只有 INFO，无 WARN | 匹配时不误报 |
| 2026-12-26 | Fabric Loader 0.20.1 + MC 26.4.1 + fabric-api 0.170.1+26.4.1 + architectury-fabric 23.3.6，JDK 25，Linux 无头；无客户端 | 26.4 侧 `status`/`list`/`set zh_cn`/`set zh_tw`/`missing`/`reload` 全部响应，中文输出正常，缺失键回退英文原句 | 注册期先后踩到 3 个 26.4 破坏性改动（权限谓词、`StringArgument`、建议包装），修完才起得来；日志 `mctest-logs/264-server-20261226.log` |

### 本轮实跑发现（2026-12-11）

1. **已修**：`command.*` 这 7 个键没进内置语言包，导致 `/tp`、`/gamerule foo` 这类语法错误在控制台打印裸 key（`command.unknown.command`、`command.context.here`）。已按官方 1.20.1 语言文件补齐 `en_us` / `zh_cn` / `zh_tw`，复测输出为 `未知或不完整的命令，错误见下` + `tp<--[此处]`，`serverlang missing` 归零。
2. **待定**：回退语言也查不到 key 时，控制台会打印 key 本身而不是英文原文（内置词典只收了命令相关的键）。要不要在缺失时改印一个显式标记（如 `<missing: key>`）需要决定。
3. **已修**：外部语言文件是坏 JSON 时会输出完整 Gson 堆栈；现在只打一行 `WARN` 带原因。

### 第二轮修复（2026-12-12）

针对「玩家进出服 / 死亡会在控制台打印裸 key」这条硬伤，做了如下改动，并全部实跑复核：

1. `en_us` 改为内置 1.20.1 原版完整语言文件（6217 条），作为最终兜底层——任何语言查不到的键都回退成英文原句，不再打印 key。
2. `zh_cn` / `zh_tw` 补齐 `death.*`（99 条）、`multiplayer.player.*`（4 条）、其余 `chat.*`，共 716 条。
3. 查表顺序调整为「当前语言 → 动态 provider → 回退语言 → 键」，provider 因此可以覆盖某个语言没翻的原版键（实跑已确认 `zz_empty` 下能接管 `commands.list.players`）。
4. `ServerLangApi` 新增 `translateIn(language, key, args...)`。2026-12-13 进一步删除了「语言在前」的 `translate` 重载，二义性从签名层面消失（API_VERSION 0.2）。
5. `/serverlang missing` 增加「只能由回退语言回答」的键统计。
6. 坏 JSON 只打一行 WARN；`build.gradle` 去掉 `withSourcesJar()`，本地构建恢复正常。

**仍未验证**：`death.*` / `multiplayer.player.*` 的中文只在词典层面核对过（键存在、占位符数量一致），没有真人客户端在控制台触发过；玩家侧隔离链路仍是 🟡。