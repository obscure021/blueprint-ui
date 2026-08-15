# Required and Optional Properties in the Blueprint DSL

_Date: August 15, 2026_

_Status: Design exploration; no implementation is implied by this document_

## The problem

Blueprint currently creates widgets through generated zero-argument factory methods and configures them through mutable fluent setters:

```java
return Label()
        .text(Component.literal("Hello"))
        .textColor(Color.WHITE)
        .drawShadow(true);
```

At the call site, `text`, `textColor`, and `drawShadow` all look equally optional. They are not. A label can reasonably default its colour and shadow behavior, but it cannot meaningfully measure or render without text. The current `LabelWidget` makes that distinction only accidentally: omitting `.text(...)` eventually produces a `NullPointerException`.

The DSL needs to answer four separate questions:

1. How does a widget author declare that a property is required?
2. How does an application author discover that requirement?
3. When is an omitted property rejected: by the compiler, when the tree is built, or during rendering?
4. Can the API enforce the rule without making ordinary widget declarations noisy?

This document covers the practical Java design space, including compile-time and runtime approaches. No Java API can provide arbitrary named arguments, order-independent typestate, inheritance-friendly fluent setters, and simple generated signatures simultaneously. Each compile-time option chooses which constraint to accept.

## Desired ergonomics

The ideal call site remains close to the existing DSL:

```java
Label()
    .text(Component.literal("Hello")) // required
    .textColor(Color.YELLOW)          // optional
    .drawShadow(false);               // optional
```

A good design should also provide:

- an obvious declaration at the widget class;
- an error attached to the widget construction, not a later rendering crash;
- support for constant and dynamic `Value<T>` properties;
- usable diagnostics for nested trees;
- a sensible story for widgets with two or more required properties;
- compatibility with `WidgetProcessor` and generated `Widgets` factories;
- a migration path for existing consumers.

The examples below use these illustrative declarations:

```java
@RegisterWidget
public final class LabelWidget extends Widget<LabelWidget>
{
    private Value<Component> text;
    private Color textColor = Color.BLACK;

    // Required: no meaningful default exists.
    public LabelWidget text(Component text) { /* ... */ return this; }
    public LabelWidget text(Value<Component> text) { /* ... */ return this; }

    // Optional: BLACK is a valid default.
    public LabelWidget textColor(Color color) { /* ... */ return this; }
}
```

## First principle: required is not the same as non-null

These concepts should be represented separately:

- **Required** means the caller must supply the property.
- **Non-null** means the supplied or resolved value may not be `null`.
- **Optional** means omission is valid because the widget has defined behavior without the call.
- **Defaulted** means omission selects a documented value.
- **Conditionally required** means the requirement depends on another property, such as `tooltip` being required only when `showTooltip` is true.

For example, a required `Value<Component>` can still be present while its supplier resolves to `null`. Presence validation and resolved-value validation therefore need different errors.

Do not infer requiredness merely from `@NotNull`, `@NonNull`, or the absence of `@Nullable`. Nullness tools answer whether a value can be null, not whether a fluent setter was called.

## Option 1: safe defaults eliminate the requirement

The simplest option is to make every property genuinely optional:

```java
private Value<Component> text = Value.of(Component.empty());
```

Then this is valid:

```java
Label().textColor(Color.YELLOW);
```

### Strengths

- perfect compatibility with the current DSL;
- no processor work;
- no new types, terminal methods, or exceptions;
- impossible to crash merely because a property was omitted.

### Weaknesses

- it can conceal real authoring mistakes;
- an empty label, unbound text field, or button with a no-op action may silently appear broken;
- a default is dishonest when the widget has no useful meaning without the value.

### Best use

Use a default only when omission is a legitimate UI choice. `textColor`, `drawShadow`, `enabled`, spacing, and alignment are good candidates. A label's text could default to empty if Blueprint intentionally considers an empty label useful; otherwise it should remain required.

This option should always be considered first because reducing the number of required properties improves every other design.

## Option 2: runtime validation with a custom DSL exception

Keep the current fluent API and track whether required setters were called. Validate the complete tree after `root()` returns and before initialization or rendering.

### Widget-author API

Requiredness can be declared on setters:

```java
@RequiredProperty("text")
public LabelWidget text(Component text)
{
    this.text = Value.of(Objects.requireNonNull(text, "text"));
    this.textWasSet = true;
    return this;
}

@RequiredProperty("text")
public LabelWidget text(Value<Component> text)
{
    this.text = Objects.requireNonNull(text, "text");
    this.textWasSet = true;
    return this;
}
```

The annotation processor could generate the tracking and validation code rather than requiring a handwritten `textWasSet` field.

### Lifecycle

```java
public void rebuild()
{
    Widget<?> candidate = root();
    candidate.mount(this);
    WidgetValidator.validateTree(candidate);
    candidate.init();
    this.rootWidget = candidate;
}
```

Validation should aggregate all missing properties so the user fixes the screen in one pass:

```text
Invalid Blueprint widget tree: 2 required properties are missing
  root > Column[0] > Label: text
  root > Column[1] > Button: onPress
```

Use a framework exception such as:

```java
public final class InvalidWidgetTreeException extends IllegalStateException
{
    public InvalidWidgetTreeException(List<WidgetProblem> problems)
    {
        super(WidgetProblem.format(problems));
    }
}
```

An unchecked exception is preferable to a checked exception here. A checked exception would force every `root()` implementation to declare or catch it but would not prove that a property was configured.

### Strengths

- preserves the exact current call-site syntax;
- supports any number of required and conditionally required properties;
- works across variables, helper methods, loops, branches, and third-party widgets;
- can report the full tree path and all mistakes together;
- relatively small implementation and migration cost.

### Weaknesses

- not compile-time safe;
- failures appear only when the screen is constructed;
- setter presence requires explicit tracking; checking `field == null` is insufficient when null is a meaningful value or a dynamic supplier is used;
- reflection-based validation would add fragility and should be avoided in favor of generated metadata or explicit methods.

### Best use

This is the best baseline regardless of which compile-time option is selected. Runtime validation remains necessary for dynamic values, conditional rules, deserialization, reflection, binary compatibility, and custom widgets compiled without Blueprint's optional static tooling.

## Option 3: validate locally at the point of first use

Each widget can throw a custom exception from `measure()`, `render()`, `init()`, or a getter:

```java
public Component text()
{
    if (text == null)
    {
        throw new MissingRequiredPropertyException("Label", "text");
    }
    return text.get();
}
```

### Strengths

- minimal framework work;
- error is much clearer than a `NullPointerException`;
- third-party widgets can implement it independently.

### Weaknesses

- still runtime-only;
- fail-fast behavior reveals one mistake at a time;
- the error occurs late and may depend on a particular layout/render path;
- the widget usually cannot report its full location in the tree;
- validation becomes inconsistent across widgets.

### Verdict

Useful as defensive backstop code, but weaker than centralized tree validation. If adopted, getters should still never leak an accidental `NullPointerException`.

## Option 4: required values as generated factory arguments

Generate factory parameters for required properties and leave optional properties fluent:

```java
Label(Component.literal("Hello"))
    .textColor(Color.YELLOW)
    .drawShadow(false);
```

For a widget with several requirements:

```java
Image(textureId, 64, 64)
    .fit(ImageFit.CONTAIN);
```

Widget authors could declare the mapping with annotations:

```java
@RequiredProperty(order = 0)
public LabelWidget text(Component text) { /* ... */ }
```

The processor would generate something equivalent to:

```java
public static LabelWidget Label(Component text)
{
    return new LabelWidget().text(text);
}
```

The no-argument `Label()` must be removed, made non-public, or deprecated and delegated to runtime validation. If it remains freely available, the compile-time guarantee is only advisory.

### Strengths

- ordinary Java compile-time enforcement;
- simple generated implementation;
- excellent for one obvious required value;
- no terminal `.build()`;
- returned value is the real widget, so all existing inherited fluent setters continue to work.

### Weaknesses

- Java lacks named arguments, so several same-typed parameters are easy to swap;
- factory calls become dense as requirements grow;
- overloads for `Component` and `Value<Component>` multiply signatures;
- changing required properties is source-incompatible;
- the required values occur before the visual fluent chain, which may feel less declarative.

### Ergonomic improvement: one primary argument only

A pragmatic rule is that a widget may expose at most one positional primary requirement:

```java
Label(text)
Button(text).onPress(...)
Image(texture).size(64, 64)
```

Any widget that appears to need four required factory arguments probably wants a required props type, staged API, or a different widget abstraction.

