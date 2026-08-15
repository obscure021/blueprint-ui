# Generated Ordered Required Stages for Blueprint

_Date: August 15, 2026_

_Status: Detailed design proposal; no implementation is included_

For runnable code, see [Ordered Required Stages: Self-Contained Code Examples](generated_required_stages_examples.md). It contains a simple single-file example and a separate detailed annotation-processor project.

## Summary

Blueprint can distinguish required and optional widget properties at Java compile time without changing the characteristic DSL shape:

```java
Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW)
    .drawShadow(false);
```

The central idea is that `Label()` does not initially return `LabelWidget`. It returns a generated required-stage interface that exposes only the first required property. Supplying that property advances construction to the next stage or, after the final requirement, returns the completed widget.

```text
Label()
  -> LabelNeedsText
  -> .text(...)
  -> LabelWidget
  -> optional widget properties
```

For multiple required properties, Blueprint defines one canonical order:

```text
Image()
  -> ImageNeedsTexture
  -> .texture(...)
  -> ImageNeedsSize
  -> .size(...)
  -> ImageWidget
  -> optional widget properties
```

The order is a feature of the API:

- autocomplete always presents the next meaningful step;
- every instance of a widget reads in the same semantic order;
- later required values can depend conceptually on earlier ones;
- compiler errors occur at the unfinished construction;
- generated code grows linearly rather than exponentially;
- no terminal `.build()` is needed.

Widget authors declare the protocol by annotating required property methods. `WidgetProcessor` discovers those annotations and generates the stages, transition implementation, and factory method automatically.

## Goals

The design should provide:

- compile-time rejection when a required property is omitted;
- the existing `Label().text(...)` visual style;
- a canonical, author-defined order for multiple requirements;
- normal optional fluent setters after required construction is complete;
- overloads such as `Component` and `Value<Component>` at one stage;
- deterministic generated source;
- clear processor diagnostics for invalid widget declarations;
- linear scaling with the number of widgets and required properties;
- a runtime validation backstop for direct construction and dynamic values.

## Non-goals

This proposal does not attempt to provide:

- order-independent required setters;
- arbitrary optional setters between required steps;
- a typestate combination for every possible property subset;
- whole-program analysis of arbitrary Java helper methods;
- automatic proof that a dynamic `Value<T>` never resolves to an invalid value;
- global safety while public constructors remain an unrestricted escape hatch.

These exclusions keep the public DSL small and the generated implementation predictable.

## The application-author experience

### A widget with no required properties

Nothing changes:

```java
Stack()
    .alignment(Alignment.CENTER)
    .fit(Fit.EXPAND);
```

`Stack()` directly returns `StackWidget` because all of its properties have valid defaults.

### A widget with one required property

```java
Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW);
```

After `Label()`, IDE completion shows only the valid `text(...)` overloads. After `.text(...)`, completion shows `LabelWidget`'s ordinary optional properties, including inherited properties such as `margin`, `padding`, and `width`.

This does not compile:

```java
Widget<?> label = Label();
```

The expression type is `Widgets.LabelNeedsText`, which is intentionally not a `Widget<?>`.

This also does not compile:

```java
Column().children(
    Label()
);
```

`children(...)` requires `Widget<?>...`, and an unfinished required stage is not a widget.

### A widget with multiple required properties

```java
Image()
    .texture(textureId)
    .size(64, 64)
    .fit(ImageFit.CONTAIN)
    .opacity(0.8f);
```

Construction reads as a protocol:

1. identify the texture;
2. define its logical size;
3. optionally control presentation.

Neither of these compiles:

```java
Image().size(64, 64); // texture is the only available first step

Image()
    .texture(textureId)
    .fit(ImageFit.CONTAIN); // fit is unavailable until size is supplied
```

The order makes the required contract visible through autocomplete without adding a separate builder vocabulary.

### Dynamic values remain first-class

All overloads belonging to one logical required property appear on the same stage:

```java
Label().text(Component.literal("Static"));

Label().text(() -> Component.literal("Count: " + counter));
```

Both calls complete the `text` stage. The second call proves at compile time that a `Value<Component>` was supplied, but runtime validation is still responsible for rejecting a supplier that resolves to `null` if null is forbidden.

