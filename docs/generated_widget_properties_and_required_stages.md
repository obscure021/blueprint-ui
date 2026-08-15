# Unified Generated Widget Properties and Ordered Required Stages

_Date: August 15, 2026_

_Status: Authoritative combined design proposal; no implementation is included_

This document combines two connected ideas into one architecture:

1. hand-written widget classes contain rendering, measurement, input, and other behavior while generated base classes contain property plumbing;
2. required properties are exposed through generated construction stages, following the same order in which they are declared in the property specification, so incomplete widgets fail during Java compilation.

The two features should not be implemented as separate metadata systems. A single property specification should generate both.

```text
Widget property specification
          │
          ├── generated base class
          │     ├── fields
          │     ├── defaults
          │     ├── resolved getters
          │     ├── constant setters
          │     ├── dynamic Value<T> setters
          │     └── validation metadata
          │
          └── generated Widgets factory
                ├── ordered required stages
                ├── stage transitions
                └── direct factory for fully optional widgets
```

The desired end-user code remains compact:

```java
Label()
    .text(Component.literal("Hello"))
    .textColor(Color.YELLOW)
    .drawShadow(false);
```

Dynamic values use the same API:

```java
Label()
    .text(() -> Component.literal("Count: " + counter))
    .textColor(() -> counter < 0 ? Color.RED : Color.WHITE);
```

The generated types ensure that `.text(...)` occurs first. The generated base ensures that widget authors do not hand-write its field, getter, overloads, default handling, and validation plumbing.

## Core decision

Blueprint should adopt this division of responsibility:

| Layer | Responsibility |
|---|---|
| Property specification | Declares property names, types, dynamic capability, defaults, visibility, and required properties in their canonical source order |
| Generated widget base | Owns property state and exposes the fluent API |
| Hand-written widget | Owns rendering, measurement, layout, and input behavior |
| Generated `Widgets` | Owns construction order and compile-time completion |
| Runtime validator | Protects direct construction, conditional rules, and invalid dynamic results |

The property specification is the source of truth. Requiredness must not be redeclared on a hand-written setter because that setter is itself generated.

## Complete Label example

### Authored property specification

```java
package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.processor.annotations.Property;
import com.obscure.blueprintui.processor.annotations.RequiredProperty;
import com.obscure.blueprintui.processor.annotations.WidgetProperties;
import com.obscure.blueprintui.ui.state.Value;
import com.obscure.blueprintui.util.Color;
import net.minecraft.network.chat.Component;

@WidgetProperties
public interface LabelWidgetProperties
{
    @Property
    @RequiredProperty
    Value<Component> text();

    @Property
    Value<Color> textColor();

    static Color defaultTextColor()
    {
        return Color.BLACK;
    }

    @Property
    Value<Color> backgroundColor();

    static Color defaultBackgroundColor()
    {
        return Color.TRANSPARENT;
    }

    @Property
    Value<Boolean> drawShadow();

    static Boolean defaultDrawShadow()
    {
        return true;
    }
}
```

The naming convention derives:

```text
LabelWidgetProperties -> target LabelWidget
LabelWidgetProperties -> generated LabelWidgetBase
LabelWidget            -> factory Label()
```

No `LabelWidget.class` literal appears in the specification. That is intentional: the specification must be processable before `LabelWidget` can compile, because `LabelWidget` will extend the generated base.

### Generated base class

```java
package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.processor.annotations.GeneratedWidgetProperties;
import com.obscure.blueprintui.ui.core.ValidationContext;
import com.obscure.blueprintui.ui.core.Widget;
import com.obscure.blueprintui.ui.state.Value;
import com.obscure.blueprintui.util.Color;
import java.util.Objects;
import javax.annotation.processing.Generated;
import net.minecraft.network.chat.Component;

@Generated("com.obscure.blueprintui.processor.WidgetBaseGenerator")
@GeneratedWidgetProperties(LabelWidgetProperties.class)
public abstract class LabelWidgetBase extends Widget<LabelWidget>
{
    private Value<Component> text;
    private boolean textWasSet;

    private Value<Color> textColor = Value.of(
            LabelWidgetProperties.defaultTextColor()
    );

    private Value<Color> backgroundColor = Value.of(
            LabelWidgetProperties.defaultBackgroundColor()
    );

    private Value<Boolean> drawShadow = Value.of(
            LabelWidgetProperties.defaultDrawShadow()
    );

    protected LabelWidgetBase() { }

    protected final Component text()
    {
        return Objects.requireNonNull(text.get(), "Label.text resolved to null");
    }

    public final LabelWidget text(Component value)
    {
        this.text = Value.of(Objects.requireNonNull(value, "text"));
        this.textWasSet = true;
        return (LabelWidget) this;
    }

    public final LabelWidget text(Value<Component> value)
    {
        this.text = Objects.requireNonNull(value, "text");
        this.textWasSet = true;
        return (LabelWidget) this;
    }

    protected final Color textColor()
    {
        return Objects.requireNonNull(textColor.get(), "Label.textColor resolved to null");
    }

    public final LabelWidget textColor(Color value)
    {
        this.textColor = Value.of(Objects.requireNonNull(value, "textColor"));
        return (LabelWidget) this;
    }

    public final LabelWidget textColor(Value<Color> value)
    {
        this.textColor = Objects.requireNonNull(value, "textColor");
        return (LabelWidget) this;
    }

    protected final Color backgroundColor()
    {
        return Objects.requireNonNull(
                backgroundColor.get(),
                "Label.backgroundColor resolved to null"
        );
    }

    public final LabelWidget backgroundColor(Color value)
    {
        this.backgroundColor = Value.of(
                Objects.requireNonNull(value, "backgroundColor")
        );
        return (LabelWidget) this;
    }

    public final LabelWidget backgroundColor(Value<Color> value)
    {
        this.backgroundColor = Objects.requireNonNull(value, "backgroundColor");
        return (LabelWidget) this;
    }

    protected final boolean drawShadow()
    {
        return Objects.requireNonNull(drawShadow.get(), "Label.drawShadow resolved to null");
    }

    public final LabelWidget drawShadow(boolean value)
    {
        this.drawShadow = Value.of(value);
        return (LabelWidget) this;
    }

    public final LabelWidget drawShadow(Value<Boolean> value)
    {
        this.drawShadow = Objects.requireNonNull(value, "drawShadow");
        return (LabelWidget) this;
    }

    @Override
    protected void validateProperties(ValidationContext context)
    {
        super.validateProperties(context);
        context.requireSet(textWasSet, "text");
    }
}
```