## Option 5: generated required stages that preserve `Label().text(...)`

This is the closest compile-time-safe form of the current syntax. `Label()` returns a type that is **not a widget**. Calling the required setter transitions to the actual `LabelWidget`:

For a complete implementation-oriented expansion of this design, including annotations, generated code, inheritance, scaling, compatibility, and testing, see [Generated Ordered Required Stages for Blueprint](generated_required_stages.md).

```java
public interface LabelNeedsText
{
    LabelWidget text(Component text);
    LabelWidget text(Value<Component> text);
}

public static LabelNeedsText Label()
{
    return new LabelNeedsText()
    {
        @Override
        public LabelWidget text(Component text)
        {
            return new LabelWidget().text(text);
        }

        @Override
        public LabelWidget text(Value<Component> text)
        {
            return new LabelWidget().text(text);
        }
    };
}
```

The desired call compiles:

```java
Widget<?> greeting = Label()
        .text(Component.literal("Hello"))
        .textColor(Color.YELLOW);
```

Omission does not compile because `LabelNeedsText` is not a `Widget<?>`:

```java
Column().children(
    Label().textColor(Color.YELLOW) // compile error: textColor is unavailable
);
```

### Strengths

- keeps the ergonomic `Label().text(...)` spelling;
- produces a real compiler error at the screen source;
- no terminal `.build()`;
- turns a declared order into guided autocomplete and a consistent semantic-first construction protocol;
- scales linearly because each logical requirement adds one stage instead of generating every property-order combination;
- generated stage types can remain implementation details.

### Weaknesses

- optional widget setters intentionally remain unavailable until the ordered required protocol is complete;
- overload handling and API documentation are processor responsibilities;
- direct `new LabelWidget()` must be restricted or still runtime-validated if a global guarantee is desired.

### Multiple required properties with a fixed order

```java
TextureStage image = Image();
SizeStage withTexture = image.texture(textureId);
ImageWidget ready = withTexture.size(64, 64);
```

Normal use remains compact:

```java
Image()
    .texture(textureId)
    .size(64, 64)
    .fit(ImageFit.CONTAIN);
```

The order is generated, documented, and treated as part of the widget's API. It guides completion, makes every construction read consistently, allows semantic dependencies between steps, and avoids combinatorial typestate generation. If several values form one inseparable concept, one ordered step can accept a semantic value object or a multi-parameter method.

### Verdict

This is the strongest compile-time option for Blueprint's present style. Use it as a canonical ordered construction protocol; when a widget accumulates many steps, group related values or reconsider the widget boundary for human readability rather than processor scalability.

## Option 6: a terminal staged builder

Return a builder rather than the widget, and expose `.build()` only after all requirements have been supplied:

```java
LabelWidget label = Label()
        .text(Component.literal("Hello"))
        .textColor(Color.YELLOW)
        .build();
```

Conceptually:

```java
interface NeedsText
{
    Ready text(Component value);
}

interface Ready
{
    Ready textColor(Color value);
    LabelWidget build();
}
```

### Strengths

- compile-time enforcement;
- construction and runtime widget state are cleanly separated;
- builders can collect values before allocating the widget;
- direct widget constructors can be hidden;
- scales better to immutable widgets.

### Weaknesses

- `.build()` is noisy throughout a nested JSX-like tree;
- `children(Widget<?>...)` no longer accepts an unfinished chain, which is correct but makes every child end in `.build()`;
- optional properties before required ones again require duplicated staged methods or generated proxies;
- fixed stages impose an order unless the processor generates combinations.

### Auto-building does not retain the guarantee

Making `children(...)` accept `WidgetBuilder<?>...` and build automatically is ergonomic:

```java
Column().children(Label().text("Hello"));
```

However, if an incomplete stage implements the same `WidgetBuilder` interface, it can also be passed. Separate incomplete and complete builder types are still necessary.

## Option 7: order-independent typestate builders

Encode whether each property has been supplied in generic type parameters:

```java
LabelBuilder<Missing, Missing> builder = Label();
LabelBuilder<Present, Missing> withText = builder.text("Hello");
LabelBuilder<Present, Present> ready = withText.id("greeting");
LabelWidget label = ready.build();
```