## The widget-author experience

### Proposed annotation

Use a method annotation because the method is the source of the property's name, parameters, overloads, and return type:

```java
package com.obscure.blueprintui.ui.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface RequiredProperty
{
    int order();

    String name() default "";
}
```

`RetentionPolicy.CLASS` is intentional. It lets processors inspect required-property metadata inherited from a widget base class that was compiled in another module or artifact. `SOURCE` retention is enough only when every relevant declaration is processed from source in the same compilation.

The `name` defaults to the Java method name. It is needed only when differently named overloads represent the same logical step.

### One required property with overloads

`LabelWidget` would declare both `text` overloads at the same order:

```java
@RegisterWidget
public class LabelWidget extends Widget<LabelWidget>
{
    private Value<Component> text;

    @RequiredProperty(order = 10)
    public LabelWidget text(Component text)
    {
        this.text = Value.of(Objects.requireNonNull(text, "text"));
        return this;
    }

    @RequiredProperty(order = 10)
    public LabelWidget text(Value<Component> text)
    {
        this.text = Objects.requireNonNull(text, "text");
        return this;
    }

    public LabelWidget textColor(Color textColor)
    {
        this.textColor = Objects.requireNonNull(textColor, "textColor");
        return this;
    }
}
```

Methods with the same logical name and order are overloads of one required step. They generate one stage containing multiple methods.

Orders use gaps such as `10`, `20`, and `30`. The numeric values are sorted, not treated as array indexes. Gaps let a library author insert a new step later without renumbering every annotation and generated declaration.

### Multiple required properties

```java
@RegisterWidget
public class ImageWidget extends Widget<ImageWidget>
{
    @RequiredProperty(order = 10)
    public ImageWidget texture(Identifier texture)
    {
        this.texture = Objects.requireNonNull(texture, "texture");
        return this;
    }

    @RequiredProperty(order = 20)
    public ImageWidget size(int width, int height)
    {
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Image dimensions must be positive");
        }

        this.width = width;
        this.height = height;
        return this;
    }

    public ImageWidget fit(ImageFit fit)
    {
        this.fit = Objects.requireNonNull(fit, "fit");
        return this;
    }
}
```

The widget author has defined a stable construction grammar:

```text
Image := Image() texture size optional-property*
```

The annotation order is therefore part of the public DSL contract, just like the factory name and setter names.

### Why method annotations are preferable to a class string list

This alternative is shorter but brittle:

```java
@RegisterWidget(required = {"texture", "size"})
public class ImageWidget extends Widget<ImageWidget> { }
```

It encodes method references as strings, separates requiredness from the declaration, provides no natural place to group differently named overloads, and makes refactoring less safe.

Method annotations allow the processor to validate the actual executable signature and produce diagnostics on the relevant method.

## Generated code: one required property

Given the annotated `LabelWidget`, the processor can generate the following conceptual API inside `Widgets`:

```java
@Generated("com.obscure.blueprintui.processor.WidgetProcessor")
public final class Widgets
{
    private Widgets() { }

    /** Required step 1 of 1 for Label: supply text. */
    public interface LabelNeedsText
    {
        LabelWidget text(Component text);

        LabelWidget text(Value<Component> text);
    }

    private static final class LabelRequiredStages implements LabelNeedsText
    {
        private final LabelWidget widget = new LabelWidget();

        @Override
        public LabelWidget text(Component text)
        {
            return widget.text(text);
        }

        @Override
        public LabelWidget text(Value<Component> text)
        {
            return widget.text(text);
        }
    }

    public static LabelNeedsText Label()
    {
        return new LabelRequiredStages();
    }
}
```

The public interface is the compile-time contract. The private implementation owns the not-yet-complete widget and releases it only after the required transition.

The application never writes `new LabelRequiredStages()` and normally never names `LabelNeedsText`; those types exist to guide Java and the IDE.

## Generated code: multiple ordered properties

Given the annotated `ImageWidget`, the generated shape is:

```java
@Generated("com.obscure.blueprintui.processor.WidgetProcessor")
public final class Widgets
{
    private Widgets() { }

    /** Required step 1 of 2 for Image: supply texture. */
    public interface ImageNeedsTexture
    {
        ImageNeedsSize texture(Identifier texture);
    }

    /** Required step 2 of 2 for Image: supply size. */
    public interface ImageNeedsSize
    {
        ImageWidget size(int width, int height);
    }

    private static final class ImageRequiredStages
            implements ImageNeedsTexture, ImageNeedsSize
    {
        private final ImageWidget widget = new ImageWidget();

        @Override
        public ImageNeedsSize texture(Identifier texture)
        {
            widget.texture(texture);
            return this;
        }

        @Override
        public ImageWidget size(int width, int height)
        {
            return widget.size(width, height);
        }
    }

    public static ImageNeedsTexture Image()
    {
        return new ImageRequiredStages();
    }
}
```

One implementation object can implement all stages because the public static type controls which methods are visible at each point. The implementation retains one widget instance throughout the transitions.

The transition rule is mechanical:

```text
required step i returns stage i + 1
final required step returns the widget type
```

## Generated code: overloaded transitions

Suppose an image source can be supplied directly or dynamically:

```java
@RequiredProperty(order = 10, name = "texture")
public ImageWidget texture(Identifier texture) { /* ... */ }

@RequiredProperty(order = 10, name = "texture")
public ImageWidget dynamicTexture(Value<Identifier> texture) { /* ... */ }
```

The explicit shared name groups both methods into one stage while preserving their Java names:

```java
public interface ImageNeedsTexture
{
    ImageNeedsSize texture(Identifier texture);

    ImageNeedsSize dynamicTexture(Value<Identifier> texture);
}
```

If the Java method names are already the same, `name` is unnecessary.

Overloads increase the number of methods in a stage, not the number of stages.

## Why required-first ordering is a strength

### It creates guided autocomplete

At each point, completion contains only the valid next semantic operation. A user cannot get lost among dozens of styling and layout methods before providing the widget's identity or content.

```text
Label()             completion: text(...)
Label().text(...)   completion: textColor, drawShadow, margin, padding, width, ...
```

The type system becomes an interactive construction guide.

### It separates meaning from presentation

Required properties usually establish what the widget is:

- label text;
- image texture and logical size;
- text field model;
- list data source and row renderer;
- slider range and bound value.

Optional properties usually establish how it looks or behaves at the margins:

- color;
- spacing;
- alignment;
- decoration;
- sizing constraints.

A required-first protocol makes widget declarations read from semantic identity into presentation.

### It establishes one reviewable form

Without an order, the same widget may appear in many permutations:

```java
Image().size(64, 64).texture(textureId);
Image().texture(textureId).size(64, 64);
```

With an order, every call site has the same outline. That reduces stylistic churn and makes code review faster.

### It allows semantic dependencies

The required order can follow actual dependencies:

```text
List()
  -> .items(items)
  -> .rowRenderer(item -> ...)
  -> ListWidget<T>
```

The list's item type conceptually precedes the renderer. More advanced generated stages may eventually carry generic type information from one step to the next, although that should be a later feature.

### It prevents state explosion

Order-independent typestate needs to represent many subsets of completed properties. Canonical ordering represents only one path.

For four required properties:

```text
ordered stages:          4 public stage interfaces
all possible subsets:  16 states in the straightforward model
```

For ten required properties:

```text
ordered stages:            10 public stage interfaces
all possible subsets:   1,024 states in the straightforward model
```

Blueprint should embrace ordering precisely because it converts an exponential type-state problem into a linear protocol.

## How it scales

Let:

- `W` be the number of registered widget types;
- `R` be the total number of logical required property groups across all widgets;
- `O` be the total number of required setter overloads;
- `C` be the number of widget constructions in application code.

### Generated source size

The processor generates approximately:

- one factory method per widget: `O(W)`;
- one stage interface per required property group: `O(R)`;
- one transition method per required overload: `O(O)`;
- one private transition implementation per widget that has requirements: at most `O(W)`.

Total generated source is therefore:

```text
O(W + R + O)
```

It is not `O(2^R)` because Blueprint does not generate every order or every completed-property subset.

### Compilation cost