This is representative generated output, not a demand that the generator use exactly this formatting.

### Hand-written behavior class

```java
package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.processor.annotations.RegisterWidget;
import com.obscure.blueprintui.ui.geometry.Size;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

@RegisterWidget
public final class LabelWidget extends LabelWidgetBase
{
    public LabelWidget() { }

    @Override
    public void render(
            @NotNull GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float delta
    )
    {
        graphics.fill(
                getBounds().getX(),
                getBounds().getY(),
                getBounds().getX() + getBounds().getWidth(),
                getBounds().getY() + getBounds().getHeight(),
                backgroundColor().asInt()
        );

        graphics.text(
                Minecraft.getInstance().font,
                text(),
                getContentX(),
                getContentY(),
                textColor().asInt(),
                drawShadow()
        );
    }

    @Override
    public Size measure()
    {
        return new Size(
                Minecraft.getInstance().font.width(text()),
                Minecraft.getInstance().font.lineHeight
        );
    }
}
```

The behavior class contains no property fields, defaults, getters, fluent setters, `Value<T>` overloads, or required-presence flags.

### Generated ordered factory

```java
package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.ui.state.Value;
import javax.annotation.processing.Generated;
import net.minecraft.network.chat.Component;

@Generated("com.obscure.blueprintui.processor.WidgetProcessor")
public final class Widgets
{
    private Widgets() { }

    /** Required step 1 of 1 for Label: supply text. */
    public interface LabelNeedsText
    {
        LabelWidget text(Component value);

        LabelWidget text(Value<Component> value);
    }

    private static final class LabelRequiredStages implements LabelNeedsText
    {
        private final LabelWidget widget = new LabelWidget();

        @Override
        public LabelWidget text(Component value)
        {
            return widget.text(value);
        }

        @Override
        public LabelWidget text(Value<Component> value)
        {
            return widget.text(value);
        }
    }

    public static LabelNeedsText Label()
    {
        return new LabelRequiredStages();
    }
}
```

Both generated outputs came from `LabelWidgetProperties`. The base generator used all properties. The factory generator used the subset carrying `@RequiredProperty`, preserving the order in which those methods appear in the specification.

## Annotation API

All annotation definitions and all processing/generation implementation belong to `projects/processor`:

```text
projects/processor/src/main/java/com/obscure/blueprintui/processor/
├── annotations/
│   ├── RegisterWidget.java
│   ├── WidgetProperties.java
│   ├── Property.java
│   ├── RequiredProperty.java
│   └── GeneratedWidgetProperties.java
├── WidgetSpecProcessor.java
├── WidgetBaseGenerator.java
├── WidgetProcessor.java
├── model/
└── generation/
```

Core consumes the processor artifact in two roles:

```groovy
clientCompileOnly project(":processor")
clientAnnotationProcessor project(":processor")
```

The annotations are compile-time authoring APIs; they do not belong in Blueprint's runtime core. The processor must continue recognizing framework types such as `Widget` and `Value` by qualified name or compiler type mirrors so `:processor` does not gain a dependency cycle back to `:core`.

### `@WidgetProperties`

```java
package com.obscure.blueprintui.processor.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface WidgetProperties
{
    String widgetName() default "";

    String baseName() default "";
}
```

The default convention removes the `Properties` suffix:

```text
LabelWidgetProperties -> LabelWidget -> LabelWidgetBase
```

Explicit names exist for exceptional cases:

```java
@WidgetProperties(
        widgetName = "RichTextWidget",
        baseName = "GeneratedRichTextBase"
)
public interface RichTextProperties { }
```

The annotation is source-retained because `WidgetSpecProcessor`, hosted in `projects/processor`, reads the specification while `compileWidgetSpecsJava` is compiling it and writes a versioned descriptor. Neither the base generator nor the game runtime needs reflective access to the annotation.

### `@Property`

```java
package com.obscure.blueprintui.processor.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.METHOD)
public @interface Property
{
    GetterVisibility getter() default GetterVisibility.PROTECTED;

    boolean nullable() default false;
}
```

Each property method must:

- be an abstract, zero-argument instance method;
- return a non-void property type;
- have a unique logical name after inheritance is resolved;
- be either required or have an explicit default provider;
- use `Value<T>` only with exactly one concrete type argument.