In theory this permits required setters in any order. In practice, Java cannot conditionally expose `build()` based on generic type equality without extra interfaces, subclasses, casts hidden in generated code, or a separate state class for every valid combination.

For `N` independent required properties, a straightforward generated state machine has up to `2^N` states.

### Strengths

- compile-time enforcement;
- required properties can be order-independent;
- intellectually complete for small generated APIs.

### Weaknesses

- large and confusing generated signatures;
- poor compiler messages;
- state explosion;
- Java type inference and inheritance make fluent base-widget properties awkward;
- public API and IDE completion expose implementation machinery.

### Verdict

Do not use this as Blueprint's general solution. It is defensible only for a generated builder with two required fields and carefully hidden types.

## Option 8: immutable required props objects

Group required values in a semantic record, then keep visual modifiers fluent:

```java
public record ImageSource(Identifier texture, int width, int height)
{
    public ImageSource
    {
        Objects.requireNonNull(texture, "texture");
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Image dimensions must be positive");
        }
    }
}
```

Call site:

```java
Image(new ImageSource(textureId, 64, 64))
    .fit(ImageFit.CONTAIN);
```

Or use a domain-specific value that already exists:

```java
TextField(model)
    .placeholder(Component.literal("Search"));
```

### Strengths

- compile-time presence guarantee;
- names the group of values and gives it a place for cross-field validation;
- avoids ambiguous piles of factory arguments;
- props can be reused, cached, tested, or serialized;
- excellent for complex widgets with a natural required configuration object.

### Weaknesses

- verbose for a single property;
- the record constructor is still positional unless static named factories are added;
- introduces an additional public type per complex widget;
- can feel unlike the fluent DSL if overused.

### Best use

Use semantic domain objects when the required values form one concept. Do not create `LabelRequiredProps` merely to wrap a single `Component`.

## Option 9: a required configuration lambda

A lambda can simulate a named configuration block:

```java
Label(required -> required.text(Component.literal("Hello")))
    .textColor(Color.YELLOW);
```

But a `Consumer<LabelWidget>` does **not** enforce anything:

```java
Label(label -> label.textColor(Color.YELLOW)); // compiles without text
```

To enforce completion, the lambda must return a completed stage:

```java
public static LabelWidget Label(
        Function<LabelNeedsText, LabelWidget> configure)
{
    return configure.apply(new LabelStart());
}
```

Call site:

```java
Label(required -> required.text(Component.literal("Hello")))
    .textColor(Color.YELLOW);
```

### Strengths

- compile-time enforcement when the callback returns a ready type;
- required properties can look named;
- the result is a normal widget;
- stages can be generated.

### Weaknesses

- more punctuation and nesting than the current DSL;
- users can find the lambda ceremony heavier than positional arguments;
- multiple requirements still need fixed stages or typestate;
- stack traces and inference errors become less direct.

### Verdict

Technically sound, but the extra lambda is probably not a good default for a DSL whose main advantage is visual readability. It remains a useful opt-in for complex widgets.

## Option 10: explicit `.require(...)` blocks

Separate required and optional configuration visually:

```java
Label()
    .require(required -> required.text(Component.literal("Hello")))
    .textColor(Color.YELLOW);
```

This can be runtime-only with a `Consumer`, or compile-time-safe if `.require(...)` accepts and returns staged types.

### Strengths

- makes the distinction highly visible;
- keeps positional parameters out of the factory;
- can group several requirements.

### Weaknesses

- repeats information: both `.require(...)` and the required-only interface say the same thing;
- a `Consumer` version provides no compile-time guarantee;
- a staged `Function` version inherits the complexity of options 5, 7, and 9;
- visually heavy for common widgets.

### Verdict

Reasonable as an explicit configuration mode, but inferior to a direct staged `.text(...)` for one required property.

## Option 11: annotations plus a javac AST processor

One might annotate setters and have `WidgetProcessor` inspect screen syntax:

```java
Label().textColor(Color.YELLOW); // processor reports missing text
```

Standard annotation processing is good at inspecting declarations and generating files. It is not designed to perform reliable whole-program data-flow analysis over arbitrary method bodies. `javax.lang.model` does not provide a portable, stable API for proving that every fluent chain calls a setter.

An implementation could depend on internal `com.sun.tools.javac.*` trees, but it would have to understand aliases, helpers, branches, loops, method returns, and separate compilation:

```java
LabelWidget label = Label();
configureLabel(label);
return label;
```

### Strengths

- potentially preserves the exact current API;
- errors can point directly at DSL expressions;
- declarations and generated documentation can share annotations.

### Weaknesses

- non-portable javac internals;
- brittle across JDK and compiler changes;
- difficult or impossible to prove arbitrary Java flows soundly;
- Gradle and IDE builds may disagree;
- annotation processors cannot rewrite Java types after ordinary type checking;
- false positives or false negatives would damage trust in the DSL.

### Verdict

Do not put this analysis into the existing annotation processor. Use generated Java types for compile-time guarantees, or a dedicated compiler-checker integration for optional diagnostics.

## Option 12: a dedicated compiler checker

Build a plugin for Error Prone, the Checker Framework, or javac that performs data-flow analysis using annotations such as:

```java
@RequiredProperty
public LabelWidget text(Component text) { /* ... */ }
```

The checker could recognize generated widget factories and warn or fail when a value escapes into `children(...)`, `return`, or assignment without all obligations being discharged.

### Strengths

- can preserve the existing runtime API;
- can offer precise source diagnostics and IDE integration where supported;
- data-flow analysis can handle more cases than syntax matching;
- rules could support project-specific conditional requirements.

### Weaknesses

- substantial compiler-tooling project;
- every consumer must install and configure the checker;
- Java compiler and IDE support will vary;
- analysis must define escape, alias, helper-method, and interprocedural behavior;
- unless mandatory in every build, it is an additional lint tier rather than an API-level guarantee.

### Verdict

This is the compile-time solution if preserving the exact unrestricted fluent API is non-negotiable. It is too heavy to be the first solution for Blueprint, but could later provide richer lint on top of generated metadata.

## Option 13: separate strict and relaxed factory APIs

Offer a strict generated API while keeping a lower-level escape hatch:

```java
// Recommended, compile-time-safe entry point.
Widgets.Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW);

// Advanced or compatibility path, runtime-validated.
UnsafeWidgets.Label()
    .textColor(Color.YELLOW);
```

Alternatively, keep constructors public but label them as low-level and validate at runtime.

### Strengths

- permits migration without immediately breaking consumers;
- framework code and unusual factories retain flexibility;
- strict DSL users get strong guarantees.

### Weaknesses

- two ways to build widgets increase documentation and support cost;
- users may choose the escape hatch routinely;
- the library cannot claim global compile-time safety.

### Best use

Use temporarily during migration, not as the permanent public story unless Blueprint explicitly distinguishes safe DSL APIs from low-level widget APIs.

## Option 14: hybrid compile-time and runtime enforcement

Compile-time and runtime techniques solve different portions of the problem and work best together:

1. Widget authors annotate required setters.
2. The processor generates factory stages for simple unconditional requirements.
3. Generated or handwritten widget metadata supports centralized tree validation.
4. Runtime validation handles conditional rules and values resolved from suppliers.
5. A future optional checker can provide extra diagnostics for low-level construction.

Example declaration:

```java
@RegisterWidget
public final class LabelWidget extends Widget<LabelWidget>
{
    @RequiredProperty(order = 0)
    public LabelWidget text(Component value) { /* ... */ return this; }

    @RequiredProperty(order = 0)
    public LabelWidget text(Value<Component> value) { /* ... */ return this; }
}
```

Generated strict API:

```java
Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW);
```

Runtime conditional validation:

```java
@Override
protected void validate(ValidationContext context)
{
    context.require(textWasSet, "text");
    context.require(!multiline() || maxLinesWasSet, "maxLines", "when multiline is enabled");
}
```

This is not redundant. The type system proves that the normal generated construction path supplied unconditional properties. Runtime validation protects every other path and validates facts that Java's type system cannot express ergonomically.

## Comparison