Processor discovery sorts each widget's required groups by order and emits each declaration once. A reasonable implementation is:

```text
O(M + R log R + O)
```

where `M` is the number of methods inspected. For normal widget APIs, this work is tiny compared with javac type attribution and Minecraft dependency compilation.

More important than raw speed, the generated types are simple interfaces and classes. They do not create deeply nested generic inference problems.

### Runtime allocations

For a widget with no required properties:

```text
1 widget allocation
```

For a widget with one or more required properties using the uniform implementation above:

```text
1 widget allocation + 1 short-lived required-stage wrapper
```

The same wrapper is reused through every required transition. The number of required properties does not increase runtime allocations.

For Minecraft screen construction, one short-lived allocation per staged widget is unlikely to matter. Screens are not normally rebuilding tens of thousands of widgets per frame. If profiling later proves otherwise, specialized single-stage implementations or generated package-local creation strategies can reduce the wrapper cost without changing the public API.

### Bytecode and artifact size

Each required property adds a small interface and transition method. Even a library with 100 widgets averaging three required steps would generate roughly 300 small stage interfaces, not millions of typestate combinations.

The more realistic constraint is API discoverability, not artifact size. A widget needing many required steps may be technically scalable but unpleasant to use.

### Human scaling

Recommended guidance:

| Required steps | Interpretation |
|---:|---|
| 0 | Fully defaultable widget |
| 1-3 | Ideal for ordered required stages |
| 4-5 | Acceptable when the order tells a clear story |
| 6+ | Reconsider the widget boundary or group related inputs into a semantic object |

This is not a processor limit. It is a usability heuristic.

For example, six flat requirements:

```java
Chart()
    .data(data)
    .xAxis(xAxis)
    .yAxis(yAxis)
    .xScale(xScale)
    .yScale(yScale)
    .renderer(renderer);
```

may be clearer when grouped:

```java
Chart()
    .data(data)
    .axes(new ChartAxes(xAxis, yAxis, xScale, yScale))
    .renderer(renderer);
```

The ordered-stage mechanism still scales; the API author uses semantic grouping to keep the protocol comprehensible.

## Processor data model

`WidgetProcessor` currently records a factory name, qualified widget type, and package. The proposed model adds ordered required groups:

```java
private record RecordedWidget(
        String methodName,
        String qualifiedType,
        String packageName,
        List<RequiredGroup> requiredGroups
) { }

private record RequiredGroup(
        int order,
        String logicalName,
        List<RequiredOverload> overloads
) { }

private record RequiredOverload(
        String methodName,
        List<ParameterModel> parameters,
        boolean varArgs
) { }
```

The real model also needs rendered generic types, thrown types if supported, source elements for diagnostics, and import collection.

### Discovery algorithm

For each `@RegisterWidget` type:

1. validate the widget as the processor already does;
2. inspect its eligible methods;
3. read `@RequiredProperty` annotation mirrors without a processor compile dependency on core;
4. determine each logical name;
5. group overloads by `(order, logicalName)`;
6. reject order collisions between different logical names;
7. sort groups by ascending order;
8. record complete method signatures after resolving generic types as members of the widget;
9. render either the current direct factory or the ordered stages.

Pseudocode:

```java
List<RequiredGroup> requiredGroups(TypeElement widget)
{
    Map<Integer, MutableRequiredGroup> groups = new TreeMap<>();

    for (ExecutableElement method : requiredMethods(widget))
    {
        RequiredMetadata metadata = requiredMetadata(method);
        String logicalName = metadata.name().isEmpty()
                ? method.getSimpleName().toString()
                : metadata.name();

        MutableRequiredGroup group = groups.computeIfAbsent(
                metadata.order(),
                ignored -> new MutableRequiredGroup(logicalName)
        );

        requireSameLogicalName(group, logicalName, method);
        group.add(overload(method));
    }

    return groups.values().stream().map(MutableRequiredGroup::freeze).toList();
}
```

### Generation algorithm

```java
if (widget.requiredGroups().isEmpty())
{
    renderDirectFactory(widget);
}
else
{
    renderStageInterfaces(widget);
    renderStageImplementation(widget);
    renderStagedFactory(widget);
}
```