`GetterVisibility` can initially contain `PROTECTED` and `PUBLIC`. Protected-by-default keeps the public application API setter-oriented while behavior classes retain resolved getters.

### `@RequiredProperty`

```java
package com.obscure.blueprintui.processor.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.METHOD)
public @interface RequiredProperty
{
}
```

A required property:

- must not have a default provider;
- receives a generated presence flag and runtime validation entry;
- contributes one stage to the generated factory at the same position in which the property is declared in the specification;
- uses all generated setter overloads as transitions from that stage.

There is no numeric order attribute. For this specification:

```java
@Property
@RequiredProperty
Identifier texture();

@Property
@RequiredProperty
Size size();
```

the generated protocol is always `texture -> size`. Moving the methods changes the protocol. Inserting or reordering a published required property remains an API compatibility change.

`WidgetSpecProcessor` records property methods in their source declaration sequence. It then filters that sequence to the methods marked `@RequiredProperty`; optional properties and static default providers do not create stages.

```java
@Property
@RequiredProperty
Identifier texture();       // required stage 1

@Property
ImageFit fit();             // optional; no stage

static ImageFit defaultFit() { return ImageFit.LOOSE; }

@Property
@RequiredProperty
Size size();                // required stage 2
```

Even though `fit` appears between them, the required protocol is `texture -> size`; `fit` becomes available after `size` completes the widget.

The first implementation should reject inherited property specifications. When inheritance is added, each specification descriptor will retain its own declaration sequence and define the deterministic merge rule as parent required properties first, followed by child required properties in child source order. It must not rely on `Elements.getAllMembers()` or reflection ordering to invent a mixed order.

### Generated-base metadata

```java
package com.obscure.blueprintui.processor.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface GeneratedWidgetProperties
{
    Class<?> value();
}
```

The generated base is annotated with its specification type. During normal widget compilation, `WidgetProcessor` follows the registered widget's superclass, finds this metadata, loads the specification model, and generates the appropriate factory stages.

This avoids repeating the specification on `@RegisterWidget`.

## Type-safe defaults

The original property-base proposal used raw Java expressions stored in annotations:

```java
@Property(defaultValue = "Color.BLACK")
Color textColor();
```

That is convenient but not type-safe at the declaration. Renames and invalid expressions fail later in generated source, often pointing at a generated file.

The unified design instead uses a static default-provider convention:

```java
@Property
Value<Color> textColor();

static Color defaultTextColor()
{
    return Color.BLACK;
}
```

The generator derives `defaultTextColor` from `textColor`, verifies that it:

- is static;
- takes no arguments;
- returns the exposed property type, `Color`;
- is accessible from the generated base.

The method body is compiled normally. The generator does not copy or parse it. Generated code calls it:

```java
private Value<Color> textColor = Value.of(
        LabelWidgetProperties.defaultTextColor()
);
```

This provides type-checked object defaults without a different annotation member for every primitive and reference type.

### Default rules

| Declaration | Meaning |
|---|---|
| `@RequiredProperty` present | Required; no default provider allowed |
| Matching `defaultX()` exists | Optional and defaulted |
| Neither exists | Processor error |
| Both exist | Processor error |
| `nullable = true` | Provider may explicitly return null |

Requiring every optional property to declare a provider avoids accidental Java zero defaults such as `null`, `0`, or `false` being mistaken for intentional API decisions.

## Dynamic `Value<T>` properties

`Value<T>` in the specification means that the property supports both constant and dynamic assignment.

```java
@Property
Value<Color> textColor();
```

The generated storage is:

```java
private Value<Color> textColor;
```

The generated resolved getter is:

```java
protected final Color textColor()
{
    return textColor.get();
}
```

The generated setters are:

```java
public final LabelWidget textColor(Color value)
{
    this.textColor = Value.of(value);
    return (LabelWidget) this;
}

public final LabelWidget textColor(Value<Color> value)
{
    this.textColor = value;
    return (LabelWidget) this;
}
```

Application authors see a normal property API:

```java
.textColor(Color.WHITE)
```

and opt into dynamic behavior with a lambda:

```java
.textColor(() -> player.isHurt() ? Color.RED : Color.WHITE)
```

The behavior class always reads:

```java
textColor()
```

It does not care whether the current value is constant or dynamic.

### Static-only properties

A property declared as `T` rather than `Value<T>` receives one setter and stores `T` directly:

```java
@Property
ImageFit fit();

static ImageFit defaultFit()
{
    return ImageFit.LOOSE;
}
```

Generated:

```java
private ImageFit fit = ImageWidgetProperties.defaultFit();

protected final ImageFit fit()
{
    return fit;
}

public final ImageWidget fit(ImageFit value)
{
    this.fit = Objects.requireNonNull(value, "fit");
    return (ImageWidget) this;
}
```

The specification therefore decides which properties are dynamic. Blueprint should favor `Value<T>` for presentation or state that may reasonably change while a retained widget is mounted, but it should not make every structural value dynamic automatically.

### Boxing

`Value<Boolean>` and `Value<Integer>` involve boxing. For normal Minecraft GUI sizes, clarity is more valuable than primitive specialization. Introduce `BooleanValue`, `IntValue`, or similar types only after profiling demonstrates a meaningful cost.

## Ordered required stages generated from property specifications