| Option | Call-site ergonomics | Compile-time | Order-independent | Processor/tooling cost | Recommended role |
|---|---|---:|---:|---:|---|
| Safe defaults | Excellent | Not needed | Yes | None | Use whenever omission is valid |
| Tree validation + custom exception | Excellent | No | Yes | Low-medium | Mandatory baseline |
| Validate at first use | Excellent | No | Yes | Low | Defensive backstop only |
| Factory arguments | Good for 1 value | Yes | Positional | Low | Simple primary requirement |
| Generated required stages | Excellent for 1 value | Yes | No, unless complex | Medium | Best strict Blueprint syntax |
| Terminal staged builder | Fair | Yes | Usually no | Medium | Immutable/separate builders |
| Generic typestate | Poor | Yes | Yes | High | Avoid generally |
| Required props record | Good for a concept | Yes | Record is positional | Low | Complex semantic input |
| Configuration lambda | Fair | Yes if staged | Usually no | Medium | Optional complex API |
| `.require(...)` block | Fair | Depends | Depends | Medium | Explicit but verbose alternative |
| AST annotation processor | Excellent | Aspirational | Analysis-dependent | Very high | Avoid |
| Dedicated compiler checker | Excellent | Yes when installed | Analysis-dependent | Very high | Future optional lint |
| Strict and relaxed APIs | Good | Strict path only | Depends | Medium | Migration technique |
| Hybrid | Excellent on common path | Yes on common path | Runtime fallback | Medium | Recommended architecture |

## Recommended design for Blueprint

Use a hybrid with three levels.

### Level 1: distinguish declarations explicitly

Introduce source-retained property metadata rather than inferring rules from field initialization or nullness:

```java
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.METHOD)
public @interface RequiredProperty
{
    int order() default 0;
    String value() default "";
}
```

Overloads representing the same logical property use the same name/order. The processor should reject inconsistent overload declarations and required methods that do not look like fluent setters.

Optional setters need no annotation when their default is clear. An `@OptionalProperty` annotation is useful only for generated documentation; absence of `@RequiredProperty` should mean optional.

### Level 2: generate a strict ergonomic entry path

For one required property, generate a pre-widget stage:

```java
Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW);
```

`Label()` returns `LabelNeedsText`, and either `text(...)` overload returns `LabelWidget`. This keeps the current visual style and makes omission fail during Java compilation.

For multiple requirements:

- use fixed stages only when the requirements have an obvious sequence;
- use one semantic props object when the values form a concept;
- reconsider the widget design if it needs many unrelated required values;
- do not generate exponential order-independent typestate.

Common optional properties such as `margin` before the first required property should initially be disallowed. Requiring the semantic content first is readable:

```java
Label()
    .text("Hello")
    .margin(Insets.from(4));
```

If real usage shows a need for optional-first chains, the processor can later generate a small deferred proxy. That complexity should not be paid preemptively.

### Level 3: validate every completed tree at runtime

Add generated validation metadata and throw one `InvalidWidgetTreeException` containing all problems and tree paths before `init()` or rendering.

This covers:

- direct constructors;
- legacy zero-argument factories during migration;
- reflection and third-party widget creation;
- conditional requirements;
- required dynamic properties whose suppliers resolve to invalid values.

The runtime rule should distinguish:

```text
missing property: setter was never called
invalid property: setter was called with or resolved to an invalid value
```

## Suggested generated shape

The current `WidgetProcessor` already validates `@RegisterWidget`, requires public no-argument constructors, and generates `Widgets`. It can be extended incrementally.

Illustrative generated code:

```java
@Generated("com.obscure.blueprintui.processor.WidgetProcessor")
public final class Widgets
{
    private Widgets() { }

    public interface LabelNeedsText
    {
        LabelWidget text(Component value);
        LabelWidget text(Value<Component> value);
    }

    public static LabelNeedsText Label()
    {
        return new LabelNeedsText()
        {
            @Override
            public LabelWidget text(Component value)
            {
                return new LabelWidget().text(value);
            }

            @Override
            public LabelWidget text(Value<Component> value)
            {
                return new LabelWidget().text(value);
            }
        };
    }

    public static ButtonWidget Button()
    {
        return new ButtonWidget();
    }
}
```

Whether `Button.onPress` is required is a product decision. A disabled/decorative button may legitimately have a no-op action; if Blueprint considers every button interactive, `onPress` should be required and receive the same staged treatment.

Anonymous allocation can be avoided by generating a private stage class or by exposing a static method reference-backed implementation. That is an implementation optimization, not an API decision.

## Processor validation rules

If required-property generation is implemented, the processor should fail compilation when:

- a required setter is not public;
- it has no value parameter or has an unsupported signature;
- it does not return the widget type or a compatible fluent type;
- overloads for one logical property disagree about ordering;
- two different logical properties use the same stage order;
- a required property's types produce ambiguous generated overloads;
- multiple required properties have no deterministic order;
- a widget declares requirements that the selected generation strategy cannot represent;
- a factory name or generated stage name collides with another generated type.