For each stage method, the generated return type is selected from its position:

```java
String transitionReturnType(int index, RecordedWidget widget)
{
    if (index + 1 == widget.requiredGroups().size())
    {
        return widget.qualifiedType();
    }
    return stageName(widget, widget.requiredGroups().get(index + 1));
}
```

## Annotation and declaration validation

The processor should produce errors at the widget declaration when:

- `order` is negative or otherwise outside the documented range;
- two different logical properties use the same order;
- overloads of one logical property use different orders;
- a required method is not `public`;
- a required method is `static`;
- a required method has no parameters;
- its return type is not assignable to the registered widget type;
- its parameter or return types cannot be referenced from generated code;
- a method has checked exceptions, unless checked-exception propagation is explicitly supported;
- required methods produce duplicate erased signatures in one generated stage;
- generated stage names collide after normalization;
- inherited declarations conflict with declarations on the concrete widget;
- a required annotation appears on a method whose enclosing type is not a registered widget or supported widget base.

Example diagnostic:

```text
@RequiredProperty order 20 is used by both "size" and "texture" in ImageWidget.
Each required step must have a unique order; overloads must share one logical name.
```

These errors protect widget authors. Application authors then receive ordinary Java type errors when they omit or reorder required calls.

## Inheritance

Inheritance needs an explicit policy because widget properties can be declared on base classes.

### Recommended rule

Requiredness may be strengthened but not silently weakened:

- required properties declared by a base widget remain required in subclasses;
- an override inherits the base requirement even if it omits the annotation;
- an override may repeat the same metadata for clarity;
- a subclass may add required steps at unused order values;
- changing an inherited order is a processor error;
- making a required base property optional requires an explicit future escape annotation and should be rare.

The processor should inspect all relevant members, not only directly enclosed methods. It must de-duplicate overrides and resolve generic base signatures with `Types.asMemberOf(...)`.

Example:

```java
public abstract class DataWidget<T, W extends DataWidget<T, W>> extends Widget<W>
{
    @RequiredProperty(order = 10)
    public abstract W data(List<T> items);
}

@RegisterWidget
public final class UserListWidget extends DataWidget<User, UserListWidget>
{
    @RequiredProperty(order = 20)
    public UserListWidget rowRenderer(Function<User, Widget<?>> renderer)
    {
        /* ... */
        return this;
    }
}
```

Desired generated API:

```java
UserList()
    .data(users)
    .rowRenderer(user -> Label().text(user.displayName()));
```

Because required annotations may come from compiled base classes, `RetentionPolicy.CLASS` is important.

### Simpler first version

A first implementation can support required methods declared directly on the registered widget only and reject inherited required annotations with a clear diagnostic. That reduces initial processor complexity, but inheritance should be designed before the annotation becomes public so its eventual behavior is predictable.

## Generics

Generics are the hardest scaling edge, but the ordered model still provides a path.

### Concrete widget generics

For a non-generic registered widget inheriting a generic base, the processor can resolve concrete types:

```java
UserList().data(List<User> users);
```

This is manageable with `DeclaredType` and `Types.asMemberOf(...)`.

### A generic factory whose first stage infers a type

A future API might want:

```java
ListWidget<User> users = List()
        .items(userList)
        .rowRenderer(user -> Label().text(user.name()));
```

That requires a generic factory and stages carrying `T`:

```java
public interface ListNeedsItems<T>
{
    ListNeedsRenderer<T> items(List<T> items);
}

public interface ListNeedsRenderer<T>
{
    ListWidget<T> rowRenderer(Function<T, Widget<?>> renderer);
}
```

Java cannot infer `T` from a no-argument `List()` call until a later invocation in every context cleanly. A static generic factory may require a type witness in difficult cases:

```java
Widgets.<User>List().items(users).rowRenderer(...);
```

Recommendation: support concrete widget types first. Add generic registered widgets only with dedicated compilation fixtures and an API proven ergonomic in real screens.

## Optional properties during required construction

This proposal intentionally exposes optional properties only after all required stages are complete:

```java
Label()
    .text("Hello")
    .margin(Insets.from(4));
```

It does not support:

```java
Label()
    .margin(Insets.from(4))
    .text("Hello");
```

That constraint is valuable:

- the semantic contract comes first;
- stage interfaces stay tiny;
- inherited optional methods do not need to be replicated on every stage;
- no deferred option map or proxy setters are needed;
- IDE completion remains focused;
- generated code stays linear and readable.

If a property genuinely must be available before another required value, it is probably part of the required protocol and should receive an order. Optional presentation should remain after completion.

## Direct construction and the safety boundary

The generated API makes the normal `Widgets.Label()` path compile-time-safe. It cannot prevent this while constructors remain public:

```java
LabelWidget label = new LabelWidget();
```

There are three strategies.

### Strategy A: keep public constructors and validate at runtime

This is the easiest migration path and matches the current processor requirement for a public no-argument constructor.

```java
LabelWidget label = new LabelWidget();
WidgetValidator.validateTree(label); // reports missing text
```

The library documents generated factories as the safe public DSL and constructors as low-level APIs.

### Strategy B: restrict constructors and generate per-package companions

Package-private constructors would prevent arbitrary downstream construction, but the current aggregate `Widgets` class is generated in the common package of all registered widgets. It may not share each widget's package.

A stricter architecture could generate a companion beside each widget:

```text
com.example.widgets.LabelWidget
com.example.widgets.LabelWidgetBlueprintFactory  // generated in the same package
com.example.widgets.Widgets                      // delegates to the companion
```

This is a larger processor and packaging change. It should not be required for the first staged-factory implementation.

### Strategy C: accept generated factories as the compile-time-safe path

Java libraries commonly have a preferred safe API and lower-level escape hatches. Blueprint can accurately promise:

> Construction through generated `Widgets` factories enforces unconditional required properties at compile time.

It should not promise that no `LabelWidget` can ever exist incomplete unless constructors and reflection paths are also controlled.

### Recommendation

Start with Strategy A plus centralized runtime validation. Reconsider constructor visibility only after the generated API is stable.

## Runtime validation still belongs in the design

Compile-time stages prove that a method in the required protocol was called. They do not prove that its value is semantically valid.

```java
Label().text((Component) null); // transition occurred, value is invalid

Label().text(() -> null);       // supplier exists, resolved value is invalid
```

Each widget should retain enough state or generated metadata for validation before initialization or rendering:

```java
@Override
protected void validate(ValidationContext context)
{
    context.requireSet(textWasSet, "text");
    context.requireValue(text != null && text.get() != null, "text", "must resolve to a component");
}
```

Runtime validation also covers:

- direct constructors;
- reflection;
- old binaries during migration;
- conditional requirements;
- third-party factories;
- required values loaded from external data.

The compile-time and runtime layers report different mistakes and should coexist.

## Conditional required properties

Ordered stages are best for unconditional requirements. Conditional requirements should usually be modeled in one of two ways.

### Split semantic modes into different factories

```java
Button()
    .text("Close")
    .onPress(screen::close);

DecorativeButton()
    .text("Unavailable");
```

Separate factories make distinct contracts explicit.

### Validate the condition at runtime

```java
context.require(
        !interactive() || onPressWasSet,
        "onPress",
        "required for an interactive button"
);
```

Do not make the required-stage graph branch for ordinary boolean modes unless the resulting API is demonstrably clearer.

## Naming generated stages

Stage names should be deterministic, readable, and stable:

```text
LabelNeedsText
ImageNeedsTexture
ImageNeedsSize
ListNeedsItems
ListNeedsRowRenderer
```

Recommended normalization:

- start with the generated factory name;
- append `Needs`;
- convert the logical property name to UpperCamelCase;
- reject collisions rather than appending unstable numeric suffixes.

Generated Javadocs should describe the step and its position:

```java
/** Required step 2 of 3 for Image: supply logical size. */
public interface ImageNeedsSize { /* ... */ }
```

Although users normally do not name stage interfaces, they are public return types and therefore visible API. Their naming and binary compatibility should be treated deliberately.

## Source and binary compatibility

Changing the return type of an existing generated factory is an API change:

```java
// Before
public static LabelWidget Label();

// After
public static LabelNeedsText Label();
```