The order of required property declarations is the widget grammar, not incidental formatting.

```java
@WidgetProperties
public interface ImageWidgetProperties
{
    @Property
    @RequiredProperty
    Identifier texture();

    @Property
    @RequiredProperty
    Size size();

    @Property
    ImageFit fit();

    static ImageFit defaultFit()
    {
        return ImageFit.LOOSE;
    }
}
```

Generated construction protocol:

```java
public interface ImageNeedsTexture
{
    ImageNeedsSize texture(Identifier value);
}

public interface ImageNeedsSize
{
    ImageWidget size(Size value);
}
```

Application code:

```java
Image()
    .texture(textureId)
    .size(new Size(64, 64))
    .fit(ImageFit.CONTAIN);
```

The canonical source order provides:

- focused completion at every step;
- semantic-first declarations;
- one consistent form in every screen;
- a natural place for dependencies between properties;
- simple compiler diagnostics naming the missing stage;
- linear generated state rather than every possible property subset.

Optional properties become visible only after the last required stage. This is intentional. It avoids copying every inherited optional setter onto every incomplete stage and keeps the construction protocol legible.

## Setter overloads and semantic values

Getter-shaped property specifications naturally model one logical value. Prefer semantic value types for related data:

```java
@Property
@RequiredProperty
Size size();
```

rather than treating width and height as unrelated properties.

The first implementation deliberately uses the semantic value directly:

```java
.size(new Size(64, 64))
```

This is Option A and is now the committed initial direction. It keeps one specification method equal to one logical property, requires no separate overload metadata, and lets the required-stage generator copy the property contract mechanically.

### Deferred follow-up: generated conversion methods

After the base system is stable, adopt Option C for ergonomic conversion overloads such as `.size(64, 64)`. The specification could declare a static converter:

```java
@PropertyConversion("size")
static Size size(int width, int height)
{
    return new Size(width, height);
}
```

The base generator would add `size(int, int)`, and the stage generator would expose it as another transition overload at the same required stage. Hand-written convenience setters are not part of the initial plan because they would split the contract between the specification and behavior class.

## Event handlers are properties

Events do not need a separate generation system.

```java
@WidgetProperties
public interface ButtonWidgetProperties
{
    @Property
    @RequiredProperty
    Value<Component> text();

    @Property
    Runnable onPress();

    static Runnable defaultOnPress()
    {
        return () -> { };
    }

    @Property
    Value<Boolean> enabled();

    static Boolean defaultEnabled()
    {
        return true;
    }
}
```

Generated base:

```java
protected final Runnable onPress()
{
    return onPress;
}

public final ButtonWidget onPress(Runnable value)
{
    this.onPress = Objects.requireNonNull(value, "onPress");
    return (ButtonWidget) this;
}
```

Hand-written behavior:

```java
@Override
public boolean mouseClicked(MouseButtonEvent event)
{
    if (!enabled() || event.button() != 0 || !contains(event.x(), event.y()))
    {
        return false;
    }

    onPress().run();
    return true;
}
```

Whether `onPress` is required is a product decision. If no-op buttons are legitimate, the default provider makes it optional. If every button must perform an action, annotate it as the next required step and remove the provider.

## Universal, shared, and widget-specific properties

Not every property should move into a generated leaf base.

### Universal widget properties stay hand-written

Properties shared by nearly every widget should remain in `Widget<T>`:

- margin and padding;
- width, height, and min/max constraints;
- grow;
- future visibility, identity, and accessibility properties.

This avoids repeating specifications and preserves the current CRTP fluent return type.

### Shared behavioral families need deliberate design

`ContainerWidget`, future `TextualWidget`, or other generic abstract families may eventually benefit from shared specifications. Generated generic bases and inherited specifications are substantially harder than concrete leaf widgets.

The first implementation should generate properties for concrete widgets such as:

- `LabelWidget`;
- `ButtonWidget`;
- a future `ImageWidget`;
- future input widgets after their behavior stabilizes.

Keep existing shared properties hand-written until the generator supports generic inheritance with dedicated compilation tests.

### Specification inheritance

A later version may allow:

```java
public interface TextProperties
{
    @Property
    @RequiredProperty
    Value<Component> text();

    @Property
    Value<Color> textColor();

    static Color defaultTextColor()
    {
        return Color.BLACK;
    }
}

@WidgetProperties
public interface LabelWidgetProperties extends TextProperties
{
    @Property
    Value<Boolean> drawShadow();

    static Boolean defaultDrawShadow()
    {
        return true;
    }
}
```

The model builder would inspect all inherited specification methods, de-duplicate overrides, and forbid silently weakening a required property. This should be a second-stage feature, not part of the smallest viable generator.

## Why ordinary same-compilation annotation processing is insufficient

The desired behavior source contains:

```java
public final class LabelWidget extends LabelWidgetBase
```

If `LabelWidgetBase` does not exist when javac begins attributing `LabelWidget`, a standard annotation processor cannot be relied on to generate the missing superclass later in the same compilation.

This repository already has a related constraint: `Widgets` is imported by sources in the same compilation, so deferring it until `processingOver()` causes `cannot find symbol`. Generated supertypes are an even stronger dependency because javac needs the superclass to understand the widget declaration itself.

Therefore the unified architecture requires two distinct generation moments:

```text
Phase A: before client compilation
  compile/read property specifications
  generate *WidgetBase.java sources

Phase B: during client compilation
  compile generated bases + hand-written widgets
  annotation processor generates Widgets.java early
```

