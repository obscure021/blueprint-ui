<!-- last updated: 2026-07-18 -->

* **Minecraft Version:** 26.2
* **Mod Loader:** Fabric (Loader `0.19.3`, API `0.153.0+26.2`, Loom `1.17-SNAPSHOT`)
* **Mappings:** Mojang mappings (never Yarn)
* **Java:** 25

## Working Strategy (implement first, verify by compiling)

Do **not** browse the decompiled sources up front by default. Instead:

1. **Implement first** using prior knowledge plus anything already captured in
   the local index/knowledge files (see below).
2. **Check for compile errors:** run the Gradle build (`./gradlew build`). After
   bumping `mod_version`, that build (and any `:example` task) can't configure
   until core+processor are re-published to Maven Local — run **`./fix.sh`** (repo
   root) first, which publishes them and then runs the `:example` task.
3. **Only if it does not compile** (or behavior is genuinely unclear), inspect
   the decompiled sources to find the exact Mojang-mapped API.
4. **You do not need to verify the GUI or runtime behavior** — just make sure the
   code compiles. The user will provide screenshots/output when needed.

This is a preference, not a hard rule: you *may* browse the decompilation up
front for niche/unfamiliar APIs, but don't prefer it — keep that for cases where
guessing is clearly unsafe.

## Decompiled Source Code Availability

Decompiled sources are **fetched on demand, not committed** — both trees are
gitignored. Populate them once with `./tools.sh get_decomps` (which runs the two
`setup.sh` scripts below). They remain the authoritative source of truth **when
you do consult them**:

* `mc_decompiled/sources/26.2/client_src/` → Decompiled Minecraft 26.2
  **client** source (Mojang mappings). `mc_decompiled/setup.sh` downloads the
  client jar from Mojang's version manifest and decompiles it with CFR. This is a
  client-only mod, so there is **no `common_src`**. NOT produced by
  `./gradlew genSources`.
* `fabric_decompiled/sources/0.153.0+26.2/` → Fabric API source: a shallow clone
  of <https://github.com/FabricMC/fabric-api.git> pinned to tag `0.153.0+26.2`
  (with `.git` stripped), produced by `fabric_decompiled/setup.sh`.

## Index & Knowledge Caches (record as you go)

Whenever you DO refer to the decompilation, record **just enough** information so
the same research never has to be repeated. Persisted in plain text files:

* **Class index:** `*_decompiled/.index/{version}/{fully.qualified.ClassName}.txt`
  - One flat file per inspected class, named by its fully-qualified class name
    (no package subdirectories under the version segment).
  - `{version}` is `26.2` for Minecraft, `0.153.0+26.2` for Fabric.
  - Record only verified facts: FQ class name, the exact Mojang method/field
    signatures you used, and a one-line behavior note when non-obvious.
* **Cross-cutting knowledge:** `*_decompiled/.knowledge/{topic}.txt`
  - For findings not tied to a single class (rendering pipeline, codecs, mixin
    patterns, version quirks). One topic per file.

Rules for these files: add a line only after verifying it in the source; keep
entries terse; **plain text only, not markdown**. See each directory's
`_GUIDE.txt` for the exact convention.

## Repo Docs, Indexes & Doc Maintenance

Where docs live (don't scatter new instruction files in the repo root):

* **This file** (`.github/copilot-instructions.md`) — working strategy. Stays in `.github/`.
* **`CLAUDE.md`** (repo root) — commands + big-picture architecture for AI agents.
* **`INSTRUCTIONS.GIT.md`** (repo root) — branch / versioning / release model.
* **`README.md`** (repo root) — upstream Fabric mod *template* docs; largely stale for Blueprint work.
* **`.llm/`** — architecture and other design/instruction docs. **Create this folder
  as needed** and put new docs under an appropriately-named `.llm/<name>/` subdir
  rather than at the repo root.

**Keep docs from going stale:** every doc that tracks the codebase (`.llm/**`,
`CLAUDE.md`, and this file) carries a date. When you change code
that a doc describes, update the doc and bump its date in the same pass. Mark
parked features `DISABLED` with a date rather than deleting their docs.

## Code Expectations

* Match method names and signatures exactly to Mojang mappings.
* Do not mix mapping namespaces; never use Yarn names.
* Do not invent method names, fields, or classes; do not infer behavior from
  outdated docs or online examples — verify against the decompilation if unsure.
* Prefer reusing facts already captured in `.knowledge` over re-reading.