Normal complete chains recompile naturally:

```java
Label().text(Component.literal("Hello"));
```

Code that stores the incomplete result stops compiling, intentionally:

```java
LabelWidget label = Label();
```

Precompiled binaries should not be assumed compatible because JVM method descriptors include return types. Release notes should treat staged factory adoption and required-order changes as breaking changes.

Adding a new required property to an existing widget is also a source and binary compatibility event. Reordering existing required properties changes the public protocol and generated method descriptors. Therefore:

- required order is part of the stable API;
- append or insert requirements only in a deliberate release;
- use order gaps for source maintainability, not as a promise that insertion is non-breaking;
- do not reorder merely for aesthetics after publication.

## Interaction with the current `WidgetProcessor`

The current processor:

- discovers `@RegisterWidget` classes;
- requires a public no-argument constructor;
- derives factory names;
- rejects duplicates;
- computes a common generated package;
- emits the aggregate `Widgets` class;
- writes early because core and example sources import `Widgets` during the same compilation;
- reports widgets discovered in later rounds instead of silently omitting them.

Required-stage generation fits inside the existing `Widgets` rendering step. It does not require final-round generation and does not solve the existing late-discovery constraint.

The processor should read both annotation types:

```java
private static final String REGISTER_WIDGET =
        "com.obscure.blueprintui.ui.annotations.RegisterWidget";

private static final String REQUIRED_PROPERTY =
        "com.obscure.blueprintui.ui.annotations.RequiredProperty";

@Override
public Set<String> getSupportedAnnotationTypes()
{
    return Set.of(REGISTER_WIDGET, REQUIRED_PROPERTY);
}
```

As with `RegisterWidget`, the processor can read `RequiredProperty` through `AnnotationMirror` so the processor module does not need a direct compile dependency on the core annotation class.

Because the aggregate file is generated on the first non-empty round, every required method on a registered widget must be visible when that widget is recorded. That is true for ordinary source declarations. Widgets generated by another processor in later rounds remain subject to the current explicit late-discovery error.

## Error experience

### Missing the first required property

Source:

```java
Widget<?> label = Label();
```

Expected compiler shape:

```text
incompatible types: Widgets.LabelNeedsText cannot be converted to Widget<?>
```

### Attempting an optional property too early

Source:

```java
Label().textColor(Color.YELLOW);
```

Expected compiler shape:

```text
cannot find symbol: method textColor(Color)
location: interface Widgets.LabelNeedsText
```

IDE completion prevents most users from reaching this error because `textColor` is not offered at that stage.

### Skipping a middle requirement

Source:

```java
Image().texture(textureId).fit(ImageFit.CONTAIN);
```

Expected compiler shape:

```text
cannot find symbol: method fit(ImageFit)
location: interface Widgets.ImageNeedsSize
```

The stage name itself explains what is missing.

### Invalid widget-author declaration

Source:

```java
@RequiredProperty(order = 10)
private void texture(Identifier texture) { }
```

Processor diagnostic:

```text
@RequiredProperty method ImageWidget.texture must be public and return ImageWidget.
```

This should point at the annotated method and annotation mirror.

## Testing plan

### Processor model tests

Test discovery and grouping for:

- no requirements;
- one requirement;
- several ordered requirements;
- overloads with the same method name;
- explicitly grouped differently named methods;
- order gaps;
- duplicate orders;
- invalid signatures;
- inherited methods;
- generic parameter substitution;
- import and simple-name collisions.

### Generated source golden tests

Verify deterministic output for representative widgets:

```text
StackWidget       -> direct StackWidget factory
LabelWidget       -> LabelNeedsText
ImageWidget       -> ImageNeedsTexture -> ImageNeedsSize
Generic list      -> staged generic signatures, when supported
```

Generated output should remain factory-name sorted, compact, and stable across builds.

### Compile-pass fixtures

```java
Widget<?> label = Label().text(Component.literal("Hello"));

Widget<?> image = Image()
        .texture(textureId)
        .size(64, 64)
        .fit(ImageFit.CONTAIN);

Widget<?> root = Column().children(
        Label().text(Component.literal("Child"))
);
```

