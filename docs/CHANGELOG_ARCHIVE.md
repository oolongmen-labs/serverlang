# Changelog archive / 更新记录归档

README 的更新记录只保留最近 20 条，更早的条目按原样搬到这里，最新归档在最上面。

The README changelog keeps the latest 20 entries only; older ones are moved here verbatim, newest archive first.

---

## Earlier build and documentation entries (archived 2026-12-26)

- `/serverlang missing` also reports keys that only the fallback language could answer.
- Build: dropped `withSourcesJar()`, which made a local `./gradlew build` hang at `:remapping sources`.
- Added the seven `command.*` keys (`command.unknown.command`, `command.context.here`, `command.unknown.argument`, …) to all three language files: syntax errors such as `/tp` or `/gamerule foo` used to print the raw key on the console. The bundled set is now 580 vanilla keys per language.
- Ran a dedicated-server smoke test (Fabric Loader 0.15.11, Minecraft 1.20.1, fabric-api 0.92.2): command feedback, argument errors, `list`, `gamerule`, the external language file, the broken-file fallback and the `translateVanillaCommandFeedback` switch were all checked against real console output.
- Added `docs/STATUS.md`: per-chain status (artifact → transport → consumer) with evidence for each link, the client-only test checklist in P0/P1/P2, and an empty test record table.
- 补齐 `command.*` 这 7 个键（`command.unknown.command`、`command.context.here`、`command.unknown.argument` 等）到三个语言文件：此前 `/tp`、`/gamerule foo` 这类语法错误会在控制台打印裸 key。内置键数现为每种语言 580 条原版键。
- 做了一次专用服务端实跑（Fabric Loader 0.15.11、Minecraft 1.20.1、fabric-api 0.92.2）：命令反馈、参数错误、`list`、`gamerule`、外部语言文件、坏文件兜底和 `translateVanillaCommandFeedback` 开关都对着真实控制台输出核过。
- 新增 `docs/STATUS.md`：按链路列出状态（产物 → 传输/服务 → 消费端）与每环证据，附 P0/P1/P2 实机测试清单和空的实测记录表。
- README 增加文档索引表；此后每次功能改动除了更新记录，`docs/STATUS.md` 的状态列也要一起改。

---

## Documentation index rule (archived 2026-12-26)

- README gained a documentation index table; every future feature change has to update both the changelog and the status columns in `docs/STATUS.md`.

---

## 0.1.0 — first release (archived 2026-12-13)

- Console rewrite mixin on `MinecraftServer#sendMessage(Text)`, keeping the vanilla logger and log layout.
- Layered language store: API registrations, external `config/serverlang/lang/*.json`, bundled resources, fallback language.
- `/serverlang` with `status`, `list`, `set`, `reload`, `missing`.
- JSON config with language, fallback, switch and missing-key logging options.
- Bundled `en_us`, `zh_cn`, `zh_tw`: 573 vanilla command keys each (`commands.*`, `argument.*`, `parsing.*`, `chat.type.*`) plus the mod's own command messages.
- Public API: `ServerLangApi.register`, `registerAll`, `registerProvider`, `translate`, `resolve`, `send`, `languages`.
- GitHub Actions build workflow.