# Commands / 命令

Every command this mod adds, what it does, and what it prints.
本模组新增的全部命令、作用与输出。

- Mod id: `serverlang` · permission level 2 (operator) for everything · no aliases.
- 模组 id `serverlang`；所有命令都要求权限等级 2（OP）；没有别名。
- The console always satisfies level 2, so these commands work on the server console directly.
- 控制台天然满足权限等级 2，因此可以直接在服务端控制台里执行。
- The command tree is identical on Fabric and Forge — it is registered through Architectury's `CommandRegistrationEvent`, so the syntax, output and tab completion below apply to both jars.
- Fabric 与 Forge 两端的命令树完全相同（经 Architectury 的 `CommandRegistrationEvent` 注册），下面的语法、输出与补全对两个 jar 都适用。

---

## English

| Command | What it does | Side effects |
| --- | --- | --- |
| `/serverlang` | Same as `/serverlang status` | none |
| `/serverlang status` | Shows the active console language, how many entries that language currently has, the fallback language and how many languages are available | none |
| `/serverlang list` | Lists every language the server can switch to, sorted, as one line | none |
| `/serverlang set <language>` | Switches the console language immediately and writes it to `config/serverlang.json` | rewrites the config file; affects every later console line |
| `/serverlang reload` | Re-reads the bundled language files and every `config/serverlang/lang/*.json` | drops keys registered by other mods' *file* overrides; API registrations survive |
| `/serverlang missing` | Reports keys the console asked for but the current language could not answer | counters are per server run; nothing is written to disk |

### `/serverlang` and `/serverlang status`

Prints one line:

```
控制台语言：zh_cn（已加载 716 条）。回退语言：en_us。共 3 种语言可用。
```

- “已加载 N 条” counts **bundled + external + API-registered** entries for that language, so it changes when you drop a file into `config/serverlang/lang/`.
- “共 N 种语言可用” counts every language code the server knows about, including ones contributed by other mods.

### `/serverlang list`

```
可用语言：en_us, zh_cn, zh_tw
```

The same list feeds the tab completion of `/serverlang set`.

### `/serverlang set <language>`

Accepts the codes shown by `/serverlang list`. On success:

```
控制台语言已切换为 zh_cn（716 条）。
```

On an unknown code it refuses with `未知语言：<input>` and returns 0 (a failed result), leaving the current language untouched. The value is persisted to `config/serverlang.json` before the reply is printed, so it survives a restart. Codes are matched case-insensitively and stored in their canonical spelling.

### `/serverlang reload`

```
语言文件已重载，共 3 种语言可用。
```

- Re-reads `assets/serverlang/lang/index.json` plus the files it names, then every `*.json` in `config/serverlang/lang/`.
- A malformed file is skipped with one `WARN` line naming the file and the reason; the rest still loads.
- Keys registered through `ServerLangApi` are **not** cleared — a reload never breaks a mod integration.
- The currently selected language is kept; if it disappeared (its external file was deleted) the console keeps the code and falls back to the fallback language for lookups.

### `/serverlang missing`

Two independent counters:

```
Additional 3 key(s) had no entry in the console language and fell back to en_us (sample: command.context.here, command.unknown.argument, serverlang.command.set)
```

- **no entry anywhere** (`ServerLangApi` / external / bundled / fallback): the console had to print the raw key. Shown as `N key(s) had no translation, first ones: ...`.
- **no entry in the current language, but the fallback language had one**: the console printed English instead of the requested language. That is usually harmless (vanilla UI strings), but a key you expected to be translated showing up here means your language file is missing it.

When both counters are empty:

```
自启动以来没有记录到缺失的翻译键。
```

### Notes

- Nothing here re-registers or shadows vanilla commands; the mod only changes how their output is rendered.
- Because the reply to a command is itself a console message, `/serverlang set <other>` prints its confirmation in the **newly selected** language.
- Tab completion: `/serverlang <TAB>` → `status`, `list`, `missing`, `reload`, `set`; `/serverlang set <TAB>` → every known language code.

---

## 中文

| 命令 | 作用 | 副作用 |
| --- | --- | --- |
| `/serverlang` | 等价于 `/serverlang status` | 无 |
| `/serverlang status` | 查看当前控制台语言、该语言当前词条数、回退语言、可用语言总数 | 无 |
| `/serverlang list` | 一行列出服务端可切换的全部语言 | 无 |
| `/serverlang set <语言>` | 立即切换控制台语言，并写入 `config/serverlang.json` | 改写配置文件；影响之后所有控制台输出 |
| `/serverlang reload` | 重新读取内置语言文件与 `config/serverlang/lang/*.json` | 外部文件里被删掉的语言会消失；通过 API 注册的键不会丢 |
| `/serverlang missing` | 报告控制台要过、但当前语言答不上来的键 | 计数仅在本次运行内累计，不落盘 |

### `/serverlang` 与 `/serverlang status`

输出一行：

```
控制台语言：zh_cn（已加载 716 条）。回退语言：en_us。共 3 种语言可用。
```

- 「已加载 N 条」统计的是该语言**内置 + 外部 + API 注册**三层合并后的条目数，往 `config/serverlang/lang/` 丢文件后这个数会变。
- 「共 N 种语言可用」包含其它模组注册进来的语言代码。

### `/serverlang list`

```
可用语言：en_us, zh_cn, zh_tw
```

这份列表同时是 `/serverlang set` 的 Tab 补全来源。

### `/serverlang set <语言>`

接受 `/serverlang list` 里出现的代码。成功时：

```
控制台语言已切换为 zh_cn（716 条）。
```

代码不存在时回 `未知语言：<输入>` 并以失败结果返回，当前语言保持不变。语言值在回显前就已落盘到 `config/serverlang.json`，重启后仍然有效。匹配不区分大小写，保存时统一成规范写法。

### `/serverlang reload`

```
语言文件已重载，共 3 种语言可用。
```

- 重新读取 `assets/serverlang/lang/index.json` 及其列出的文件，再读 `config/serverlang/lang/` 下所有 `*.json`。
- 单个文件格式错误会被跳过，只打一行 `WARN`（含文件名与原因），其余照常加载。
- 通过 `ServerLangApi` 注册的键**不会被清除**，重载不会破坏依赖本模组的第三方集成。
- 当前语言保持不变；如果该语言的外部文件被删掉了，控制台仍保留这个代码，查表时走回退语言。

### `/serverlang missing`

两个互相独立的计数：

```
另有 3 个键当前语言没有、已回退到 en_us（前几个：command.context.here, command.unknown.argument, serverlang.command.set）
```

- **哪儿都查不到**（API / 外部 / 内置 / 回退语言全都没有）：控制台只能打印键本身，输出 `有 N 个键没有翻译，前几个：...`。
- **当前语言没有、但回退语言有**：控制台打的是英文而不是目标语言。多数情况无伤（原版界面类文案），但如果你以为已经翻好的键出现在这里，说明语言文件漏了。

两个计数都为空时：

```
自启动以来没有记录到缺失的翻译键。
```

### 补充说明

- 这里没有任何命令会重新注册或覆盖原版命令，模组只改变它们输出的呈现方式。
- 命令回显本身也是控制台消息，所以 `/serverlang set <其它语言>` 的确认语会用**切换后**的语言打印。
- Tab 补全：`/serverlang <TAB>` → `status`、`list`、`missing`、`reload`、`set`；`/serverlang set <TAB>` → 所有已知语言代码。