Do not attempt to generate `LabelWidgetBase` for the first time from the `LabelWidget` compilation round.

## Recommended build architecture

### Source layout

```text
projects/processor/
└── src/main/java/
    └── com/obscure/blueprintui/processor/
        ├── annotations/
        ├── WidgetSpecProcessor.java
        ├── WidgetBaseGenerator.java
        ├── WidgetProcessor.java
        ├── model/
        └── generation/

projects/core/
├── src/main/java/
│   └── ...
│       ├── state/Value.java
│       └── util/Color.java
├── src/widgetSpecs/java/
│   └── .../widgets/
│       ├── LabelWidgetProperties.java
│       └── ButtonWidgetProperties.java
└── src/client/java/
    └── .../widgets/
        ├── LabelWidget.java
        └── ButtonWidget.java
```

All annotations, annotation processors, descriptor readers/writers, models, and Java generators live in `projects/processor`. Core receives that artifact as `compileOnly` and `annotationProcessor` tooling. It does not contain annotation-processing implementation.

`Value` and `Color` are platform-independent and can live in a core source set compiled before widget specifications. Minecraft's `Component` is available from the project compile classpath.

The specification output must be packaged because generated bases call its static default providers.

### Build pipeline

```text
compile main/API classes
        ↓
compile widget specification interfaces with WidgetSpecProcessor
        ↓
emit ordered *.bpwidget descriptors
        ↓
run WidgetBaseGenerator over descriptors
        ↓
build/generated/sources/widgetBases/java/client
        ↓
compile client sources + generated bases
        ↓
WidgetProcessor generates Widgets.java early
        ↓
compile screens that statically import Widgets
```

`WidgetSpecProcessor` reads property methods through `TypeElement.getEnclosedElements()` while their source declaration order is available. It writes a versioned descriptor containing the normalized property sequence, types, defaults, required markers, and diagnostics metadata. This avoids relying on `Class.getDeclaredMethods()`, whose order is not a Java API guarantee.

The robust base-generation implementation is a small command-line generator in the processor artifact. It consumes those descriptors rather than rediscovering annotations through reflection:

```java
public final class WidgetBaseGenerator
{
    public static void main(String[] args)
    {
        GeneratorOptions options = GeneratorOptions.parse(args);
        List<WidgetDescriptor> descriptors = WidgetDescriptorReader.read(
                options.descriptorDirectories()
        );

        for (WidgetDescriptor descriptor : descriptors)
        {
            WidgetModel model = WidgetModel.from(descriptor);
            WidgetBaseWriter.write(model, options.outputDirectory());
        }
    }
}
```

The descriptor preserves source order explicitly. The generator emits source only; normal client compilation remains the authority for whether the generated Java is valid against widget/core APIs.

### Conceptual Gradle wiring

```groovy
def generatedWidgetBases = layout.buildDirectory.dir(
        "generated/sources/widgetBases/java/client"
)

sourceSets {
    widgetSpecs {
        java.srcDir("src/widgetSpecs/java")
        compileClasspath += sourceSets.main.output
    }

    client {
        java.srcDir(generatedWidgetBases)
        compileClasspath += sourceSets.widgetSpecs.output
    }
}

dependencies {
    widgetSpecsCompileOnly project(":processor")
    widgetSpecsAnnotationProcessor project(":processor")
    clientCompileOnly project(":processor")
    clientAnnotationProcessor project(":processor")
}

tasks.register("generateWidgetBases", JavaExec) {
    dependsOn(tasks.named("compileWidgetSpecsJava"))
    dependsOn(project(":processor").tasks.named("classes"))

    mainClass = "com.obscure.blueprintui.processor.WidgetBaseGenerator"
    classpath = project(":processor").sourceSets.main.runtimeClasspath

    args(
            "--descriptors", sourceSets.widgetSpecs.output.classesDirs.asPath,
            "--output", generatedWidgetBases.get().asFile.absolutePath
    )

    inputs.files(sourceSets.widgetSpecs.output)
    outputs.dir(generatedWidgetBases)
}

tasks.named("compileClientJava") {
    dependsOn(tasks.named("generateWidgetBases"))
}

tasks.named("jar") {
    from(sourceSets.widgetSpecs.output)
}
```

This is architectural Gradle pseudocode, not verified Loom configuration. Before implementation, prove the source-set classpaths, annotation-processor paths, generated-descriptor location, generated-source registration, incremental inputs/outputs, sources JAR contents, and published artifact contents in a small spike.

### Why not raw source expressions or AST transformation

The recommended pipeline avoids:

- parsing arbitrary default expressions from annotation strings;
- relying on internal `com.sun.tools.javac.*` APIs;
- modifying widget ASTs like Lombok;
- checking generated bases into the authored source tree;
- hoping a missing superclass becomes available in a later processing round.

It adds a build phase, but that phase is explicit, deterministic, cacheable, and compatible with ordinary Java source afterward.

## One processor artifact, three coordinated stages

The repository keeps every annotation-processing and code-generation concern in `projects/processor`:

```text
blueprintui-processor.jar
├── compile-time annotation definitions
├── WidgetSpecProcessor annotation processor
├── WidgetBaseGenerator command-line generator
└── WidgetProcessor annotation processor
```

Internally, both should reuse the same immutable models and render helpers:

```text
model/
├── WidgetModel
├── PropertyModel
├── RequiredStageModel
└── TypeModel

generation/
├── WidgetBaseWriter
└── WidgetsFactoryWriter
```

The inputs differ:

- `WidgetSpecProcessor` reads property specification `TypeElement`s in declaration order and writes descriptors;
- `WidgetBaseGenerator` reads those ordered descriptors before client compilation;
- `WidgetProcessor` reads registered widget `TypeElement`s plus the same descriptors during client compilation.

Both normalize into the same conceptual property model:

```java
public record PropertyModel(
        String name,
        TypeModel storageType,
        TypeModel exposedType,
        boolean dynamic,
        boolean nullable,
        GetterVisibility getterVisibility,
        DefaultProvider defaultProvider,
        boolean required,
        int declarationIndex
) { }
```

Generators should consume models rather than compiler elements or descriptor records directly. This makes validation and golden-source testing far easier.

## JavaPoet generation policy

All generated Java source should be emitted through JavaPoet. The processor module should add:

```groovy
dependencies {
    implementation "com.squareup:javapoet:1.13.0"
}
```

`WidgetBaseWriter` and `WidgetsFactoryWriter` should build `TypeSpec`, `MethodSpec`, `FieldSpec`, `CodeBlock`, and `JavaFile` models. They should not concatenate Java source strings.

```java
TypeSpec stage = TypeSpec.interfaceBuilder("LabelNeedsText")
        .addModifiers(Modifier.PUBLIC)
        .addJavadoc("Required property for Label: text.\n")
        .addMethod(MethodSpec.methodBuilder("text")
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .returns(labelWidget)
                .addParameter(component, "value")
                .build())
        .build();

JavaFile.builder(widgetsPackage, widgetsType)
        .skipJavaLangImports(true)
        .indent("    ")
        .build()
        .writeTo(filer);
```

JavaPoet provides structured types, imports, annotations, generic signatures, and escaping. Small non-Java descriptors may use a deterministic versioned serializer; the ban on raw string manipulation applies specifically to Java source generation.

The initial implementation should pin `com.squareup:javapoet:1.13.0`, the current published Square artifact, rather than using an unversioned or dynamic dependency. If annotation-processor dependency isolation becomes a problem for downstream builds, the processor artifact can shade JavaPoet later without changing generated APIs.

## Runtime validation

Ordered stages prove that the normal generated factory path called every unconditional required setter. Runtime validation still covers cases the type system does not.

### Direct construction

The current processor requires public no-argument constructors, so this remains possible:

```java
LabelWidget label = new LabelWidget();
```

The generated base's `textWasSet` flag allows tree validation to report:

```text
root > Column[0] > Label: required property "text" was not supplied
```

### Dynamic invalid values

This passes the required stage but can later resolve to null:

```java
Label().text(() -> null);
```

Presence and resolved-value errors are different:

```text
missing: the required setter was never called
invalid: the setter was called but its current value violates the property contract
```

Dynamic values can change after initial tree validation, so generated resolved getters should preserve a clear failure rather than leaking a `NullPointerException`. A future frame-level validator or `Value<T>` contract can make this more structured.

### Conditional requirements

Do not put conditional state graphs into the basic ordered-stage generator. Use runtime validation or separate widget modes:

```java
context.require(
        !interactive() || onPressWasSet,
        "onPress",
        "required when interactive is true"
);
```

If two modes have meaningfully different contracts, separate factories or widget types are clearer.

## Inheritance and fluent typing

Generated leaf bases preserve the current CRTP shape:

```java
public abstract class LabelWidgetBase extends Widget<LabelWidget>
```

Therefore inherited methods continue returning `LabelWidget`:

```java
Label()
    .text(Component.literal("Hello"))
    .width(100)
    .margin(Insets.from(4))
    .textColor(Color.WHITE);
```

The generated property setters also return `LabelWidget`, not `LabelWidgetBase`.

The cast:

```java
return (LabelWidget) this;
```

is valid because the generated base is specifically bound to its concrete behavior class. The generator should also validate at client compilation that the registered target actually extends the expected generated base.

## Processor and generator validation

### Specification errors

The base generator should reject:

- a specification that is not an interface;
- an invalid or ambiguous target/base name;
- `@Property` on a static, parameterized, or void method;
- raw `Value` or `Value` with the wrong number of type arguments;
- duplicate property names after inheritance;
- a required property whose declaration position cannot be represented deterministically;
- a required property that also declares a default provider;
- an optional property without a default provider;
- a default provider with parameters;
- a default provider returning the wrong exposed type;
- a nullable primitive property;
- unsupported generic, wildcard, or inaccessible property types;
- generated member name collisions;
- an inherited property that weakens requiredness or ambiguously changes its canonical position.

### Widget compilation errors

`WidgetProcessor` should reject:

- a registered widget that does not extend its expected generated base;
- a generated-base annotation referencing a missing specification;
- a required-stage signature that cannot call the generated setter;
- a factory/stage name collision;
- a registered widget with no accessible construction path;
- late widget discovery after `Widgets` was emitted;
- a specification model mismatch between the generated base and factory phase.

### Model fingerprint

To prevent stale generated bases from disagreeing with the factory processor, the generated base should carry a schema fingerprint:

```java
@GeneratedWidgetProperties(
        value = LabelWidgetProperties.class,
        fingerprint = "sha256:..."
)
```