### Compile-fail fixtures

```java
Widget<?> label = Label();

Widget<?> label = Label().textColor(Color.YELLOW);

Widget<?> image = Image().size(64, 64).texture(textureId);

Widget<?> image = Image().texture(textureId).fit(ImageFit.CONTAIN);

Widget<?> root = Column().children(Label());
```

Compilation tests should assert the diagnostic contains the expected stage type or missing operation, not the entire compiler message, which may vary between JDK releases.

### Runtime tests

Verify that:

- each transition mutates the same widget instance;
- the final transition returns that instance;
- one wrapper is allocated per staged widget, not per stage;
- overloads transition to the same next stage;
- runtime validation rejects direct incomplete construction;
- dynamic required values are validated when resolved;
- optional properties work normally after completion.

### Repository verification boundary

When implemented, the relevant compile gate is expected to include:

```bash
./gradlew :processor:build :core:compileClientJava :example:compileClientJava
```

That would verify processor compilation, generated staged source, and both current consumers. Runtime and visual behavior would still require user validation in the Minecraft example screen.

## Suggested implementation sequence

### Phase 1: annotation and processor model

1. Add `RequiredProperty` with `CLASS` retention.
2. Add annotation-mirror parsing to `WidgetProcessor`.
3. Record and validate ordered logical property groups.
4. Add processor unit fixtures for declarations.

No factory output needs to change until the model is reliable.

### Phase 2: generated stages

1. Generate one stage interface per required group.
2. Generate one private implementation per staged widget.
3. Change required widgets' factory return types to their first stages.
4. Preserve direct factory output for widgets without requirements.
5. Add compile-pass and compile-fail fixtures.

### Phase 3: adopt the first widget

Mark `LabelWidget.text(...)` as required at order `10` and migrate all call sites to keep text first.

This is a good first proof because:

- the property is clearly necessary under the current implementation;
- it has constant and dynamic overloads;
- the desired call already reads naturally;
- there is only one required stage;
- omission currently leads to an accidental null failure.

### Phase 4: runtime backstop

Add aggregate widget-tree validation so direct construction and dynamic invalid values fail clearly before layout or rendering.

### Phase 5: multi-stage proof

Introduce or use a widget with two genuinely ordered requirements and verify:

- stage naming;
- transition generation;
- IDE completion;
- compile diagnostics;
- source and bytecode size;
- developer perception of the order.

Do not invent a second required property on `LabelWidget` merely to test the machinery. Use a widget whose semantics naturally demonstrate the protocol.

## Open design decisions

Before implementation, settle these points:

1. **Annotation name:** `@RequiredProperty`, `@Required`, or `@RequiredStep`.
2. **Order syntax:** explicit `order = 10` versus compact `@RequiredProperty(10)`.
3. **Overload grouping:** same method name automatically; explicit `name` for exceptions.
4. **Inherited requirements:** full support in version one or an explicit initial restriction.
5. **Checked exceptions:** reject them initially or reproduce `throws` on stage methods.
6. **Generic registered widgets:** defer or support from the first public release.
7. **Constructor boundary:** public plus runtime validation or stricter generated companions.
8. **Stage API stability:** whether generated nested interface names are documented public API.
9. **Runtime validation metadata:** handwritten widget validation or processor-generated presence tracking.

None of these decisions challenge the ordered-stage model itself. They define the first implementation boundary.

## Recommendation

Adopt ordered generated stages as Blueprint's compile-time construction protocol.

The recommended initial contract is:

```java
@RequiredProperty(order = 10)
public LabelWidget text(Component text) { /* ... */ }

@RequiredProperty(order = 10)
public LabelWidget text(Value<Component> text) { /* ... */ }
```

which generates:

```java
LabelNeedsText Label();
```

and enables:

```java
Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW);
```

Use explicit ascending orders, expose optional properties only after the required protocol is complete, and keep one stage implementation object per widget. This provides linear scaling, guided IDE completion, predictable generated code, and a consistent semantic-first declaration order.

Pair it with runtime tree validation rather than treating the generated API as the only safety layer. The result is compile-time enforcement on Blueprint's normal DSL path and clear runtime diagnostics everywhere else.
