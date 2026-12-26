# Windows 控制台中文显示 / Chinese on the Windows console

本模组把控制台输出换成中文后，Windows 上最容易撞到的两个问题。它们**不是同一个问题**，处理方式完全不同，先花十秒分清。

Two separate problems show up once the console speaks Chinese on Windows. They are **not the same problem** and have different fixes — spend ten seconds telling them apart first.

| 你看到的 | 病因 | 去哪一节 |
|---|---|---|
| `鎺у埗鍙�`、`æŽ§åˆ¶å°`、`æ—¶é—´` 这类「看着像乱码的字母」 | 代码页与 JVM 输出编码不一致 | [2. 编码](#2-编码按-jdk-版本对症--encoding-match-your-jdk) |
| `□□□`、`???`、整个窗口连英文都显示不出来 | 控制台字体不含中文字形 | [1. 字体](#1-字体conhost-的默认字体没有中文--font) |

> 判断口诀：**方块 = 字体，乱码 = 编码**。

---

## 1. 字体：conhost 的默认字体没有中文 / Font

`cmd.exe` 的老控制台（conhost）默认字体是「点阵字体」或 `Consolas`，两者都不含 CJK 字形，中文一律画成方块。微软自己的文档也写明：非 437 代码页要在 TrueType 字体的命令提示符窗口里才能正确显示。

Two options:

- **用 Windows Terminal**（最省事）。它有字体回退，中文自动能显示；把它设为默认终端后，直接 `java -jar` 就正常。
- **留在 cmd**：窗口标题栏右键 → 属性 → 字体 → 选 **新宋体 / 宋体**（TrueType），不要用「点阵字体」。

字体修好后如果变成「乱码」而不是「方块」，说明还有编码问题，继续看下一节。

---

## 2. 编码：按 JDK 版本对症 / Encoding: match your JDK

Windows 控制台本身是一格一格的字符单元，程序输出的字节要按**当前代码页**解码后才会填进格子；代码页和字节编码对不上就是乱码。简体中文 Windows 的默认代码页是 **936（GBK）**，UTF-8 是 **65001**。

关键在 JDK 版本的默认字符集：

| JDK | `System.out` 默认编码 | 936 控制台上的结果 |
|---|---|---|
| 17 | 跟随系统代码页 → 简体中文下是 GBK | 正常（只要字体对） |
| 18 及以上（18 / 21 …） | **UTF-8**（JEP 400） | **乱码** |

Minecraft 1.20.1 只要求 Java 17，但很多人拿 JDK 21 去跑——这正是最常见的乱码来源。

### 方案 A（推荐）：全链路 UTF-8

启动脚本里先切代码页，再让 JVM 也输出 UTF-8。**两边必须一致**：

```bat
@echo off
chcp 65001 >nul
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 ^
     -Xmx4G -jar server.jar nogui
pause
```

- `chcp 65001` 只影响当前窗口，所以写进 `start.bat`。
- `-Dstdout.encoding` / `-Dstderr.encoding` 是 JDK 19+ 的属性；JDK 17 上它们被忽略，而 17 默认本来就是 GBK，配合 `chcp 65001` 时请显式加 `-Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8`。

### 方案 B：留在 GBK，不动控制台

不想改代码页就反过来，让 JVM 输出 GBK：

```bat
java -Dstdout.encoding=GBK -Dstderr.encoding=GBK -Xmx4G -jar server.jar nogui
```

（JDK 17 上默认就是 GBK，可以不加参数。）

### 别混着来

`logs/latest.log` 和控制台用的是同一套编码。如果你用方案 A 启动，日志就是 UTF-8；用方案 B 就是 GBK。**一个服务器固定一种**，否则换个编辑器打开日志照样乱。

---

## 3. 模组做了什么、没做什么 / What the mod does and does not do

**没做**：模组改不了控制台的代码页。它的输出走原版 `MinecraftServer#sendMessage(Text)` → 原版 Log4j 控制台 appender，字节编码完全由 JVM 和终端决定，所以这属于启动脚本的职责。

**做了**：Windows 上启动时会打一行自检，把当前代码页和 JVM 的 `System.out` 编码打出来；两者不可能同时显示中文时，再补一行 `WARN` 告诉你该加什么参数。它只提示，不改任何东西，任何异常都会被吞掉，非 Windows 平台完全静默。

正常情况下你会看到：

```
[12:00:00] [main/INFO]: ServerLang: Windows console detected (code page 65001, JVM writes UTF-8). If Chinese looks wrong, see docs/WINDOWS.md (...)
```

不匹配时多一行：

```
[12:00:00] [main/WARN]: ServerLang: console code page is 936 but the JVM writes UTF-8, so Chinese will be mojibake; run `chcp 65001` first, or add -Dstdout.encoding=GBK -Dstderr.encoding=GBK
```

字体问题检测不到（Java 拿不到控制台字体），所以看到方块时只能靠上面第 1 节处理。

**语言文件不受影响**：`LanguageStore` 与 `ServerLangConfig` 读写 JSON 一律显式 `StandardCharsets.UTF_8`，不跟随默认字符集，怎么调 JVM 参数都不会把 `zh_cn.json` 读坏。

---

## 4. 自检的调试开关 / Test hooks for the check

自检只在 Windows 触发，但可以用下面三个系统属性在任意平台上验证它的判断逻辑（写进 `java` 参数即可）：

The check only fires on Windows. To exercise it elsewhere, pass these system properties:

| 属性 | 作用 |
|---|---|
| `-Dserverlang.debug.forceWindows=true` | 假装运行在 Windows 上 |
| `-Dserverlang.debug.codepage=936` | 跳过 `cmd /c chcp`，直接指定代码页 |
| `-Dserverlang.debug.stdoutEncoding=UTF-8` | 跳过 JVM 属性读取，直接指定 `System.out` 编码 |

例如在 Linux 上复现「936 + UTF-8」这种最常见的乱码组合：

```bash
java -Dserverlang.debug.forceWindows=true -Dserverlang.debug.codepage=936 \
     -Dserverlang.debug.stdoutEncoding=UTF-8 -jar fabric-server.jar nogui
```

---

## English summary

Two independent failure modes on Windows:

- **Boxes / `???`** — the console font has no CJK glyphs. conhost defaults to raster or `Consolas`. Fix: use Windows Terminal (font fallback), or set the console font to 新宋体 (a TrueType CJK font).
- **Mojibake** — the console code page and the bytes the JVM writes to `System.out` disagree. Simplified Chinese Windows defaults to code page 936 (GBK); UTF-8 is 65001. JDK 17 follows the system code page, JDK 18+ writes UTF-8 (JEP 400), so a 1.20.1 server on JDK 21 is garbled out of the box.

Pick one consistent combination and put it in `start.bat`:

- UTF-8 everywhere: `chcp 65001` + `-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8` (JDK 17: `-Dsun.stdout.encoding=UTF-8`).
- Stay on GBK: `-Dstdout.encoding=GBK -Dstderr.encoding=GBK`, or nothing at all on JDK 17.

`logs/latest.log` uses the same encoding as the console, so pick one and keep it.

The mod cannot change the console code page — its output goes through vanilla's Log4j console appender. What it does add is a one-shot Windows check that prints the active code page and the JVM's stdout encoding, plus a `WARN` with the exact flags when the pair cannot render Chinese. It reports and never intervenes, swallows all errors, and is silent off Windows. Language files are read and written with an explicit UTF-8 charset, so no JVM flag can corrupt them.

`-Dserverlang.debug.forceWindows`, `-Dserverlang.debug.codepage` and `-Dserverlang.debug.stdoutEncoding` let the check be exercised on any platform.