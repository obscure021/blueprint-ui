<!-- last updated: 2026-07-15 — Blueprint DSL design spec. Bump this date when the API/reconciler model below changes. -->

# Blueprint — a JSX-like UI DSL for Minecraft in plain Java

_Design spec · 2026-07-15 · target: Minecraft 26.2 · Fabric · Mojang mappings · Java 25 · **client-side only**_

Blueprint is a small, declarative UI DSL for building Minecraft screens. It reads
like JSX but is **plain Java** — no custom compiler, annotation processor, code
generation, or language extensions. Just static factory methods, varargs, records,
sealed types, and lambdas.

A Blueprint tree is a *description* of UI. It **materializes** into real Minecraft
layout elements (`net.minecraft.client.gui.layouts.*`, `StringWidget`, `Button`,
`EditBox`, …) and **mounts** as a `net.minecraft.client.gui.screens.Screen`.
Re-rendering uses **keyed reconciliation**: the new tree is diffed against the
mounted one and only what changed is patched, so live widget state (an `EditBox`'s
text, focus, cursor) survives updates.

It is a client-side Fabric **library** mod under `com.obscure.blueprintui`. The DSL
runtime is client-only, so it lives in **`src/client`**. It does not depend on, or
replace, any existing screen.

---

## 0. Design principles

