# BlueprintUI State Management Plan

_Date:_ August 15, 2026  
_Scope:_ retained widget tree state updates without destructive `rebuild()` calls

## Goal

Implement the retained-tree state model described in the state-management note:

- the DSL builds the widget tree once
- widgets stay mounted
- dynamic widget properties read current application state through `Value<T>` / `Supplier<T>`
- user interactions continue to push changes back into application state through callbacks

This keeps BlueprintUI simple for Minecraft screens while avoiding a full reactive runtime or whole-tree rebuild loop.

## Desired Runtime Model

```text
Application State --Value/Supplier--> Widget properties
Widget callbacks -------------------> Application State
```

Concrete examples:

- `Label().text(() -> Integer.toString(counter))`
- `Button().enabled(() -> counter > 0)`
- `Button().onPress(() -> counter++)`

The widget tree remains retained. Dynamic values are resolved during frame work such as measure, layout, render, and input checks where needed.

## Implementation Steps

### 1. Add a core dynamic-value abstraction

Create a small internal abstraction in `projects/core/src/client/java/com/obscure/blueprintui/ui/core/`:

- `Value<T>` as a functional interface with `T get()`
- `Values` helpers for:
  - `constant(T value)`
  - `dynamic(Supplier<T> supplier)`
- optional future-safe helpers such as `map(...)` can be added now if they stay tiny

Why first:

- it gives the API a stable internal type instead of coupling the whole UI model to raw `Supplier<T>`
- it lets widgets support both constant and dynamic values through one internal path

### 2. Establish a frame update contract in `BlueprintScreen`

Refine `BlueprintScreen` so the retained tree is created once during `init()` and only rebuilt explicitly for structural changes.

Implementation work:

- keep `root()` for initial tree creation
- treat `rebuild()` as an escape hatch for structural tree replacement, not normal state refresh
- make the per-frame flow explicit inside `extractRenderState(...)`

Target frame flow:

```text
begin frame
resolve dynamic widget state as needed
measure
layout
render
end frame
```

This matches the current architecture well because layout already happens during frame rendering.

### 3. Add per-frame value caching hooks

Introduce lightweight frame-scoped caching so dynamic values can be read multiple times in one frame without repeating work.

Suggested shape:

- `BlueprintScreen` owns a monotonically increasing frame id
- dynamic values may memoize against the current frame id
- widgets can safely call `text()`, `enabled()`, or similar accessors from both `measure()` and `render()` without double-running expensive suppliers in the same frame

This should stay optional and small. The main requirement is preserving correctness if a widget reads the same value more than once per frame.

### 4. Upgrade widget properties from raw fields to value-backed accessors

Start with the widgets that already expose state in the demo:

- `projects/core/src/client/java/com/obscure/blueprintui/ui/widgets/LabelWidget.java`
- `projects/core/src/client/java/com/obscure/blueprintui/ui/widgets/ButtonWidget.java`

Changes for `LabelWidget`:

- replace raw `String text` with `Value<String>`
- default to a safe empty value instead of nullable text
- add overloads:
  - `text(String text)`
  - `text(Supplier<String> text)`
  - `text(Value<String> text)` if desired internally
- make both `measure()` and `render()` read through `text()`

Changes for `ButtonWidget`:

- replace raw `String text` with `Value<String>`
- replace raw `boolean enabled` with `Value<Boolean>`
- keep `Runnable onPress` as the UI-to-state path
- add overloads:
  - `text(String text)`
  - `text(Supplier<String> text)`
  - `enabled(boolean enabled)`
  - `enabled(BooleanSupplier enabled)` or `enabled(Supplier<Boolean>)`

Important rule:

- widget getters should expose resolved values, while storage stays value-backed internally

### 5. Add base-widget support for dynamic common properties

After `LabelWidget` and `ButtonWidget` prove the pattern, move reusable state into `Widget` where it makes sense.

Good candidates:

- visibility
- width / height if the DSL ever wants computed sizes
- style flags that need to respond to state

Do not generalize too early. Start with properties that are already clearly useful in the current library surface.

### 6. Keep layout dynamic-friendly

Dynamic text and other values can change a widget's measured size between frames. The current layout engine is already close to what this plan needs, but we should formalize the rule:

- `measure()` must always use the current resolved value
- `layoutChildren()` must run from current measurements each frame

This allows cases like:

- counter text growing from `9` to `10`
- button labels changing length
- future text fields reflecting live content

No separate invalidation system is required as long as frame-time measure and layout remain cheap enough for normal screen sizes.

### 7. Migrate the example screens away from state-driven rebuilds

Update both example screens:

- `projects/example/src/client/java/com/obscure/blueprintui/example/ExampleScreen.java`
- `projects/core/src/client/java/com/obscure/blueprintui/client/config/ExampleScreen.java`

Replace:

- `.text(String.valueOf(counter))`
- `.enabled(counter > 0)`
- `counter++; rebuild();`

With:

- `.text(() -> Integer.toString(counter))`
- `.enabled(() -> counter > 0)`
- callbacks that mutate state without calling `rebuild()` when structure is unchanged

`rebuild()` should remain only for future cases where the child tree itself changes shape.

### 8. Confirm processor and DSL ergonomics stay clean

The generated `Widgets` factories do not need architectural changes for this plan, but the fluent API should stay ergonomic:

- existing calls like `Label().text("Hello")` must still work
- dynamic calls like `Label().text(() -> "Count: " + count)` should feel first-class
- method overloads should not introduce ambiguous calls

Review:

- `projects/processor/src/main/java/com/obscure/blueprintui/processor/WidgetProcessor.java`

No DSL redesign should be needed in this phase.

### 9. Add focused verification for the first dynamic widgets

Verification should cover:

- `LabelWidget.measure()` and `render()` using the same resolved value path
- `ButtonWidget.enabled()` gating both rendering state and click handling
- counter example updating without `rebuild()`
- reset button enabling/disabling live

Suggested checks:

- small unit tests for `Value` / `Values`
- compile verification with `./gradlew build`
- manual user validation in the example screen for visual and interaction behavior

## Recommended Order of Delivery

1. `Value<T>` and `Values`
2. `BlueprintScreen` frame contract
3. frame cache support
4. `LabelWidget` migration
5. `ButtonWidget` migration
6. example screen migration
7. verification and cleanup

## Non-Goals For This Phase

Do not bundle these into the first pass unless they become necessary:

- signal graphs
- dependency tracking
- subscriptions
- diffing / reconciliation
- automatic child-tree regeneration
- a full focus system
- complex state stores inside BlueprintUI itself

Those can come later if real widgets demand them. The point of this phase is to make retained widgets reactive enough for common Minecraft GUI state without making the framework heavy.

## Success Criteria

This plan is complete when:

- simple state changes no longer require `rebuild()`
- text and enabled-state bindings can be dynamic
- layout remains correct when dynamic content changes size
- the example screen demonstrates retained-widget state updates clearly
- BlueprintUI still feels like plain Java, not a mandatory framework-specific state system
