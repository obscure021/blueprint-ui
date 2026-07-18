<!-- last updated: 2026-07-18 — tracks the codebase; refresh (and bump the date) when the workflow/doc layout below changes. -->

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

The committed, pushable working instructions. It states the essentials and points
to the detailed sources of truth (keep those authoritative):

- **`.github/copilot-instructions.md`** — full working strategy.
- **`.llm/`** — architecture and other design/agent docs. **Create this folder as needed**; put new docs under `.llm/<name>/`, not at the repo root.
- **`INSTRUCTIONS.GIT.md`** (repo root) — branch / versioning / release model.
- **`README.md`** (repo root) — upstream Fabric mod *template* docs; largely stale for Blueprint work.

## What this is

**Blueprint UI** is a **client-side Fabric library mod** whose goal is **Blueprint**, a JSX-like declarative UI DSL for building Minecraft `Screen`s in Java.

## Stack

- Minecraft `26.2`, Fabric (Loader `0.19.3`, API `0.153.0+26.2`, Loom `1.17-SNAPSHOT`), **Mojang mappings (never Yarn)**, **Java 25**. Gradle wrapper `9.5.1` (Loom 1.17 needs Gradle ≥ 9.5).
- **Loom 1.17 on MC 26.x no longer remaps mods** (Mojang mappings ship deobfuscated) → mod deps use plain `implementation`, **not** `modImplementation`/`modApi`.
- **Multi-module build** (one Gradle build, root `settings.gradle`): `projects/core` (the library), `projects/processor` (annotation processor), `projects/example` (example mod). The example **never** depends on `project(":core")` — it resolves the published `com.obscure.blueprintui:blueprintui` artifact from Maven Local like an external consumer; its compile/runClient tasks republish core + processor first automatically.
- **Split source sets** (core and example): `src/main` (common) + `src/client` (client-only). These are `client`-environment mods, so widgets/screens/the DSL runtime belong in `src/client`.
- Versioning is derived — `build.gradle` builds `v${mod_version}+mc-${minecraft_version}` from `gradle.properties` and `processResources` expands `${version}` into `fabric.mod.json`. Bump `mod_version`; never hardcode.
- **Decompiled sources are fetched on demand, NOT git submodules** (both trees are gitignored). Populate once with `./tools.sh get_decomps`:
  - `mc_decompiled/sources/26.2/client_src/` — MC 26.2 **client** source, CFR-decompiled from the Mojang client jar. Client-only mod → **no `common_src`**. NOT produced by `./gradlew genSources`.
  - `fabric_decompiled/sources/0.153.0+26.2/` — fabric-api @ tag `0.153.0+26.2`, a shallow clone with `.git` stripped.

## Commands

```bash
./gradlew build                       # compile + build every module (Java 25)
./gradlew :core:runClient             # launch the MC client with the library only
./gradlew :example:runClient          # republish core+processor to Maven Local, run the example mod
./gradlew test                        # JUnit 5 tests (must NOT load Minecraft)
./gradlew test --tests "com.obscure.blueprintui.SomeTest.method"   # single test
./fix.sh [task]                       # publish core+processor to Maven Local, then run :example:<task> (default runClient)
```

Always qualify `runClient` with a module (`:core:` / `:example:`) — the bare task name now matches both and would launch two clients. After bumping `mod_version`, `:example` can't configure until the new version reaches Maven Local (Loom resolves at configuration time, before any `dependsOn` republish runs). Use **`./fix.sh [task]`** (repo root) — it does the two-pass bootstrap for you: publishes core+processor first, then runs `:example:<task>` (default `runClient`; extra args pass through to Gradle). Equivalent manual bootstrap: `./gradlew :core:publishToMavenLocal :processor:publishToMavenLocal --configure-on-demand`. Note the same config-time trap hits a bare `./gradlew build` after a bump (it configures `:example` too), so run `./fix.sh` — or the manual publish — first.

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

Every doc that tracks the codebase (this file, `.github/copilot-instructions.md`, `.llm/**`) carries a date. When you change code a doc describes, update the doc and bump its date in the same pass. Park features as `DISABLED` with a date instead of deleting their docs.