These drive every decision below; where a choice was contested, the rejected
alternative is named inline and collected in [§10](#10-decisions--rejected-alternatives).

1. **The compiler is the first reviewer.** The public API is a *closed, sealed
   union of types*, never `Object` and never `null`. An ill-formed tree is a
   compile error, not a runtime `IllegalArgumentException`.
2. **One blessed way to do each thing.** A single varargs API — no parallel fluent
   builder to keep in sync, test twice, and let drift.
3. **Extend at the node level, not the prop level.** New *widgets* are the supported
   extension point: subclass `UIElement`, take your config as constructor args, and
   read it in `materialize`/`patch`. The **property vocabulary is sealed and owned
   by the DSL** — a custom widget does not invent its own prop language, so the
   reconciler always knows the full vocabulary. Extension is real (the subclass
   hooks are `protected`, not package-private — §3.2), it just happens through
   Java, not through props.
4. **Lean on the vanilla layout engine; don't reimplement it.** Nodes become real
   `LayoutElement`s and the stock `LinearLayout`/`GridLayout`/`FrameLayout` arrange
   them. Blueprint owns the *tree and the diff*; Minecraft owns *pixels and layout*.
5. **State changes are deferred, never re-entrant.** `requestRebuild()` only marks
   the screen dirty; the diff runs at the top of the next frame, never inside event
   dispatch (§5, §C1). This is the single most important runtime rule.
6. **The diff is testable without Minecraft.** Keyed child matching and prop-map
   diffing are pure functions over keys/maps with no MC types, so `./gradlew test`
   covers them without loading the game (a hard repo constraint). See [§8](#8-testability).

---

## 1. Goals and non-goals

### Goals
- UI is a **tree of components**; components contain child components.
- Components carry **properties** (`id`, `text`, `width`, `height`, `color`, …).
- The API is **concise and readable** — the child list and the props read as one
  expression.
- **Plain Java only.** Ergonomics come from static factories, varargs, records,
  sealed types, and lambdas.
- **Maps onto real Minecraft GUI.** Nodes become actual `LayoutElement`s /
  `AbstractWidget`s and mount as a `Screen`, using the vanilla layout engine
  (`LinearLayout` / `GridLayout` / `FrameLayout`, `HeaderAndFooterLayout`,
  `ScrollableLayout`).
- **Live widget state survives re-renders** — the reconciler retains widget
  instances, so an `EditBox`'s text/cursor/focus persist across a rebuild.

### Non-goals
- No `%` / `fr` / flex-grow units — the vanilla layout engine is **content-sized**
  (a row/column is as big as its largest intrinsic child). You pass explicit widths
  to "fill", exactly as vanilla screens do.
- No async, effects, or off-thread work — everything runs on the client render thread.
- No animation / per-frame ticking layer — if a widget needs `tick()`, it is a
  custom `AbstractWidget` and `Screen` already ticks it. Out of scope for the DSL.
- Not a styling/CSS engine; not a replacement for any hand-written screen.
- No second "fluent" API surface (principle 2).
- **Fixed-size `Panel`s** are out of scope for now (content-sized only, per the unit
  non-goal); revisit via a `FrameLayout` wrapper if a real need appears.

---

## 2. Usage

Factory methods are **lowercase** — conventional Java, so no Checkstyle/IDE
method-name warnings. (Rejected: capitalized `Panel(...)` for a stronger JSX look;
it trips the standard `MethodName` inspection on every call.)

### Target syntax
```java
import static com.obscure.blueprintui.Blueprint.*;

panel(
    id("root"),

    label(
        id("title"),
        text("Hello World"),
        color(Color.rgb(0xFFD966))          // §3.7 — explicit Color, never a bare int
    ),

    button(
        id("playButton"),
        onClick(() -> minecraft.setScreenAndShow(null)),

        label(
            text("Play")
        )
    )
);
```

### Stateful component (re-render via `requestRebuild()`)
```java
public final class CounterScreen extends BlueprintScreen {
    private int count = 0;

    public CounterScreen() { super(Component.literal("Counter")); }

    @Override protected UIElement render() {
        return panel(id("root"), direction(COLUMN), spacing(6),
            label(text("Count: " + count)),
            button(id("inc"), width(80),
                onClick(() -> { count++; requestRebuild(); }),   // mark dirty; diff runs next frame
                label(text("+")))
        );
    }
}
```

`requestRebuild()` is safe to call from inside a click handler: it only sets a dirty
flag. The actual diff-and-patch happens at the top of the next `render()`, never
while Minecraft is mid-dispatch over the widget list (§5, §C1).

### Text input — the reconciler's reason to exist (`editBox`)
```java
panel(direction(COLUMN), spacing(4),
    editBox(id("search"), width(200), hint("Search…"),
        onChange(q -> { this.query = q; requestRebuild(); })),
    each(results, r -> r.id(), r -> label(key(r.id()), text(r.label()))));
```
Across a `requestRebuild()`, the `EditBox` **instance is retained**, so its text,
cursor, and focus are untouched — only the results list below it re-diffs.

### Data-driven list + conditional (`each` / `when`)
```java
panel(id("list"), direction(COLUMN), spacing(2),
    when(players.isEmpty(), () ->
        label(text("No players online"))),               // empty group when false — never null
    each(players, p -> p.uuid(), p ->                     // key extractor: any type, stringified
        panel(direction(ROW), spacing(4),
            label(text(p.name())),
            label(text(p.ping() + "ms")))));
```

`each` and `when` return a **`UIElement`** (internally a `Fragment` — a real node),
never `null` and never a raw array, so they slot into the varargs list as ordinary
children. A `Fragment` occupies exactly one positional slot in its parent, so growing
or shrinking a list **does not shift the reconcile keys of its siblings**. The key
extractor accepts any type (`Function<X, ?>`) and is stringified internally, so
UUIDs, ints, and enums are all valid keys.

---

## 3. Core architecture

Six pieces: the **type model** (`BlueprintArg`), `UIElement` (the node), `Property`
(a prop), the concrete nodes, the `Blueprint` facade (factories + parser), and the
`Color` value type.

### 3.1 The type model — a sealed argument union

Every factory takes `BlueprintArg...`. `BlueprintArg` is a **sealed interface with
exactly two permitted subtypes**: a property, or a node.

```java
public sealed interface BlueprintArg permits Property, UIElement {}
```

- `Property` is a **`sealed` interface** — the prop vocabulary is closed and owned
  by the DSL (principle 3).
- `UIElement` is a **`non-sealed` abstract class** — open for extension, so a third
  party can add a custom widget node.

This is what makes the parser exhaustive and the API honest:

```java
switch (arg) {
    case Property p  -> el.set(p);
    case UIElement e -> el.addChild(e);
}   // exhaustive over the sealed union → no default branch, no runtime type error
```

There is **no `Object`** (a stray `int`/`String` is a compile error — wrap it in
`text(...)`, `width(...)`, …) and **no `null`** (nothing in the API returns `null`;
`when(false, …)` returns an empty `Fragment`). Add a fourth arg kind to
`BlueprintArg` and this `switch` stops compiling until it's handled — the compiler
enforces the maintenance.

> **Extensibility, honestly.** You can add *nodes* (subclass `UIElement`) but not
> *props* (`Property` is sealed). A custom widget carries its own config as
> constructor arguments and reads it in `materialize`/`patch` — it never needs the
> generic prop map. See [§7](#7-ergonomics--extension). This asymmetry is deliberate
> (principle 3): open props would let every widget invent an arbitrary prop language
> the reconciler couldn't reason about.

### 3.2 `UIElement` — the base node
```java
public non-sealed abstract class UIElement implements BlueprintArg {
    String id;                                  // stable lookup handle (find), NOT a reconcile key
    String key;                                 // reconcile identity (the ONLY thing that keys a slot)
    UIElement parent;
    final List<UIElement> children = new ArrayList<>();

    // Props keyed by their record class → last-wins, and trivially diffable
    // because Property implementations are records (value equality).
    final Map<Class<? extends Property>, Property> props = new LinkedHashMap<>();

    // --- package-private: only the parser mutates a node, users never can (A5) ---
    void set(Property p)       { p.installOn(this); }
    void addChild(UIElement c) { c.parent = this; children.add(c); }

    protected <T extends Property> Optional<T> prop(Class<T> t) {
        return Optional.ofNullable(t.cast(props.get(t)));
    }

    /** True iff this node's value for `p` differs from `previous`'s — the prop-based
     *  building block for patch(); custom nodes compare their own fields instead. */
    protected boolean changed(Class<? extends Property> p, UIElement previous) {
        return !Objects.equals(props.get(p), previous.props.get(p));
    }

    /** Reconcile identity: explicit key, else assigned by parent position. `id` does
     *  NOT participate — it is a lookup handle only (A4). */
    String reconcileKey(int indexInParent) {
        return key != null ? key : getClass().getSimpleName() + "#" + indexInParent;
    }

    // --- protected SPI: THIS class is the extension point (A2) -----------
    /** Props this node accepts; the parser rejects anything else (§3.6). */
    protected Set<Class<? extends Property>> supportedProperties() { return Props.IDENTITY; }

    /** Structural invariants beyond props (e.g. "≤1 Label child"); default: none. */
    protected void validate() {}

    /** Build the live Minecraft element. Both AbstractWidget and Layout are LayoutElements. */
    protected abstract LayoutElement materialize(BuildContext ctx);

    /** Apply this render's deltas to the retained widget on reconcile. `previous` is
     *  the same-typed element from the prior render (safe to downcast). Default no-op:
     *  container/cell/identity props are re-read when the parent rebuilds its layout. */
    protected void patch(LayoutElement real, UIElement previous, BuildContext ctx) {}

    /** Same class → reuse the slot instead of remounting. */
    boolean sameTypeAs(UIElement other) { return getClass() == other.getClass(); }
}
```

Four deliberate points:

- **`materialize` returns `LayoutElement`, not `Object`.** In MC 26.2 both
  `AbstractWidget` (`implements LayoutElement`) and `Layout` (`extends LayoutElement`)
  share that supertype — no `Object`, no unchecked casts anywhere in the pipeline.
- **The subclass hooks are `protected`** (`materialize`, `patch`, `supportedProperties`,
  `validate`, `prop`, `changed`). `set`/`addChild`/`props` stay package-private, so a
  third-party node *can* extend but *cannot* mutate a built tree. `UIElement` **is**
  the SPI; there is no second base class.
- **`patch` receives the previous element** (A3), not a pre-computed change set. A
  built-in node calls `changed(TextProp.class, previous)`; a custom node downcasts
  `previous` and compares its own fields directly — one hook, no separate diff API.
- **`id` and `key` are different concepts** (A4). `key` is the *reconcile identity*
  and the only thing that keys a slot. `id` is a *lookup handle* — it registers the
  live widget for `screen.find("id")` (great for tests) and never affects
  reconciliation. A node may carry both.

### 3.3 `Property` — a value that configures a node
A **sealed interface implemented by records**. Records are the whole trick:
value-based `equals`/`hashCode` come for free, which is what makes prop-diffing a
one-liner (`changed(...)` above).

```java
public sealed interface Property extends BlueprintArg
        permits IdProp, KeyProp, TextProp, ColorProp, WidthProp, HeightProp,
                TooltipProp, OnClickProp, DirectionProp, SpacingProp, ColumnsProp,
                AlignProp, PaddingProp, ValueProp, OnChangeProp, HintProp, MaxLengthProp {

    /** Default: store keyed by concrete class (last-wins). id/key override to set fields. */
    default void installOn(UIElement el) { el.props.put(getClass(), this); }
}

public record TextProp(Component value)     implements Property {}
public record ColorProp(Color value)        implements Property {}   // §3.7
public record WidthProp(int px)             implements Property {}
public record HeightProp(int px)            implements Property {}
public record TooltipProp(Component value)  implements Property {}
public record OnClickProp(Runnable run)     implements Property {}
public record DirectionProp(Dir dir)        implements Property {}   // ROW | COLUMN
public record SpacingProp(int px)           implements Property {}
public record ColumnsProp(int n)            implements Property {}   // Panel → GridLayout
public record AlignProp(float x, float y)   implements Property {}   // 0=start .5=center 1=end
public record PaddingProp(int l, int t, int r, int b) implements Property {}
public record ValueProp(String text)        implements Property {}   // EditBox initial content
public record OnChangeProp(Consumer<String> run) implements Property {}
public record HintProp(Component value)     implements Property {}
public record MaxLengthProp(int n)          implements Property {}

public record IdProp(String value) implements Property {
    @Override public void installOn(UIElement el) { el.id = value; }
}
public record KeyProp(String value) implements Property {
    @Override public void installOn(UIElement el) { el.key = value; }
}
```

The `installOn` self-dispatch (a mini Visitor) keeps each prop's install logic with
the prop, instead of one growing `switch` in `set()`.

#### Prop categories — *where* a prop takes effect (this drives the reconciler)
Only two categories need active per-widget patching; the rest ride other machinery.

| Category      | Props                                    | Applied to                    | On reconcile |
|---------------|------------------------------------------|-------------------------------|--------------|
| **Identity**  | `id`, `key`                              | nothing (`id`→lookup, `key`→keying) | `key` re-keys; `id` re-registers |
| **Widget**    | `text`, `color`, `width`, `height`, `tooltip`, `value`, `hint`, `maxLength` | the node's own `AbstractWidget` (setters) | **patched** (§6) |
| **Event**     | `onClick`, `onChange`                    | the widget's callback         | **re-pointed** (§6) |
| **Cell**      | `align`, `padding`                       | the child's `LayoutSettings` in its *parent* | rides the parent's layout rebuild |
| **Container** | `direction`, `spacing`, `columns`        | this node's own `LinearLayout`/`GridLayout` | rides this node's layout rebuild |

Event props split by *how* the callback is wired (§6.3): `EditBox`'s responder is
directly re-settable (`setResponder`), so `onChange` is re-pointed with a plain
setter; `Button`/`Checkbox`/`Slider` fix their callback at build, so `onClick`/toggle
go through a **handler cell**.

### 3.4 Concrete nodes and the Minecraft they become

The **core widget set** (D4): `panel`, `label`, `button`, `editBox`, `checkbox`,
`slider`. Everything else is a later addition or a user extension.

| Node       | Materializes to (`LayoutElement`)                     | Key props |
|------------|-------------------------------------------------------|-----------|
| `Panel`    | `LinearLayout` (default), or `GridLayout` when `columns(n)` | `direction`, `spacing`, `columns`, `align`, `padding` |
| `Label`    | `StringWidget(width, height, Component, Font)`         | `text`, `color`, `width`, `height` |
| `Button`   | `Button.builder(msg, onPress).width(w).build()`       | `text` (or a single `Label` child), `onClick`, `width`, `tooltip` |
| `EditBox`  | `EditBox(Font, width, height, narration)`             | `value`, `onChange`, `hint`, `maxLength`, `width` |
| `Checkbox` | `Checkbox.builder(msg, font).selected(b).onValueChange(cell).build()` | `text`, `value` (checked), `onChange` |
| `Slider`   | an `AbstractSliderButton` subclass (abstract `applyValue`/`updateMessage`) | `value` (0..1), `onChange`, `width`, `text` |
| `Fragment` | nothing of its own — a transparent group; children hoist into the parent | `key` only |

`Button`/`Checkbox`/`Slider` are core targets; only `editBox` is fully specified
below (D1: the motivating widget). `checkbox`/`slider` reuse the same node/patch
shape — their callbacks are final at build, so they route through a handler cell
like `Button`; detailed prop lists land when they're implemented.

```java
public final class Label extends UIElement {
    @Override protected Set<Class<? extends Property>> supportedProperties() {
        return Props.of(Props.IDENTITY, Props.BOX, Props.CELL, Props.TEXT);
    }
    @Override protected LayoutElement materialize(BuildContext ctx) {
        Component msg = message();
        int w = prop(WidthProp.class).map(WidthProp::px).orElse(ctx.font().width(msg));
        int h = prop(HeightProp.class).map(HeightProp::px).orElse(9);
        return new StringWidget(w, h, msg, ctx.font());
    }
    @Override protected void patch(LayoutElement real, UIElement previous, BuildContext ctx) {
        var w = (StringWidget) real;
        if (changed(TextProp.class, previous) || changed(ColorProp.class, previous)) w.setMessage(message());
        if (changed(WidthProp.class, previous))  prop(WidthProp.class).ifPresent(p -> w.setWidth(p.px()));
        if (changed(HeightProp.class, previous)) prop(HeightProp.class).ifPresent(p -> w.setHeight(p.px()));
    }
    /** color styles the Component (StringWidget has no setColor), then setMessage. Text uses RGB. */
    private Component message() {
        Component base = prop(TextProp.class).map(TextProp::value).orElse(Component.empty());
        return prop(ColorProp.class).map(c -> base.copy().withColor(c.value().rgb())).orElse(base);
    }
}

public final class EditBox extends UIElement {
    @Override protected Set<Class<? extends Property>> supportedProperties() {
        return Props.of(Props.IDENTITY, Props.BOX, Props.CELL, Props.EDITABLE);
    }
    @Override protected LayoutElement materialize(BuildContext ctx) {
        int w = prop(WidthProp.class).map(WidthProp::px).orElse(200);
        int h = prop(HeightProp.class).map(HeightProp::px).orElse(20);
        var box = new net.minecraft.client.gui.components.EditBox(ctx.font(), w, h, Component.empty());
        prop(ValueProp.class).ifPresent(v -> box.setValue(v.text()));
        prop(HintProp.class).ifPresent(hp -> box.setHint(hp.value()));
        prop(MaxLengthProp.class).ifPresent(m -> box.setMaxLength(m.n()));
        prop(OnChangeProp.class).ifPresent(o -> box.setResponder(o.run()));   // responder is settable
        return box;
    }
    @Override protected void patch(LayoutElement real, UIElement previous, BuildContext ctx) {
        var box = (net.minecraft.client.gui.components.EditBox) real;
        // NOTE: we deliberately do NOT force `value` back onto the widget — the user's
        // typed text is the source of truth (uncontrolled). Only re-point the responder
        // and re-apply chrome. (Controlled mode is a future opt-in.)
        if (changed(OnChangeProp.class, previous))
            box.setResponder(prop(OnChangeProp.class).map(OnChangeProp::run).orElse(s -> {}));
        if (changed(HintProp.class, previous))      prop(HintProp.class).ifPresent(hp -> box.setHint(hp.value()));
        if (changed(MaxLengthProp.class, previous)) prop(MaxLengthProp.class).ifPresent(m -> box.setMaxLength(m.n()));
    }
}

public final class Button extends UIElement {
    @Override protected Set<Class<? extends Property>> supportedProperties() {
        return Props.of(Props.IDENTITY, Props.BOX, Props.CELL, Props.TEXT, Props.CLICKABLE);
    }
    @Override protected void validate() {                                     // structural check (B5)
        long labels = children.stream().filter(c -> c instanceof Label).count();
        if (labels > 1) throw new IllegalArgumentException("button accepts at most one label child");
    }
    @Override protected LayoutElement materialize(BuildContext ctx) {
        Component msg = prop(TextProp.class).map(TextProp::value)
                .orElseGet(() -> firstLabelText().orElse(Component.empty()));
        var cell = new HandlerCell(prop(OnClickProp.class).map(OnClickProp::run).orElse(() -> {}));
        var b = net.minecraft.client.gui.components.Button
                .builder(msg, btn -> cell.run())                             // OnPress fixed at build → cell
                .width(prop(WidthProp.class).map(WidthProp::px).orElse(net.minecraft.client.gui.components.Button.DEFAULT_WIDTH))
                .build();
        ctx.bindHandler(b, cell);
        return b;
    }
    @Override protected void patch(LayoutElement real, UIElement previous, BuildContext ctx) {
        var b = (net.minecraft.client.gui.components.Button) real;
        if (changed(TextProp.class, previous))  prop(TextProp.class).ifPresent(p -> b.setMessage(p.value()));
        if (changed(WidthProp.class, previous)) prop(WidthProp.class).ifPresent(p -> b.setWidth(p.px()));
        if (changed(OnClickProp.class, previous))
            ctx.handlerFor(b).ifPresent(c -> c.run = prop(OnClickProp.class).map(OnClickProp::run).orElse(() -> {}));
    }
}
```

Every MC signature above (`StringWidget`, `Button.builder`, `EditBox` + its setters,
`AbstractWidget#setMessage/#setWidth`, `Checkbox.builder`, `AbstractSliderButton`) is
verified in the [appendix](#appendix-verified-mc-262-signatures).

### 3.5 `Blueprint` — factories and the typed parser
The single static-import surface. Short names (`text`, `width`, `color`, …) are kept
deliberately: a collision with another static-imported library is rare and always
resolvable via `Blueprint.text(...)` (B1).

```java
public final class Blueprint {
    // --- component factories -------------------------------------------
    public static Panel    panel   (BlueprintArg... a) { return build(new Panel(),    a); }
    public static Label    label   (BlueprintArg... a) { return build(new Label(),    a); }
    public static Button   button  (BlueprintArg... a) { return build(new Button(),   a); }
    public static EditBox  editBox (BlueprintArg... a) { return build(new EditBox(),  a); }
    public static Checkbox checkbox(BlueprintArg... a) { return build(new Checkbox(), a); }
    public static Slider   slider  (BlueprintArg... a) { return build(new Slider(),   a); }
    public static Fragment fragment(BlueprintArg... a) { return build(new Fragment(), a); }

    // --- the parser: props vs children (exhaustive over the sealed union) -----
    private static <T extends UIElement> T build(T el, BlueprintArg... args) {
        for (BlueprintArg a : args) {
            switch (a) {
                case Property p  -> el.set(p);
                case UIElement e -> el.addChild(e);
            }
        }
        el.validateProps();   // reject unsupported props with a helpful message (§3.6)
        el.validate();        // structural invariants (e.g. Button ≤ 1 Label child)
        return el;
    }

    // --- property helpers (all return Property, i.e. a BlueprintArg) ----
    public static Property id(String v)          { return new IdProp(v); }
    public static Property key(String v)         { return new KeyProp(v); }
    public static Property text(String v)        { return new TextProp(Component.literal(v)); }
    public static Property text(Component v)      { return new TextProp(v); }
    public static Property color(Color c)        { return new ColorProp(c); }        // §3.7
    public static Property width(int px)         { return new WidthProp(px); }
    public static Property height(int px)        { return new HeightProp(px); }
    public static Property tooltip(String v)     { return new TooltipProp(Component.literal(v)); }
    public static Property onClick(Runnable r)    { return new OnClickProp(r); }
    public static Property value(String v)       { return new ValueProp(v); }
    public static Property onChange(Consumer<String> r) { return new OnChangeProp(r); }
    public static Property hint(String v)        { return new HintProp(Component.literal(v)); }
    public static Property maxLength(int n)      { return new MaxLengthProp(n); }
    public static Property spacing(int px)       { return new SpacingProp(px); }
    public static Property columns(int n)        { return new ColumnsProp(n); }
    public static Property direction(Dir d)       { return new DirectionProp(d); }
    public static Property align(float x, float y) { return new AlignProp(x, y); }
    public static Property padding(int all)      { return new PaddingProp(all, all, all, all); }
    public static Property padding(int l, int t, int r, int b) { return new PaddingProp(l, t, r, b); }
    public static final Dir ROW = Dir.ROW, COLUMN = Dir.COLUMN;

    // --- control flow: both return UIElement (Fragment is a UIElement), never null/array (B3) ---
    public static <X> UIElement each(List<X> xs, Function<X, ?> keyOf, Function<X, UIElement> f) {
        return build(new Fragment(), xs.stream()
                .map(x -> { UIElement u = f.apply(x); u.set(new KeyProp(String.valueOf(keyOf.apply(x)))); return u; })
                .toArray(UIElement[]::new));
    }
    public static <X> UIElement each(List<X> xs, Function<X, UIElement> f) {   // positional keys
        return build(new Fragment(), xs.stream().map(f).toArray(UIElement[]::new));
    }
    public static UIElement when(boolean cond, Supplier<UIElement> f) {
        return cond ? fragment(f.get()) : fragment();                         // empty fragment, not null
    }
    public static UIElement when(boolean cond, Supplier<UIElement> t, Supplier<UIElement> f) {
        return cond ? t.get() : f.get();
    }

    private Blueprint() {}
}
```

**Why this is airtight:** `Property` and `UIElement` are disjoint permitted subtypes
of `BlueprintArg`, so one exhaustive `switch` bins every argument with no `default`
and no unrecognized runtime type. `each`/`when` return `UIElement` uniformly (they
build `Fragment`s internally); the key extractor takes any type and is stringified.

### 3.6 Validation — props and structure (fail fast, B5)
`build()` runs two checks and **throws immediately** on failure; silent degradation
makes UI bugs miserable to track down.

```java
void validateProps() {
    var ok = supportedProperties();
    for (var k : props.keySet())
        if (!ok.contains(k))
            throw new IllegalArgumentException(hint(k));   // e.g. Panel + TextProp → suggest label(text(...))
}
```

- **Prop validation** rejects `label(onClick(...))` or `panel(text("Hi"))` with a
  precise message, and suggests the fix where one is obvious
  (`"panel does not accept text — did you mean label(text(...))?"`).
- **Structural validation** (`validate()`) enforces child-shape invariants a prop
  set can't express — e.g. `button` accepts at most one `label` child.

Both are honest **runtime** gates (once, at build — never on the reconcile hot path).
Fully typing "which prop is legal on which node" would need per-node marker
interfaces, an API explosion the DSL avoids (principle 3). The `BlueprintArg` union
already makes *malformed* trees a compile error; these gates catch
*well-typed-but-meaningless* trees.

#### `Props` — reusable property bundles
So no node hand-maintains a long `Set.of(...)`:

```java
final class Props {
    static final Set<Class<? extends Property>> IDENTITY  = Set.of(IdProp.class, KeyProp.class);
    static final Set<Class<? extends Property>> BOX       = Set.of(WidthProp.class, HeightProp.class);
    static final Set<Class<? extends Property>> CELL      = Set.of(AlignProp.class, PaddingProp.class);
    static final Set<Class<? extends Property>> TEXT      = Set.of(TextProp.class, ColorProp.class);
    static final Set<Class<? extends Property>> CLICKABLE = Set.of(OnClickProp.class, TooltipProp.class);
    static final Set<Class<? extends Property>> CONTAINER = Set.of(DirectionProp.class, SpacingProp.class, ColumnsProp.class);
    static final Set<Class<? extends Property>> EDITABLE  = Set.of(ValueProp.class, OnChangeProp.class, HintProp.class, MaxLengthProp.class);

    @SafeVarargs
    static Set<Class<? extends Property>> of(Set<Class<? extends Property>>... groups) {
        return Arrays.stream(groups).flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
    }
    private Props() {}
}
```

`Panel` uses `Props.of(IDENTITY, CELL, CONTAINER)` (no `BOX` — content-sized, D2),
`Label` uses `Props.of(IDENTITY, BOX, CELL, TEXT)`, and so on.

### 3.7 The `Color` type
A dedicated value type used throughout the library, so color is never a bare,
ambiguous `int` (E1). Its component accessor `argb()` returns the full
`0xAARRGGBB` int; `rgb()` returns the 24-bit `0xRRGGBB` that text styling wants.

```java
public record Color(int argb) {
    public static Color argb(int argb) { return new Color(argb); }
    public static Color rgb(int rgb)   { return new Color(0xFF000000 | (rgb & 0xFFFFFF)); }
    public static Color of(int r, int g, int b)        { return of(r, g, b, 255); }
    public static Color of(int r, int g, int b, int a) {
        return new Color((a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | (b & 0xFF));
    }

    // argb() is the record accessor — the ARGB int (0xAARRGGBB), e.g. for GuiGraphics fills.
    public int rgb()   { return argb & 0xFFFFFF; }              // 0xRRGGBB — Style.withColor / text
    public int alpha() { return (argb >>> 24) & 0xFF; }
    public Color withAlpha(int a) { return new Color((a & 0xFF) << 24 | (argb & 0xFFFFFF)); }

    public static final Color WHITE = rgb(0xFFFFFF), BLACK = rgb(0x000000),
            RED = rgb(0xFF5555), GREEN = rgb(0x55FF55), BLUE = rgb(0x5555FF),
            TRANSPARENT = argb(0x00000000);
}
```

`ColorProp` holds a `Color`; the `color(Color)` facade helper is the only way to set
one, so a caller always states intent (`Color.rgb(...)` vs `Color.argb(...)`) rather
than passing a raw int of unknown format. `Label` applies text color with
`component.withColor(color.rgb())`; a custom widget filling a rectangle uses
`color.argb()`.

---

## 4. Materialization

`BuildContext` threads the ambient dependencies down the tree — the `Font` and
`Minecraft` a widget needs at construction, plus the registries for reconcilable
event props and `id` lookup.

```java
public final class BuildContext {
    private final Font font;
    private final Minecraft minecraft;
    private final Map<AbstractWidget, HandlerCell> handlers = new IdentityHashMap<>();

    public BuildContext(Font font, Minecraft minecraft) { this.font = font; this.minecraft = minecraft; }
    public Font font() { return font; }
    public Minecraft minecraft() { return minecraft; }

    void bindHandler(AbstractWidget w, HandlerCell c)  { handlers.put(w, c); }
    Optional<HandlerCell> handlerFor(AbstractWidget w) { return Optional.ofNullable(handlers.get(w)); }
    void releaseHandler(AbstractWidget w)              { handlers.remove(w); }   // §6, unmount cleanup
}
```

A **Panel** builds a vanilla layout and adds each *layout child* — the flattened
stream of its children with `Fragment`s expanded in place. Cell props (`align`/
`padding`) on each contributed child become its `LayoutSettings`:

```java
// Panel.materialize (LinearLayout case)
Dir dir = prop(DirectionProp.class).map(DirectionProp::dir).orElse(Dir.COLUMN);
LinearLayout lin = (dir == Dir.ROW ? LinearLayout.horizontal() : LinearLayout.vertical())
        .spacing(prop(SpacingProp.class).map(SpacingProp::px).orElse(0));
for (UIElement child : layoutChildren()) {                 // Fragments already flattened out
    lin.addChild(child.materialize(ctx), settingsFrom(child));
}
return lin;

LayoutSettings settingsFrom(UIElement child) {
    LayoutSettings s = LayoutSettings.defaults();
    child.prop(AlignProp.class).ifPresent(a -> s.align(a.x(), a.y()));
    child.prop(PaddingProp.class).ifPresent(p -> s.padding(p.l(), p.t(), p.r(), p.b()));
    return s;
}
```

With `columns(n)` a Panel builds a `GridLayout`, placing the flattened children
row-major across `n` columns (`GridLayout.addChild(child, row, column, settings)`).

> **MC 26.2 rendering note.** `Panel`/`Label`/`Button`/`EditBox`/… reuse stock
> widgets, so they need no custom drawing. A component that *draws its own pixels*
> subclasses `AbstractWidget` (which `implements LayoutElement`, so it drops straight
> into a Panel) and uses 26.2's render pipeline. That is the extension point the
> `protected` SPI + `non-sealed UIElement` exist for — no change to the DSL surface.

---

## 5. Mounting as a `Screen`

`BlueprintScreen` is an abstract `Screen` whose subclasses implement only `render()`.
The mount tree's root must be a `Layout`; a non-layout root (a bare `label(...)`, or
a `fragment(...)`) is **auto-wrapped in an implicit single-child `Panel`** (C3) so
there is always a root layout to arrange.

```java
public abstract class BlueprintScreen extends Screen {
    private MountedTree mounted;
    private BuildContext ctx;
    private boolean dirty;

    protected BlueprintScreen(Component title) { super(title); }

    /** Subclasses describe their UI here; called on init and on every rebuild. */
    protected abstract UIElement render();

    @Override protected void init() {
        this.ctx = new BuildContext(this.font, this.minecraft);
        this.mounted = Reconciler.mount(Reconciler.rootOf(render()), ctx);   // rootOf: wrap non-layout roots
        applyLayout();
    }

    /** Safe to call from event handlers: only marks dirty (C1). */
    protected void requestRebuild() { this.dirty = true; }

    /** Live-widget lookup by id — handy for tests (A4). */
    public Optional<AbstractWidget> find(String id) { return mounted.find(id); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (dirty) { flushRebuild(); dirty = false; }        // diff BEFORE drawing, outside dispatch
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void flushRebuild() {
        this.mounted = Reconciler.reconcile(this.mounted, Reconciler.rootOf(render()), ctx);
        applyLayout();
    }

    private void applyLayout() {
        Layout root = mounted.rootLayout();
        FrameLayout.centerInRectangle(root, 0, 0, this.width, this.height);
        root.arrangeElements();                              // compute every child x/y
        clearWidgets();                                      // drop stale registrations
        root.visitWidgets(this::addRenderableWidget);        // (re)register leaf widgets
    }
}
```

`clearWidgets()`, `addRenderableWidget`, `FrameLayout.centerInRectangle`,
`Layout#arrangeElements`, and `Layout#visitWidgets` are verified in the
[appendix](#appendix-verified-mc-262-signatures).

> **Why defer (C1).** `Screen.children`/`renderables` are plain `ArrayList`s, and
> `clearWidgets()` clears them. A `Button`'s handler runs synchronously inside
> `mouseClicked`, which runs while the `Screen` iterates those lists — so
> reconciling *during* the handler would mutate the list mid-iteration. Deferring to
> the top of the next `render()` sidesteps this entirely, exactly as React/Compose/
> Flutter queue their updates.

> **Focus across a rebuild.** Reconciliation retains widget *instances*, so a focused
> `EditBox` keeps the same object and its text/cursor/focus. `applyLayout()`
> deliberately does **not** call vanilla `rebuildWidgets()`/`setInitialFocus()`
> (which would reset focus to the default element every pass). A widget that is
> genuinely *remounted* (type or key changed) is a new instance and loses focus;
> capture the focused node's key and re-`setFocused` after `applyLayout()` if that
> matters. **User to verify in-game** per repo policy.

### Standard scaffold (header + scrolling body + footer)
A `screen(...)` node produces the vanilla `HeaderAndFooterLayout` + `ScrollableLayout`
scaffold — header and footer fixed, body scrolls. This is a **sketch**; it firms up
when implemented (D3):

```java
screen(title("Settings"),
    header(),
    scroll(                                    // → ScrollableLayout(minecraft, content, maxHeight)
        panel(direction(COLUMN), spacing(6), /* … controls … */)),
    footer(
        button(text("Cancel"), onClick(this::onClose)),
        button(text("Done"),   onClick(this::save))));
```

The materializer wires these to `layout.addTitleHeader(title, font)`,
`layout.addToContents(scrollable)`, and
`layout.addToFooter(LinearLayout.horizontal().spacing(8))`. **Note:**
`ScrollableLayout` lives in `net.minecraft.client.gui.components`, *not*
`…gui.layouts` — `ScrollableLayout(Minecraft, Layout content, int maxHeight)`.

---

## 6. Keyed reconciliation (the update model)

Re-rendering does **not** throw away widgets. It diffs the new element tree against
the mounted one and patches in place, so an in-progress `EditBox` keeps its text,
focus, and cursor across a rebuild.

### 6.1 `MountedTree` / `MountedNode`
```java
final class MountedNode {
    UIElement     element;           // the element snapshot this was built from (holds its props)
    LayoutElement real;              // the live AbstractWidget or Layout — null for a Fragment
    String        key;               // reconcile key at its slot
    final List<MountedNode> children = new ArrayList<>();
}
```

`MountedTree` also holds an `id → LayoutElement` registry backing `find(id)`; a node
with an `id` is registered on mount and unregistered on unmount. A `Fragment`'s
`real` is `null` — it owns a scope of children but no layout element; a Panel
descends *through* Fragment nodes when collecting real children for its layout.

### 6.2 Algorithm
`reconcile(old, next, ctx)` at each slot:

1. **`old == null`** → `mount(next)` (fresh subtree).
2. **Different type** (`!old.element.sameTypeAs(next)`) → `unmount(old)`, `mount(next)`.
3. **Same type** → **reuse `old.real`**:
   - `next.patch(old.real, old.element, ctx)` — the node compares `this` against the
     previous element and applies only its **Widget/Event** deltas (§3.3). A built-in
     node uses `changed(PropClass, previous)`; a custom node compares its own fields.
     Cell/Container/Identity props need no action here.
   - Reconcile **children by key** (below), then adopt `next` as the node's element
     and re-register its `id` if present.

#### Children by key
```java
Map<String, MountedNode> byKey = index(old.children);          // key → old child
List<MountedNode> next = new ArrayList<>();
for (int i = 0; i < nextEl.children.size(); i++) {
    UIElement childEl = nextEl.children.get(i);
    MountedNode prior = byKey.remove(childEl.reconcileKey(i));  // match by key
    next.add(reconcile(prior, childEl, ctx));                   // reuse / mount / remount
}
byKey.values().forEach(Reconciler::unmount);                    // leftovers were removed
```

A `Fragment` is one slot in its parent, so adding/removing list items shifts keys
**only inside that fragment**, never among its siblings. Default keys stay
positional (`SimpleName#index`, C7) — supply `key(...)` for reorderable lists.

### 6.3 Event props: settable responders vs handler cells
Two wiring styles, by whether the widget's callback is mutable:

- **`EditBox`** — `setResponder(Consumer<String>)` is public, so `onChange` is
  re-pointed with a plain setter in `patch`.
- **`Button` / `Checkbox` / `Slider`** — their callback is `final`, fixed at build.
  The widget is built to call a **handler cell** (`btn -> cell.run()`); `patch`
  re-points `cell.run` when the handler prop changes. The widget instance never
  rebuilds.

```java
final class HandlerCell { Runnable run; HandlerCell(Runnable r){ this.run = r; } void run(){ run.run(); } }
```

### 6.4 Lifecycle: `unmount` cleanup (C4)
`unmount` must release everything a node registered, or the maps leak across
rebuilds:

```java
void unmount(MountedNode n) {
    n.children.forEach(this::unmount);
    if (n.real instanceof AbstractWidget w) ctx.releaseHandler(w);   // drop handler cell
    if (n.element.id != null) mounted.unregister(n.element.id);       // drop id → widget entry
}
```

### 6.5 Layout: reuse leaves, rebuild containers
Vanilla `Layout`s aren't reorder-in-place friendly, so: **leaf widgets are reused**
(state preserved), but a **`Panel` rebuilds its `LinearLayout`/`GridLayout` each
reconcile from its reused children** in the new order. Rebuilding an empty container
and re-`addChild`-ing existing widget *instances* is cheap, keeps ordering correct,
re-reads Cell/Container props for free, and avoids fighting `Layout` internals.

Reconciliation runs over the whole tree each pass (C2) — no dirty-subtree tracking.
Minecraft screens are small (hundreds of widgets at most) and the diff is cheap, so
the simplicity is worth more than the micro-optimization.

This is the crux: **keyed reconciliation preserves widget _instances_**, while the
`Screen`'s registration list and the `Layout` containers are cheaply rebuilt each
pass. That is what lets a React-style diff coexist with Minecraft's retained-widget
`Screen`.

---

## 7. Ergonomics & extension

- **Composition = static methods.** A custom *component* is just a method returning
  a `UIElement`:
  ```java
  static UIElement row(String k, String v) {
      return panel(direction(ROW), spacing(4), label(text(k)), label(text(v)));
  }
  panel(id("stats"), row("Ping", "42ms"), row("TPS", "20"));
  ```
- **Multi-root composition via `fragment`.** A component returning several siblings
  without imposing a layout returns `fragment(...)`; it hoists into its parent:
  ```java
  static UIElement stats() { return fragment(row("Ping", "42ms"), row("TPS", "20")); }
  ```
- **Custom *widgets* (the extension point).** Subclass `UIElement`, take config as
  constructor args (no custom props — the vocabulary is sealed), and override the
  `protected` hooks. `patch` receives the previous element, so you compare your own
  fields — no equality contract, no separate diff hook:
  ```java
  public final class MiniMap extends UIElement {
      private final MapData data; private final int zoom;
      public MiniMap(MapData data, int zoom) { this.data = data; this.zoom = zoom; }

      @Override protected LayoutElement materialize(BuildContext ctx) { return new MiniMapWidget(data, zoom); }
      @Override protected void patch(LayoutElement real, UIElement previous, BuildContext ctx) {
          var w = (MiniMapWidget) real; var prev = (MiniMap) previous;      // safe: same type (§6.2)
          if (zoom != prev.zoom)                 w.setZoom(zoom);
          if (!Objects.equals(data, prev.data))  w.setData(data);
      }
  }
  static UIElement miniMap(MapData d, int zoom) { return new MiniMap(d, zoom); }   // your factory
  ```
- **`each` / `when` / `fragment`** cover lists, conditionals, and grouping in-line;
  all return `UIElement`, never `null` or an array.
- **`id` for testing.** `screen.find("playButton")` returns the live widget, so
  behavioral tests can drive real widgets by name.
- **Color** is always a `Color` (`color(Color.rgb(0xFFD966))` / `color(Color.RED)`),
  never a bare int (§3.7).
- **Context/theme:** extend `BuildContext` with a theme value read in `materialize`.

---

## 8. Testability

The two bug-prone algorithms — **keyed child matching** and **prop-map diffing** —
are pure operations over `String` keys, `List`s, and `Map<Class, Property>`, with no
Minecraft types. Extract them as static functions so `./gradlew test` covers them
exhaustively **without loading Minecraft** (a hard repo rule):

```java
static <N> List<Match<N>> matchByKey(List<N> old, List<N> next, Function<N,String> key);
static boolean propChanged(Class<? extends Property> p, Map<…> a, Map<…> b);
```

`materialize`/`patch`/`applyLayout` are the thin MC-bound seam, verified in-game via
screenshots per repo policy, not in unit tests. This split is why the package layout
separates `runtime` (mostly MC-free) from the nodes' `materialize` methods.

---

## 9. Package layout (proposed)

Client-only DSL, so everything is under `src/client`:

```
src/client/java/com/obscure/blueprintui/
├── Blueprint.java            // static factories + parser + prop/control-flow helpers
├── BlueprintArg.java         // sealed interface { Property, UIElement }
├── UIElement.java            // non-sealed base node (the SPI; protected hooks)
├── Property.java             // sealed interface + record props
├── Props.java                // reusable supportedProperties() bundles
├── Color.java                // the Color value type (§3.7)
├── nodes/                    // Panel, Label, Button, EditBox, Checkbox, Slider, Fragment, Screen, Header, Scroll, Footer
├── runtime/
│   ├── BuildContext.java
│   ├── MountedNode.java      // + MountedTree (holds the id → widget registry)
│   ├── Reconciler.java       // mount / reconcile / unmount / rootOf ; pure matchByKey + propChanged extracted
│   └── HandlerCell.java
└── screen/BlueprintScreen.java
```

`com.obscure.blueprintui` (not `blueprint`), in `src/client` (not `src/main`).
`test/` mirrors `runtime/` for the pure-diff unit tests.

---

## 10. Decisions & rejected alternatives

Choices made in this design, each with the sibling it beat:

- **`Object...` parser → sealed `BlueprintArg` union.** No compile-time arg checking,
  admits `null`, useless autocomplete. (§3.1)
- **3-way `{Property, UIElement, UIElementList}` splice → 2-way + `Fragment` node.**
  Splicing shifts unkeyed siblings' positional keys; arrays break record equality. (§2, §6.2)
- **Unseal `Property` → keep it sealed.** Open props let every widget invent an
  arbitrary prop language the reconciler can't reason about. Extension lives at the
  node level instead (§3.1, §7).
- **Package-private hooks → `protected` SPI.** Package-private hooks make
  `non-sealed UIElement` meaningless for third parties. `UIElement` *is* the SPI; no
  second base class. (§3.2)
- **Pre-computed change set → `patch(real, previous, ctx)`.** Passing the previous
  element lets custom nodes compare their own fields with no extra API. (§3.2, §7)
- **`id` as a fallback reconcile key → `id` = lookup handle, `key` = reconcile only.**
  Two concepts, two purposes; `id` powers `find()`. (§3.2)
- **Synchronous `rebuild()` → deferred `requestRebuild()`.** Reconciling inside a
  click handler mutates the widget list mid-dispatch. (§5)
- **Bare `int` colors → the `Color` type.** `color(int)` is ambiguous (RGB? ARGB?);
  `Color.rgb(...)`/`Color.argb(...)` state intent. (§3.7)
- **Capitalized `Panel(...)`; a second fluent API; `materialize(): Object`;
  `size(w,h)`; sealed `UIElement`** — all rejected as before (lint noise, doubled
  surface, lost type-safety, redundant setter, closed extension).
- **Kept as-is:** short static-import names (resolvable via `Blueprint.`),
  `installOn` self-dispatch, `LinkedHashMap` per node, `Optional`-returning `prop()`,
  positional default keys, whole-tree reconciliation — each judged simpler than its
  alternative at Minecraft's scale.

---

## 11. Build order (when implemented)

1. `BlueprintArg`, `UIElement`, `Property` + record props, `Props` bundles, `Color`,
   `BuildContext`.
2. `Blueprint` factories + the exhaustive parser (§3.5); `each`/`when`→`UIElement`;
   `validateProps()` + structural `validate()` (§3.6).
3. `materialize`/`patch` for `Label`, `Button`, `Panel`, and **`EditBox` early**
   (D1 — it proves the state-preservation story); extract pure `matchByKey` /
   `propChanged` with unit tests (§8).
4. `BlueprintScreen` mount path + deferred `requestRebuild()` + `find()` + root
   auto-wrap (§5); verify with `./gradlew build` and a throwaway demo screen (user
   runs the client).
5. `Reconciler` mount + keyed reconcile + `patch(previous)` + handler cells +
   `unmount` cleanup (§6); verify with the counter/list/edit-box examples.
6. `Checkbox`, `Slider`, then ergonomics (§7) and the `screen`/`header`/`scroll`/
   `footer` scaffold.

---

## Appendix: verified MC 26.2 signatures

Checked against `mc_decompiled/sources/26.2/client_src/` on 2026-07-14. When you
implement a section, copy the facts you use into
`mc_decompiled/.index/26.2/{fully.qualified.ClassName}.txt` (plain text, terse,
Mojang mappings) so the research isn't repeated — see `mc_decompiled/.knowledge/_GUIDE.txt`.

- `net.minecraft.client.gui.layouts.LayoutElement` — interface: `setX/setY(int)`,
  `getX/getY/getWidth/getHeight()`, `setPosition(int,int)`, `visitWidgets(Consumer<AbstractWidget>)`.
- `net.minecraft.client.gui.layouts.Layout` — `interface Layout extends LayoutElement`;
  `visitChildren`, `visitWidgets`, default `arrangeElements()`, `removeChildren()`.
- `net.minecraft.client.gui.components.AbstractWidget` — `implements LayoutElement, Renderable,
  GuiEventListener, NarratableEntry`; `setMessage(Component)`, `setWidth(int)`,
  `setHeight(int)`, `setSize(int,int)`, `setX/setY(int)`, `setTooltip(Tooltip)`,
  public fields `active`, `visible`. → both widgets and layouts are `LayoutElement`.
- `net.minecraft.client.gui.layouts.LinearLayout` — `implements Layout`; static
  `vertical()`/`horizontal()`, `spacing(int)`, `addChild(T, LayoutSettings)`,
  `addChild(T, Consumer<LayoutSettings>)`, `arrangeElements()`.
- `net.minecraft.client.gui.layouts.GridLayout` — `extends AbstractLayout`;
  `addChild(T, int row, int column, LayoutSettings)`, `columnSpacing/rowSpacing/spacing(int)`,
  `createRowHelper(int columns)`.
- `net.minecraft.client.gui.layouts.LayoutSettings` — `align(float,float)`,
  `padding(int)/(int,int)/(int,int,int,int)`, `alignHorizontallyCenter()` etc., static `defaults()`.
- `net.minecraft.client.gui.layouts.FrameLayout` — `centerInRectangle(LayoutElement,int,int,int,int)` (static).
- `net.minecraft.client.gui.layouts.HeaderAndFooterLayout` — `HeaderAndFooterLayout(Screen)`;
  `addTitleHeader(Component, Font)`, `addToHeader/addToContents/addToFooter(T[, Consumer<LayoutSettings>])`.
- `net.minecraft.client.gui.components.StringWidget` — `StringWidget(int width, int height,
  Component, Font)` (also `(Component, Font)`); caches width (`cachedWidthDirty`), `setMaxWidth(int)`.
  No `setColor` — color via `Component` style (`withColor(int)` = 0xRRGGBB).
- `net.minecraft.client.gui.components.Button` — `static Builder builder(Component, OnPress)`;
  `Builder.width(int)/size(int,int)/tooltip(Tooltip)/build()`; `interface OnPress { void onPress(Button); }` (final);
  `DEFAULT_WIDTH = 150`, `DEFAULT_HEIGHT = 20`.
- `net.minecraft.client.gui.components.EditBox` — `EditBox(Font, int width, int height, Component narration)`
  (also an `(…, @Nullable EditBox oldBox, …)` value-copying ctor); `setResponder(Consumer<String>)`,
  `setValue(String)`, `getValue()`, `setHint(Component)`, `setMaxLength(int)`.
- `net.minecraft.client.gui.components.Checkbox` — `static Builder builder(Component, Font)`;
  `Builder.selected(boolean)/onValueChange(OnValueChange)`; `interface OnValueChange { void onValueChange(Checkbox, boolean); }` (final, `NOP`);
  `selected()`.
- `net.minecraft.client.gui.components.AbstractSliderButton` — `AbstractSliderButton(int x,int y,int width,int height,Component,double initialValue)`;
  `protected double value`; abstract `updateMessage()`, `applyValue()` (subclass to route changes).
- `net.minecraft.client.gui.components.ScrollableLayout` — package `components`, not `layouts`;
  `ScrollableLayout(Minecraft, Layout content, int maxHeight)`.
- `net.minecraft.client.gui.screens.Screen` — `children`/`renderables` are `ArrayList`s;
  `protected void clearWidgets()` clears both; `protected <T extends GuiEventListener & Renderable> T addRenderableWidget(T)`;
  `repositionElements()` → `rebuildWidgets()` → `clearWidgets()` then `setInitialFocus()`.
  **26.2 render API (corrected — `GuiGraphics` no longer exists):** the per-frame hook is
  `public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)`
  (default iterates `renderables`, calling each `Renderable#extractRenderState`). `Renderable` is now
  `void extractRenderState(GuiGraphicsExtractor,int,int,float)`. `BlueprintScreen` flushes the deferred
  diff at the top of `extractRenderState`, before `super`, exactly as the old plan flushed before `render`.
- `net.minecraft.network.chat.MutableComponent#withColor(int)` → `Style#withColor(int)` (0xRRGGBB text color).
