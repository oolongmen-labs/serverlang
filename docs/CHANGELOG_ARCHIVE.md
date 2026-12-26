# Changelog archive / 更新记录归档

README 的更新记录只保留最近 20 条，更早的条目按原样搬到这里，最新归档在最上面。

The README changelog keeps the latest 20 entries only; older ones are moved here verbatim, newest archive first.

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