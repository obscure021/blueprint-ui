# BlueprintUI — Road to a Feature-Complete Release

_Last updated: 2026-07-18_

**Blueprint is a declarative widget toolkit for Minecraft — not a clone of Flutter or React.**
Keep the API clean, familiar, and lightweight. Prefer explicit behavior over hidden magic.
Minecraft GUIs are simple, short-lived, and already GUI-scaled by the game, so Blueprint does
**not** try to solve responsive design or mirror a full web/mobile framework. Advanced systems
get added only when real-world usage proves the need.

**Priority legend**

- **P0 — Release-blocking.** Core to _any_ real UI, or a public-API decision that must be right before the surface freezes.
- **P1 — Feature-complete 1.0.** Widgets/features users reach for on day one.
- **Later — Optional.** Lightweight nice-to-haves; add on demand after 1.0.

---

## 0. Where we are today (snapshot)

**Solid foundation already in place:**

- CRTP self-typed fluent base ([Widget.java](src/client/java/com/obscure/blueprintui/client/ui/core/Widget.java)) with a real box model: `margin`, `padding`, `width`/`height` (`AUTO`), `minWidth/maxWidth/minHeight/maxHeight`, `grow`.
- **`ParentWidget` base class done** ([ParentWidget.java](src/client/java/com/obscure/blueprintui/client/ui/widgets/abstracts/ParentWidget.java)) — owns the child list, mounts children, renders background + children, forwards all input events, and the shared `color` property. `ContainerWidget` (Row/Column) and `StackWidget` both inherit from it. Leaf widgets (Button, Label) stay childless.
- A genuine **flexbox** engine (nested `FlexLayout` in [ContainerWidget.java:79](src/client/java/com/obscure/blueprintui/client/ui/widgets/ContainerWidget.java#L79)) driven by `JustifyContent` (6 modes), `AlignItems` (4 incl. `STRETCH`), `gap`, and per-child `grow` weights.
- Widgets: `Row`, `Column`, `Stack` (9-way align + loose/expand fit), `Button`, `Label`.
- Math value types: `Bounds`, `Insets` (immutable), `Size` (record).
- `Screen` bridge with a whole-tree `rebuild()` hook and full input plumbing ([BlueprintScreen.java](src/client/java/com/obscure/blueprintui/client/ui/core/BlueprintScreen.java)), on the MC 26.2 `GuiGraphicsExtractor` render-state pipeline.
- `Widgets.*` static-factory DSL surface + a working [ExampleScreen.java](src/client/java/com/obscure/blueprintui/client/example/ExampleScreen.java).

**The real gaps for a release:** no top-level `Blueprint` façade, only 2 leaf widgets (no text input / checkbox / slider / dropdown / image / itemstack / scroll), no focus/keyboard system, raw `String` text (no `Component`/i18n), no clipping (blocks scroll), single-color backgrounds only (no border/nine-slice/vanilla panel), no targeted per-widget rebuild for stateful widgets, no `.llm/` architecture docs.

---

## 1. Release milestones (at a glance)

| Milestone                        | Theme                                                                                                        | Why it gates release                                    |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------- |
| **M1 — Freeze the foundation**   | Fix public-API mistakes, add `Blueprint` façade, widget id + `getWidget` lookup, per-widget `rebuild()`, `Component` text, `Color` helpers, clipping + border/panel primitives | These are painful to change _after_ the API is public   |
| **M2 — Input & focus**           | Focus system, keyboard nav, persistent hover, drag (slider/scroll), `value`+`onChange` input contract, narrator | Stateful inputs and accessibility depend on it          |
| **M3 — Core widget set**         | TextField, Checkbox, Slider, Dropdown, ScrollContainer, Image, ItemStack, Tooltip, Grid, Spacer, Divider, Panel | You can't build real screens without them               |
| **M4 — Ship it**                 | Example gallery, `.llm/` docs, Javadoc/API freeze, README, debug overlay, publish                            | Trust, docs, and a clean public surface                 |

---

## 2. Core architecture & rendering

- [ ] **(P0)** Add a top-level `Blueprint` façade/entry point — the named product has no front door yet (entry is subclass `BlueprintScreen` + `Widgets.*`). Decide: static builder (`Blueprint.screen(...)`), functional `root` supplier, or keep subclassing as canonical.
- [ ] **(P0)** Add a **clipping / scissor** primitive (push/pop scissor rect). Blocks scroll containers, overflow, text ellipsis.
- [ ] **(P0)** Document the **render-loop contract**: rendering runs inside `Screen.extractRenderState`; measure+layout runs every frame. Per-frame layout is intentionally fine for MC's small, short-lived UIs — confirm and write it down rather than adding caching.
- [ ] **(P1)** Add reusable **draw primitives** beyond `fill`/`text`/`blitSprite`: bordered rect, nine-slice/`GuiSprite` panel, textured region, line. (Rounded rect for panels/focus rings.)
- [ ] **(P1)** Add a minimal **transform / translate** so containers can offset children (needed for scroll offset).
- [ ] **(P1)** Introduce a `tick()`/update pass separate from `render()` (cursor blink, held-key repeat, slider drag). `render` gets `delta` but there's no per-frame update hook.

## 3. Layout system

- [x] Flex main/cross axis, justify (6), align (4), gap, grow weights.
- [x] Box model: margin, padding, min/max, `AUTO` sizing.
- [ ] **(P0)** **flex-shrink**: children currently only grow; when content overflows they aren't shrunk (only min/max clamp). Add shrink weights + overflow behavior.
- [ ] **(P1)** **Grid** layout (fixed columns/rows, cell spanning, auto-flow).
- [ ] **(P1)** **Spacer** (flexible `grow`-only gap) and **Divider** (rule line).
- [ ] **(P1)** **Overflow policy** per container: `visible` / `clip` / `scroll` (depends on §2 clipping).
- [ ] **(Later)** **Center / Align** wrapper and **SizedBox / Box** (fixed size) — thin conveniences over the existing box model + Stack.

## 4. State & updates (Option 2 — manual targeted rebuild)

> **Chosen model: Option 2.** Keep the widget tree alive and update individual widgets, instead of building a reactive runtime. The real problem is _preserving widget state_ (caret, scroll offset, focus, hover) — targeted rebuild solves it without diffing. No signals, effects, providers, memoization, refs, batched updates, or tree reconciliation. Users decide what to rebuild; behavior stays explicit.

```java
getWidget("counter")
    .text(value)
    .rebuild();
```

- [x] Whole-tree `rebuild()` ([BlueprintScreen.java:81](src/client/java/com/obscure/blueprintui/client/ui/core/BlueprintScreen.java#L81)) re-invokes `root()` and remounts — the coarse tool (note: discards per-widget state, so prefer targeted rebuild for stateful widgets).
- [ ] **(P0)** **Widget id/tag** field + **screen-level `getWidget(id)` lookup** returning the live widget instance for targeted mutation. This is the core of Option 2 (also powers testing and the debug overlay).
- [ ] **(P0)** **Per-widget `rebuild()`**: re-measure/re-layout (and re-render) just that widget's subtree without discarding the rest of the tree — the mechanism that preserves sibling state.
- [ ] **(P1)** **Input contract**: every interactive widget exposes `value(x)` + `onChange(cb)` (explicit callbacks, no binding magic). The user updates their own state in `onChange` and calls the affected widget's `rebuild()`.

## 5. Widget library

### 5a. Containers & structure

- [x] Row, Column, Stack.
- [ ] **(P1)** **ScrollContainer / ScrollPanel** (vertical + horizontal, scrollbar, mouse-wheel + drag thumb, clipping). _Highest-value missing container._
- [ ] **(P1)** **Grid** (see §3).
- [ ] **(P1)** **Panel / Card** (background + border + nine-slice + padding preset; vanilla-style bordered box).
- [ ] **(P1)** **Fragment** (group children with no wrapper/background — see §9).
- [ ] **(Later)** **Tabs / Accordion / SplitPane** — advanced composite containers.

### 5b. Content / display

- [x] Label (single-line text).
- [ ] **(P0)** **Text** widget over `Component` (multi-line, wrapping, alignment, ellipsis, shadow) — supersedes the raw-`String` `LabelWidget`. (See §7.)
- [ ] **(P1)** **Image / Texture / Sprite** (arbitrary `Identifier`, UV region, tint, nine-slice mode).
- [ ] **(P1)** **ItemStack** renderer (item icon + count + decorations) and **ItemSlot**.
- [ ] **(Later)** **Icon** helper, **ProgressBar**, **Spinner**, entity/player-model preview.

### 5c. Interactive / input controls

- [x] Button (vanilla sprite, `enabled`, `onPress`, hover highlight, click sound).
- [ ] **(P0)** **TextField / TextInput** (single line): caret, selection, placeholder, max length, filter/validator, `onChange`, copy/paste, cursor blink. _Cannot ship a UI toolkit without this._
- [ ] **(P0)** **Checkbox** (checked state, label, `onChange`).
- [ ] **(P1)** **Slider** (value range, step, label formatter, drag + keyboard).
- [ ] **(P1)** **Dropdown / Select** (opens overlay list; depends on §8 overlays).
- [ ] **(P1)** **Button variants**: icon button, image/sprite button, text-only/borderless.
- [ ] **(Later)** **Toggle / Switch**, **Radio / RadioGroup**, **CycleButton**, **TextArea** (multi-line input).

### 5d. Feedback & overlays

- [ ] **(P1)** **Tooltip** system (hover-delay, follows cursor, rich `Component`, auto-flip at screen edge).
- [ ] **(Later)** **Dialog / Modal / Confirm** (dim backdrop, focus trap, buttons), **ContextMenu / PopupMenu**.

## 6. Styling & visuals

- [ ] **(P0)** **`Color` API expansion** (non-breaking, do early): `fromArgb(int)`, `fromRgb(int)`, `hex("#RRGGBB[AA]")`, `withAlpha`, `withOpacity(float)`, `lerp`/`blend`, `darker`/`brighter`. Currently only the `(r,g,b,a)` ctor + 17 constants.
- [ ] **(P0)** **Border** support on any widget (per-side width + color); pair with the nine-slice/panel primitive (§2) for the vanilla look.
- [ ] **(P1)** **Background variants** beyond flat fill: nine-slice / vanilla panel + tooltip backgrounds.
- [ ] **(P1)** **Visual states**: hover / pressed / disabled / focus-visible ring as first-class per-widget states (focus ring ties to §8).
- [ ] **(P1)** **Opacity / visibility** per widget (`opacity(float)`, `visible(bool)` keeps the layout slot vs. `gone` which removes it).
- [ ] **(Later)** Simple default-style bundle for a consistent vanilla look; reusable `.style(...)` presets. (No context-driven theme system.)

## 7. Text, fonts & i18n

- [ ] **(P0)** Move display text from raw `String` to **`Component`** (translatable + rich text) — idiomatic MC and hard to retrofit after release. Keep `String` convenience overloads.
- [ ] **(P0)** Fix `LabelWidget.text` defaulting to `null` → `measure()` NPE if text is never set (default to `""`). _(Also in §11.)_
- [ ] **(P1)** **Text wrapping** to a width, **line breaking**, **max lines + ellipsis**, horizontal/vertical align.
- [ ] **(P1)** Reusable **text-measurement** utilities (width, wrapped height, fit-to-box).
- [ ] **(P1)** **Font selection** (`Font`/`Identifier`), text **scale**, bold/shadow toggles.
- [ ] **(Later)** Rich formatting: click/hover events on text spans.

## 8. Input, focus & screens

- [x] Pointer + key events forwarded screen → root → children; buttons hit-test with `contains` + `enabled` + button==0.
- [ ] **(P1)** **Focus system**: focusable flag, current-focus tracking, `onFocus`/`onBlur`, focus-visible ring. Gates TextField/Slider.
- [ ] **(P1)** **Keyboard navigation**: Tab / Shift-Tab order, arrow movement, Enter/Space activate, Esc to close.
- [ ] **(P1)** **Persistent hover state** (enter/exit across frames), `onHover`/`onEnter`/`onExit`. Today hover is recomputed inline in `render` with no state.
- [ ] **(P1)** **Drag** (start/move/drop, thresholds) — scoped to what sliders and scrollbars need.
- [ ] **(P1)** **Overlay / portal layer**: render above the normal tree (tooltips, dropdowns) with its own hit-test priority. Prerequisite for Tooltip + Dropdown.
- [ ] **(P1)** **Narrator / accessibility** integration (MC `NarratableEntry`-style): roles, labels, focus announcements.
- [ ] **(P1)** Consistent **interaction-sound** policy (Button plays it; standardize across interactive widgets).
- [ ] **(Later)** **Navigation stack** (push/pop screens, back handling, pass results), **HUD rendering** entry point (render Blueprint trees on the in-game HUD), screen lifecycle (`onOpen`/`onClose`/`onResize`), dim/blur screen backdrop.

## 9. DSL ergonomics

- [x] Declarative element tree (factory + varargs `children(...)`), fluent modifier chaining (CRTP self-type), escape-hatch builder callback (`apply(Consumer<T>)`).
- [ ] **(P1)** **Custom reusable components** — document + support the pattern of a method/class returning a `Widget<?>` with parameters ("props"). Subclassing works today; add a functional-component convention.
- [ ] **(P1)** **Conditional rendering** helper (`when(cond, () -> widget)`) and **list rendering** (`map` a collection → widgets, spread into `children`).
- [ ] **(P1)** **Fragment** (return multiple siblings with no wrapper — see §5a).

## 10. Developer experience & docs

- [ ] **(P0)** **`.llm/` architecture docs** (referenced by `CLAUDE.md` / copilot-instructions but not yet created): widget lifecycle, layout algorithm, the Option 2 update model, extension guide. Carry a date per repo convention.
- [ ] **(P0)** **Javadoc on the public API** + a documented, intentional public surface before the API freezes (library = API stability matters).
- [ ] **(P1)** **Example gallery** screen(s) demonstrating every widget (doubles as a manual QA harness; ExampleScreen is the seed).
- [ ] **(P1)** **Debug overlay** (toggle: draw widget bounds/margins/padding, print layout tree, show ids) — huge for developing layouts; uses the widget-id system (§4).
- [ ] **(P1)** **README rewrite** for Blueprint (current README is stale upstream template docs).
- [ ] **(Later)** Getting-started guide + cookbook (forms, lists, dialogs).

## 11. Library / distribution & tech debt

- [ ] **(P0)** **Rename `prefferredSize()` → `preferredSize()`** everywhere — it's a _public_ method: [Widget.java:78](src/client/java/com/obscure/blueprintui/client/ui/core/Widget.java#L78), plus usages in [ContainerWidget.java:92](src/client/java/com/obscure/blueprintui/client/ui/widgets/ContainerWidget.java#L92),[147](src/client/java/com/obscure/blueprintui/client/ui/widgets/ContainerWidget.java#L147) and [StackWidget.java:24](src/client/java/com/obscure/blueprintui/client/ui/widgets/StackWidget.java#L24),[59](src/client/java/com/obscure/blueprintui/client/ui/widgets/StackWidget.java#L59). Fix before the API is published.
- [ ] **(P0)** Define & lock the **public API package boundary** (what's `public` vs internal). `FlexLayout` is already a private nested record — good pattern; consider `module-info` / package-private hygiene.
- [ ] **(P1)** Resolve the bare `// TODO:` in `distributeGrow` ([ContainerWidget.java:184](src/client/java/com/obscure/blueprintui/client/ui/widgets/ContainerWidget.java#L184)) — grow-remainder rounding; document/verify the last-child-gets-remainder behavior.
- [ ] **(P1)** Replace template placeholders: `ModConfig.exampleToggle` scaffolding, empty mixin JSONs, template `en_us.json` keys, leftover `// TODO: register your events, HUD renderers…` in `BlueprintUIClient`.
- [ ] **(P1)** Deprecation & semver policy for a _library_ (breaking changes across MC versions).
- [ ] **(Later)** Decide whether a common `ModInitializer` is needed (currently client-only; probably fine — document the choice). Consider making Cloth/ModMenu optional so consumers don't inherit them.