The fingerprint covers normalized property names, types, defaults, dynamic flags, required markers, and declaration sequence. `WidgetProcessor` recomputes it from the compiled specification descriptor and fails with an actionable message if the base is stale.

```text
Generated LabelWidgetBase is stale for LabelWidgetProperties.
Run generateWidgetBases before compiling client sources.
```

This materially improves incremental-build safety.

## Scaling

Let:

- `W` be the number of widget specifications;
- `P` be the total number of properties;
- `D` be the number of dynamic `Value<T>` properties;
- `R` be the number of required properties;
- `C` be the number of staged widget constructions.

### Generated source

Each property produces approximately:

- one field;
- one resolved getter;
- one constant setter;
- one additional setter when dynamic;
- one presence flag and validation entry when required.

Each required property produces:

- one stage interface;
- one transition method per generated setter overload.

Each staged widget produces:

- one private transition implementation;
- one factory returning its first stage.

Total generated source grows approximately as:

```text
O(W + P + D + R)
```

It is not exponential because declaration order defines one canonical path.

### Runtime allocations

A fully optional widget uses one widget allocation.

A staged widget uses:

```text
1 widget + 1 short-lived required-stage wrapper
```

The same wrapper implements every required stage. Increasing a widget from one to five required properties does not add wrapper allocations.

Constant assignment to a dynamic property creates a `Value.of(...)` wrapper. Dynamic assignment stores the caller's `Value<T>`. These costs are reasonable for normal screen construction and should be optimized only after measurement.

### Human scale

| Required steps | Guidance |
|---:|---|
| 0 | Fully defaultable widget |
| 1-3 | Ideal ordered protocol |
| 4-5 | Fine when the order tells a coherent story |
| 6+ | Group related values or reconsider the widget boundary |

This is a readability guideline, not a generator limitation.

### Build scale

Property specifications are compiled once, and base generation is cacheable by specification outputs plus generator version. Client compilation then consumes stable generated sources. The extra build phase has a fixed setup cost and linear work per specification.

For external consumers, generated bases and compiled specification classes ship in the Blueprint artifact. Consumers using built-in widgets do not rerun base generation. Only authors registering their own generated-property widgets need the codegen task or a Blueprint Gradle plugin that wires it automatically.

## Third-party widget author experience

The end-state should be provided through a small Gradle plugin so external widget authors do not reproduce internal task wiring:

```groovy
plugins {
    id "com.obscure.blueprintui.widget-codegen"
}
```

The plugin should:

- create or configure the widget-spec source set;
- place Blueprint annotations and property types on its classpath;
- run the base generator incrementally;
- add generated bases to the client source set;
- configure `WidgetProcessor` for registered factory generation;
- include spec classes and generated classes in the resulting artifact;
- expose generated sources to IDE import and sources JAR tasks.

Until that plugin exists, automatic property generation should be considered an internal/experimental authoring feature rather than a polished third-party API.

## Compatibility

### Source compatibility

Moving properties from `LabelWidget` into `LabelWidgetBase` can preserve normal calls because the inherited method signatures remain the same:

```java
LabelWidget label = new LabelWidget().text(...).textColor(...);
```

Changing `Widgets.Label()` from returning `LabelWidget` to returning `LabelNeedsText` intentionally breaks code that stores an incomplete widget:

```java
LabelWidget label = Label();
```

Complete chains normally recompile unchanged.

### Binary compatibility

Moving a declared method from a subclass to a superclass can break already compiled invocation owners even if source recompilation succeeds. Changing a factory return type also changes its JVM descriptor. This combined migration must be treated as a binary-breaking release.

Adding, removing, or reordering required properties after publication also changes generated stage descriptors and is an API change.

### Generated type stability

Generated bases are named supertypes and generated stages are public return types. Even when users rarely name them, they participate in source and binary APIs. Naming and required declaration order must be deterministic and versioned deliberately.

## Testing strategy

### Model tests

Test normalized models independently from rendering:

- required versus defaulted properties;
- `Value<T>` storage and exposed types;
- static versus dynamic properties;
- provider discovery and return validation;
- required declaration ordering;
- inherited specifications;
- nullability;
- naming and collisions;
- schema fingerprints.

### Generated-base golden tests

Verify exact deterministic output for:

- a static optional property;
- a dynamic optional property;
- a static required property;
- a dynamic required property;
- primitive and reference types;
- getter visibility;
- events represented as properties;
- invalid and nullable values.

### Factory golden tests

Verify:

- direct factories for zero-required widgets;
- one required stage with overloads;
- multiple ordered required stages;
- factory and stage sorting;
- short type names/import collision handling;
- stale schema detection;
- existing late-round discovery failure.

### Compile-pass tests

```java
Widget<?> label = Label().text(Component.literal("Hello"));

Widget<?> dynamic = Label().text(
        () -> Component.literal("Count: " + counter)
);

Widget<?> image = Image()
        .texture(textureId)
        .size(new Size(64, 64))
        .fit(ImageFit.CONTAIN);
```

### Compile-fail tests

```java
Widget<?> label = Label();

Widget<?> label = Label().textColor(Color.YELLOW);

Widget<?> image = Image().size(new Size(64, 64));

Widget<?> image = Image()
        .texture(textureId)
        .fit(ImageFit.CONTAIN);
```

### Clean-build tests

The most important architectural test starts without generated output:

```text
delete build directories
run the normal supported build command
verify bases generate before client compilation
verify Widgets generates during client compilation
verify core and example compile
verify sources JAR contains useful authored and generated sources
verify published artifact contains specs and generated bases
```

Incremental tests must then change:

- an optional default;
- a property type;
- a dynamic flag through `Value<T>`;
- the position of a required property declaration;
- a specification name;
- the generator version.

Each change should invalidate exactly the required tasks and never leave stale, mismatched generated output.

## Migration plan

### Phase 0: prove the build architecture

Before changing widget APIs, create one disposable specification and generated base that is not used by production widgets. Verify:

- clean checkout generation;
- Gradle task ordering;
- Loom client source-set compatibility;
- IDE import and generated-source visibility;
- incremental regeneration;
- Maven publication and example consumption;
- sources JAR contents.

This phase decides whether the source-set plus CLI generator architecture is viable in the actual repository.

### Phase 1: introduce schemas without changing factories

Add:

- `@WidgetProperties`;
- `@Property`;
- `@RequiredProperty`;
- `@GeneratedWidgetProperties`;
- specification model and validation;
- base generator;
- schema fingerprinting.

Generate a base for `LabelWidget`, but preserve the existing `Widgets.Label()` return type temporarily. Move Label property plumbing into the base and confirm its source API remains equivalent.

### Phase 2: runtime validation

Generate required presence tracking and add centralized aggregate tree validation. Direct incomplete construction should fail before `init()`, measurement, or rendering.

This creates a safe fallback before changing the generated factory type.

### Phase 3: ordered factory stages

Teach `WidgetProcessor` to follow `@GeneratedWidgetProperties`, read required properties in descriptor declaration order, and generate `LabelNeedsText`.

Add compile-pass and compile-fail tests before migrating call sites.

### Phase 4: migrate leaf widgets

Move stable widget-specific properties in this order:

1. `LabelWidget`;
2. `ButtonWidget`;
3. future simple leaf widgets;
4. complex widgets only after the schema supports their real needs.

Do not migrate `Widget`, `ParentWidget`, or `ContainerWidget` merely for consistency. Their shared generic APIs should remain hand-written until generation provides a clear benefit.

### Phase 5: third-party author tooling

Extract the Gradle wiring into a supported Blueprint codegen plugin, document compatibility, and add an external-consumer fixture that defines its own property-generated widget.

### Phase 6: optional advanced features

Only after real usage, consider:

- specification inheritance;
- generated semantic conversion overloads;
- generic widget specifications;
- frame-scoped `Value<T>` caching;
- primitive value specializations;
- generated property documentation/metadata;
- serialization or editor tooling based on the same schema.

## Rejected or deferred alternatives

### Generate the superclass in the widget's annotation-processing round

Rejected because the widget already needs the superclass to compile.

### Store arbitrary default expressions in annotation strings

Deferred in favor of type-checked static provider methods.

### Copy Java default-method bodies from specification interfaces

Rejected because standard annotation processing does not provide a clean portable source-expression extraction mechanism. Generated code can call a static provider directly instead.

### Inject members into widget ASTs

Rejected because it depends on compiler internals and creates Lombok-like IDE/tooling coupling.

### Generate order-independent typestate

Rejected because canonical ordering is desirable and scales linearly.

### Generate universal `Widget<T>` properties per leaf

Rejected because shared hand-written CRTP properties already solve this cleanly.

### Make every property dynamic automatically

Deferred. `Value<T>` in the schema is an explicit and readable capability marker.

## Open decisions before implementation

1. Exact custom source-set and Loom wiring.
2. Whether widget property specifications ship as public API or internal generated-support classes.
3. Protected versus public resolved getters.
4. The initial runtime validation hook in `Widget<T>` and `BlueprintScreen`.
5. Whether `Label.text` truly has no useful empty default and should be required.
6. Whether `Button.text` and `Button.onPress` are required or defaulted.
7. Whether static provider naming is convention-only or configurable.
8. How external widget specifications are discovered deterministically without scanning arbitrary classpaths.
9. How schema fingerprints are normalized and surfaced in generated source.
10. The exact versioned descriptor format shared by `WidgetSpecProcessor`, `WidgetBaseGenerator`, and `WidgetProcessor`.

## Final recommendation

Build the two features as one system.

```text
LabelWidgetProperties
  ├── text: dynamic, required first because it is declared first
  ├── textColor: dynamic, default BLACK
  ├── backgroundColor: dynamic, default TRANSPARENT
  └── drawShadow: dynamic, default true
          │
          ├── generate LabelWidgetBase before client javac
          │     ├── property storage
          │     ├── resolved getters
          │     ├── static/dynamic fluent setters
          │     └── validation
          │
          └── generate Widgets during client javac
                └── Label() -> LabelNeedsText -> LabelWidget
```

This produces a clear authoring model:

- specifications describe state and construction contracts;
- generated bases implement repetitive state plumbing;
- widgets implement behavior;
- generated factories enforce semantic construction order;
- runtime validation protects paths the Java type system cannot.

The design scales linearly, keeps `Value<T>` largely invisible to application authors, makes specification order a guided DSL feature, and prevents the property generator and required-stage generator from drifting into incompatible sources of truth.

The build pipeline is the critical prerequisite. Prove clean pre-compilation base generation under the current Loom/client source-set arrangement before committing the annotation API as public.