The generated factory method itself provides call-site compile-time enforcement. Processor diagnostics mainly protect widget authors from declaring an API that cannot be generated safely.

## Conditional requirements

Avoid encoding conditional requirements in staged Java types unless there are only two clear modes with separate factories.

Runtime form:

```java
context.require(
        !showTooltip() || tooltipWasSet,
        "tooltip",
        "required when showTooltip is true"
);
```

Separate factories can make important modes compile-time-safe:

```java
Tooltip(text)                 // plain tooltip
InteractiveTooltip(text, action) // action is structurally required
```

This is usually clearer than a generic state machine whose required properties change after `.interactive(true)`.

## Migration plan

### Phase 1: prevent accidental crashes

- decide which existing properties are truly required;
- give honest defaults to everything else;
- add explicit presence tracking;
- add centralized aggregate validation and `InvalidWidgetTreeException`;
- retain current generated factories.

This phase is source-compatible and immediately replaces late null failures with useful diagnostics.

### Phase 2: add strict generated stages

- teach `WidgetProcessor` to read `@RequiredProperty` setters;
- generate a stage for widgets with one required property;
- generate ordered stages only for well-justified multi-property widgets;
- add compile-fail processor fixtures for omitted requirements and compile-pass fixtures for valid chains.

Changing `Label()` from `LabelWidget` to `LabelNeedsText` is source-compatible for normal complete chains but can break code that stores the intermediate result:

```java
LabelWidget label = Label(); // will stop compiling
```

That break is desirable but should be announced as an API change.

### Phase 3: close low-level escape hatches if desired

- consider making widget constructors package-private or otherwise limiting direct construction;
- keep a documented low-level creation API if third-party extension requires it;
- retain runtime validation even after strict factories are established.

### Phase 4: optional richer static analysis

Only if users strongly need arbitrary helper-based fluent construction, evaluate a dedicated Error Prone or Checker Framework integration. Do not couple baseline Blueprint usability to it.

## Testing strategy

Compile-time APIs need compilation tests, not only unit tests.

Required fixtures should include:

```java
// Compiles.
Widget<?> label = Label().text(Component.literal("Hello"));

// Does not compile.
Widget<?> label = Label();

// Compiles through an overload.
Widget<?> label = Label().text(() -> Component.literal("Dynamic"));

// Does not compile when inserted in a tree unfinished.
Widget<?> root = Column().children(Label());
```

Runtime tests should verify:

- all missing properties are aggregated;
- nested child paths are stable and understandable;
- presence and resolved-value failures are distinct;
- validation occurs before `init()`, `measure()`, or `render()`;
- conditionally required properties report the activating condition;
- third-party and directly constructed widgets use the same validation protocol.

Processor tests should verify:

- overloaded required setters generate one stage with all valid overloads;
- invalid required-setter signatures produce diagnostics on the declaration;
- stage and factory ordering is deterministic;
- inherited optional fluent methods remain available after the required transition;
- generated source works under the project's same-compilation constraints.

The last point matters in this repository: `Widgets` is imported by sources in the same compilation. The existing processor generates early for that reason and rejects widgets discovered in later rounds. Required-stage generation should extend the existing output; it does not remove that architectural constraint.

## Final recommendation

Adopt this policy:

> A property is optional only when omission has documented, useful behavior. Unconditional required properties are declared explicitly, enforced by the generated factory type where ergonomically practical, and always validated when the widget tree is completed.

Concretely:

1. Add `@RequiredProperty` as the single source of truth.
2. Add aggregate runtime validation with `InvalidWidgetTreeException` first.
3. Generate `LabelNeedsText`-style stages for widgets with one natural required property, preserving `Label().text(...)`.
4. Use a semantic props object or an ordered stage only for genuinely complex widgets.
5. Keep conditional validation at runtime or split the widget into explicit modes.
6. Avoid generic typestate and AST inspection in the main processor.
7. Consider a compiler checker later only as optional advanced lint.

This gives Blueprint strong compile-time ergonomics on the common path without forcing every widget into a complicated builder framework, while runtime validation guarantees that alternate construction paths fail early and clearly.
