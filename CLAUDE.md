<!-- last updated: 2026-07-14 — tracks the codebase; refresh (and bump the date) when the workflow/doc layout below changes. -->

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

The committed, pushable working instructions. It states the essentials and points
to the detailed sources of truth (keep those authoritative):

- **`.github/copilot-instructions.md`** — full working strategy.
- **`ui-plan.md`** (repo root) — the Blueprint DSL design spec (target API, node model, reconciler).
- **`.llm/`** — architecture and other design/agent docs. **Create this folder as needed**; put new docs under `.llm/<name>/`, not at the repo root.
- **`INSTRUCTIONS.GIT.md`** (repo root) — branch / versioning / release model.
- **`README.md`** (repo root) — upstream Fabric mod *template* docs; largely stale for Blueprint work.

## What this is

**Blueprint UI** is a **client-side Fabric library mod** whose goal is **Blueprint**, a JSX-like declarative UI DSL for building Minecraft `Screen`s in plain Java (static factories, varargs, records, lambdas — no codegen). **The DSL is not built yet**: `ui-plan.md` is the full design spec; the current `src/` is only the mod scaffold — `BlueprintUI` (shared `MOD_ID`/logger), `BlueprintUIClient` (client entrypoint, registers Cloth `AutoConfig`), and the `config/` Cloth Config + Mod Menu integration. The mod/package is `com.obscure.blueprintui` (ui-plan.md's examples say `com.obscure.blueprint` — follow the actual `blueprintui`).

## Stack

- Minecraft `26.2`, Fabric (Loader `0.19.3`, API `0.153.0+26.2`, Loom `1.17-SNAPSHOT`), **Mojang mappings (never Yarn)**, **Java 25**. Gradle wrapper `9.5.1` (Loom 1.17 needs Gradle ≥ 9.5).
- **Loom 1.17 on MC 26.x no longer remaps mods** (Mojang mappings ship deobfuscated) → mod deps use plain `implementation`, **not** `modImplementation`/`modApi`.
- **Split source sets**: `src/main` (common) + `src/client` (client-only). This is a `client`-environment mod, so widgets/screens/the DSL runtime belong in `src/client`.
- Versioning is derived — `build.gradle` builds `v${mod_version}+mc-${minecraft_version}` from `gradle.properties` and `processResources` expands `${version}` into `fabric.mod.json`. Bump `mod_version`; never hardcode.
- **Decompiled sources are fetched on demand, NOT git submodules** (both trees are gitignored). Populate once with `./tools.sh get_decomps`:
  - `mc_decompiled/sources/26.2/client_src/` — MC 26.2 **client** source, CFR-decompiled from the Mojang client jar. Client-only mod → **no `common_src`**. NOT produced by `./gradlew genSources`.
  - `fabric_decompiled/sources/0.153.0+26.2/` — fabric-api @ tag `0.153.0+26.2`, a shallow clone with `.git` stripped.

## Commands

```bash
./gradlew build                       # compile + build the mod jar (Java 25)
./gradlew runClient                   # launch the Minecraft client with the mod
./gradlew test                        # JUnit 5 tests (must NOT load Minecraft)
./gradlew test --tests "com.obscure.blueprintui.SomeTest.method"   # single test
```

## How to work here (essentials)

1. **Implement first** from prior knowledge + the local caches (`*_decompiled/.index/`, `*_decompiled/.knowledge/`). Do **not** browse decompiled sources up front by default.
2. **Verify by compiling:** `./gradlew build`. No need to verify GUI/runtime — the user provides screenshots/output when needed.
3. **Only inspect the decompiled `client_src/` (MC) or `sources/` (Fabric) if it does not compile** or behavior is genuinely unclear. Up-front browsing is allowed for niche APIs, but not preferred.
4. **Cache as you go:** when you DO consult sources, record just-enough verified facts (plain text, terse, not markdown) so the research isn't repeated:
   - `*_decompiled/.index/{version}/{fully.qualified.ClassName}.txt` (flat, no package dirs; version `26.2` for MC, `0.153.0+26.2` for Fabric) and `*_decompiled/.knowledge/{topic}.txt`. See each dir's `_GUIDE.txt`.
5. **Match Mojang mappings exactly**; never use Yarn names or mix namespaces; don't invent APIs — verify against the decompilation if unsure.

## Git & release (see `INSTRUCTIONS.GIT.md`)

- Branches are `<mc>-staging` (do all work here; currently `26.2-staging`) and `<mc>-main` (**protected, PR-only**). A merged `staging → main` PR triggers publishing.
- **Bump `mod_version` in `gradle.properties` before each release** (duplicate versions are blocked). **Never** commit to `-main`, merge `main` back into `staging`, or delete a workflow file from `staging`. CI is live (`.github/active` is `true`).

## Keep docs fresh

Every doc that tracks the codebase (this file, `.github/copilot-instructions.md`, `ui-plan.md`, `.llm/**`) carries a date. When you change code a doc describes, update the doc and bump its date in the same pass. Park features as `DISABLED` with a date instead of deleting their docs.
