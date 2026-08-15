# Ordered Required Stages: Self-Contained Code Examples

_Date: August 15, 2026_

This companion to [Generated Ordered Required Stages for Blueprint](generated_required_stages.md) contains two separate examples:

1. a simple single-file example that demonstrates the Java type transition;
2. a detailed multi-file example with annotations and a working annotation processor.

The examples use small stand-ins for Minecraft types so their behavior is understandable without Blueprint or Minecraft on the classpath.

## Simple example: one file, no annotation processor

This example shows exactly what generated required-stage code does. Everything is placed in one file so it can be copied and compiled directly.

Save as `SimpleRequiredStageDemo.java`:

```java
import java.util.Objects;

public final class SimpleRequiredStageDemo
{
    private SimpleRequiredStageDemo() { }

    public interface Widget
    {
        String render();
    }

    public record Component(String value)
    {
        public Component
        {
            Objects.requireNonNull(value, "value");
        }

        public static Component literal(String value)
        {
            return new Component(value);
        }
    }

    @FunctionalInterface
    public interface Value<T>
    {
        T get();

        static <T> Value<T> of(T value)
        {
            return () -> value;
        }
    }

    public static final class LabelWidget implements Widget
    {
        private Value<Component> text;
        private String textColor = "black";

        public LabelWidget text(Component text)
        {
            this.text = Value.of(Objects.requireNonNull(text, "text"));
            return this;
        }

        public LabelWidget text(Value<Component> text)
        {
            this.text = Objects.requireNonNull(text, "text");
            return this;
        }

        public LabelWidget textColor(String textColor)
        {
            this.textColor = Objects.requireNonNull(textColor, "textColor");
            return this;
        }

        @Override
        public String render()
        {
            Component resolved = Objects.requireNonNull(text.get(), "text resolved to null");
            return "Label[text=" + resolved.value() + ", color=" + textColor + "]";
        }
    }

    /* This interface is what makes text compile-time-required. */
    public interface LabelNeedsText
    {
        LabelWidget text(Component text);

        LabelWidget text(Value<Component> text);
    }

    /* In Blueprint this small class would be generated. */
    private static final class LabelRequiredStage implements LabelNeedsText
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

    /* The factory returns the incomplete stage, not LabelWidget. */
    public static LabelNeedsText Label()
    {
        return new LabelRequiredStage();
    }

    public static void main(String[] args)
    {
        Widget staticLabel = Label()
                .text(Component.literal("Hello"))
                .textColor("yellow");

        int count = 7;
        Widget dynamicLabel = Label()
                .text(() -> Component.literal("Count: " + count))
                .textColor("white");

        System.out.println(staticLabel.render());
        System.out.println(dynamicLabel.render());

        /*
         * Uncomment either line to get a Java compiler error.
         * LabelNeedsText is not a Widget and has no textColor method.
         */
        // Widget missingText = Label();
        // Widget wrongOrder = Label().textColor("yellow");
    }
}
```

Compile and run:

```bash
javac SimpleRequiredStageDemo.java
java SimpleRequiredStageDemo
```

Expected output:

```text
Label[text=Hello, color=yellow]
Label[text=Count: 7, color=white]
```

### What the simple example proves

The relevant static types are:

```text
Label()                        -> LabelNeedsText
.text(Component or Value)      -> LabelWidget
.textColor(...)                -> LabelWidget
```

The incomplete stage cannot be assigned to `Widget` and does not expose optional widget methods. No runtime inspection is involved in the required-property check; ordinary Java method lookup and assignment rules enforce it.

The `LabelRequiredStage` allocation is short-lived. It owns one `LabelWidget`, and the final required call releases that same widget. Adding more ordered stages would reuse the same wrapper rather than allocating a wrapper for each step.

## Detailed example: annotations and generated stages

This example is a small complete project. It includes:

- `@RegisterWidget`;
- `@RequiredProperty(order = ...)`;
- widgets with zero, one, and two required steps;
- required setter overloads;
- a minimal annotation processor;
- the generated `Widgets` API;
- an application using the generated API.

### Directory layout

```text
ordered-stages-demo/
├── processor-src/
│   ├── META-INF/
│   │   └── services/
│   │       └── javax.annotation.processing.Processor
│   └── demo/
│       └── processor/
│           └── WidgetProcessor.java
└── src/
    └── demo/
        ├── api/
        │   ├── Component.java
        │   ├── RegisterWidget.java
        │   ├── RequiredProperty.java
        │   ├── Value.java
        │   └── Widget.java
        ├── app/
        │   └── Demo.java
        └── widgets/
            ├── ImageWidget.java
            ├── LabelWidget.java
            └── StackWidget.java
```

### API annotations and small runtime types

`src/demo/api/RegisterWidget.java`:

```java
package demo.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface RegisterWidget
{
    String value() default "";
}
```

`src/demo/api/RequiredProperty.java`:

```java
package demo.api;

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

`src/demo/api/Widget.java`:

```java
package demo.api;

public interface Widget
{
    String describe();
}
```

`src/demo/api/Component.java`:

```java
package demo.api;

import java.util.Objects;

public record Component(String value)
{
    public Component
    {
        Objects.requireNonNull(value, "value");
    }

    public static Component literal(String value)
    {
        return new Component(value);
    }
}
```

`src/demo/api/Value.java`:

```java
package demo.api;

@FunctionalInterface
public interface Value<T>
{
    T get();

    static <T> Value<T> of(T value)
    {
        return () -> value;
    }
}
```

### Widget with no required properties

`src/demo/widgets/StackWidget.java`:

```java
package demo.widgets;

import demo.api.RegisterWidget;
import demo.api.Widget;
import java.util.Objects;

@RegisterWidget
public final class StackWidget implements Widget
{
    private String alignment = "top-left";

    public StackWidget() { }

    public StackWidget alignment(String alignment)
    {
        this.alignment = Objects.requireNonNull(alignment, "alignment");
        return this;
    }

    @Override
    public String describe()
    {
        return "Stack[alignment=" + alignment + "]";
    }
}
```

Because no method is annotated with `@RequiredProperty`, the processor generates a direct `StackWidget Stack()` factory, matching Blueprint's current behavior.

### Widget with one required property and two overloads

`src/demo/widgets/LabelWidget.java`:

```java
package demo.widgets;

import demo.api.Component;
import demo.api.RegisterWidget;
import demo.api.RequiredProperty;
import demo.api.Value;
import demo.api.Widget;
import java.util.Objects;

@RegisterWidget
public final class LabelWidget implements Widget
{
    private Value<Component> text;
    private String textColor = "black";

    public LabelWidget() { }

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

    public LabelWidget textColor(String textColor)
    {
        this.textColor = Objects.requireNonNull(textColor, "textColor");
        return this;
    }

    @Override
    public String describe()
    {
        Component resolved = Objects.requireNonNull(text.get(), "text resolved to null");
        return "Label[text=" + resolved.value() + ", color=" + textColor + "]";
    }
}
```

Both `text` methods have the same method name and order, so they form one logical stage with two overloads.

### Widget with two ordered required properties

`src/demo/widgets/ImageWidget.java`:

```java
package demo.widgets;

import demo.api.RegisterWidget;
import demo.api.RequiredProperty;
import demo.api.Widget;
import java.util.Objects;

@RegisterWidget
public final class ImageWidget implements Widget
{
    private String texture;
    private int width;
    private int height;
    private String fit = "loose";

    public ImageWidget() { }

    @RequiredProperty(order = 10)
    public ImageWidget texture(String texture)
    {
        this.texture = Objects.requireNonNull(texture, "texture");
        return this;
    }

    @RequiredProperty(order = 20)
    public ImageWidget size(int width, int height)
    {
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("width and height must be positive");
        }

        this.width = width;
        this.height = height;
        return this;
    }

    public ImageWidget fit(String fit)
    {
        this.fit = Objects.requireNonNull(fit, "fit");
        return this;
    }

    @Override
    public String describe()
    {
        return "Image[texture=" + texture
                + ", size=" + width + "x" + height
                + ", fit=" + fit + "]";
    }
}
```

The orders define this grammar:

```text
Image := Image() texture size optional-property*
```

### Minimal working annotation processor

`processor-src/demo/processor/WidgetProcessor.java`:

```java
package demo.processor;

import demo.api.RegisterWidget;
import demo.api.RequiredProperty;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Generated;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

public final class WidgetProcessor extends AbstractProcessor
{
    private static final String GENERATED_TYPE = "demo.generated.Widgets";

    private boolean generated;

    @Override
    public Set<String> getSupportedAnnotationTypes()
    {
        return Set.of(RegisterWidget.class.getCanonicalName());
    }

    @Override
    public SourceVersion getSupportedSourceVersion()
    {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(
            Set<? extends TypeElement> annotations,
            RoundEnvironment roundEnvironment
    )
    {
        if (generated || roundEnvironment.processingOver()) return false;

        List<WidgetModel> widgets = new ArrayList<>();
        boolean valid = true;

        for (Element element : roundEnvironment.getElementsAnnotatedWith(RegisterWidget.class))
        {
            if (!(element instanceof TypeElement widgetType))
            {
                error(element, "@RegisterWidget may only annotate a class.");
                valid = false;
                continue;
            }

            WidgetModel widget = readWidget(widgetType);
            if (widget == null) valid = false;
            else widgets.add(widget);
        }

        if (!valid || widgets.isEmpty()) return false;

        widgets.sort(Comparator.comparing(WidgetModel::factoryName));

        try
        {
            writeWidgets(widgets);
            generated = true;
        }
        catch (IOException exception)
        {
            processingEnv.getMessager().printMessage(
                    Diagnostic.Kind.ERROR,
                    "Could not generate " + GENERATED_TYPE + ": " + exception.getMessage()
            );
        }

        return false;
    }

    private WidgetModel readWidget(TypeElement widgetType)
    {
        RegisterWidget annotation = widgetType.getAnnotation(RegisterWidget.class);
        String simpleName = widgetType.getSimpleName().toString();
        String factoryName = annotation.value().isEmpty()
                ? removeWidgetSuffix(simpleName)
                : annotation.value();

        Map<Integer, MutableGroup> groupsByOrder = new TreeMap<>();
        boolean valid = true;

        for (Element enclosed : widgetType.getEnclosedElements())
        {
            RequiredProperty required = enclosed.getAnnotation(RequiredProperty.class);
            if (required == null) continue;

            if (!(enclosed instanceof ExecutableElement method)
                    || enclosed.getKind() != ElementKind.METHOD)
            {
                error(enclosed, "@RequiredProperty may only annotate a method.");
                valid = false;
                continue;
            }

            String logicalName = required.name().isEmpty()
                    ? method.getSimpleName().toString()
                    : required.name();

            if (!validateRequiredMethod(widgetType, method, required))
            {
                valid = false;
                continue;
            }

            MutableGroup group = groupsByOrder.get(required.order());
            if (group == null)
            {
                group = new MutableGroup(required.order(), logicalName);
                groupsByOrder.put(required.order(), group);
            }
            else if (!group.logicalName.equals(logicalName))
            {
                error(
                        method,
                        "Required order " + required.order()
                                + " is already used by property " + group.logicalName + "."
                );
                valid = false;
                continue;
            }

            group.methods.add(method);
        }

        if (!valid) return null;

        List<RequiredGroup> groups = groupsByOrder.values().stream()
                .map(MutableGroup::freeze)
                .toList();

        return new WidgetModel(
                factoryName,
                widgetType.getQualifiedName().toString(),
                groups,
                widgetType
        );
    }

    private boolean validateRequiredMethod(
            TypeElement widgetType,
            ExecutableElement method,
            RequiredProperty required
    )
    {
        if (required.order() < 0)
        {
            error(method, "Required property order must be non-negative.");
            return false;
        }

        if (!method.getModifiers().contains(Modifier.PUBLIC)
                || method.getModifiers().contains(Modifier.STATIC))
        {
            error(method, "A required property method must be public and non-static.");
            return false;
        }

        if (method.getParameters().isEmpty())
        {
            error(method, "A required property method must accept at least one argument.");
            return false;
        }

        if (method.isVarArgs())
        {
            error(method, "This minimal example does not support required varargs methods.");
            return false;
        }

        if (!processingEnv.getTypeUtils().isSameType(
                method.getReturnType(),
                widgetType.asType()
        ))
        {
            error(method, "A required property method must return " + widgetType.getSimpleName() + ".");
            return false;
        }

        return true;
    }

    private void writeWidgets(List<WidgetModel> widgets) throws IOException
    {
        Element[] originatingElements = widgets.stream()
                .map(WidgetModel::originatingElement)
                .toArray(Element[]::new);

        JavaFileObject source = processingEnv.getFiler()
                .createSourceFile(GENERATED_TYPE, originatingElements);

        try (Writer writer = source.openWriter())
        {
            writer.write(render(widgets));
        }
    }

    private String render(List<WidgetModel> widgets)
    {
        StringBuilder code = new StringBuilder();
        code.append("package demo.generated;\n\n");
        code.append("@").append(Generated.class.getCanonicalName())
                .append("(\"").append(getClass().getName()).append("\")\n");
        code.append("public final class Widgets\n{\n");
        code.append("    private Widgets() { }\n\n");

        for (WidgetModel widget : widgets)
        {
            renderWidget(code, widget);
        }

        code.append("}\n");
        return code.toString();
    }

    private void renderWidget(StringBuilder code, WidgetModel widget)
    {
        if (widget.requiredGroups().isEmpty())
        {
            code.append("    public static ").append(widget.qualifiedType()).append(' ')
                    .append(widget.factoryName()).append("()\n    {\n")
                    .append("        return new ").append(widget.qualifiedType()).append("();\n")
                    .append("    }\n\n");
            return;
        }

        for (int index = 0; index < widget.requiredGroups().size(); index++)
        {
            RequiredGroup group = widget.requiredGroups().get(index);
            String stageName = stageName(widget, group);
            String returnType = transitionReturnType(widget, index);

            code.append("    public interface ").append(stageName).append("\n    {\n");
            for (ExecutableElement method : group.methods())
            {
                code.append("        ").append(returnType).append(' ')
                        .append(method.getSimpleName()).append('(')
                        .append(parameters(method)).append(");\n");
            }
            code.append("    }\n\n");
        }

        String implementationName = widget.factoryName() + "RequiredStages";
        code.append("    private static final class ").append(implementationName)
                .append(" implements ");

        for (int index = 0; index < widget.requiredGroups().size(); index++)
        {
            if (index > 0) code.append(", ");
            code.append(stageName(widget, widget.requiredGroups().get(index)));
        }

        code.append("\n    {\n")
                .append("        private final ").append(widget.qualifiedType())
                .append(" widget = new ").append(widget.qualifiedType()).append("();\n\n");

        for (int index = 0; index < widget.requiredGroups().size(); index++)
        {
            RequiredGroup group = widget.requiredGroups().get(index);
            String returnType = transitionReturnType(widget, index);
            boolean finalStage = index + 1 == widget.requiredGroups().size();

            for (ExecutableElement method : group.methods())
            {
                code.append("        @Override\n")
                        .append("        public ").append(returnType).append(' ')
                        .append(method.getSimpleName()).append('(')
                        .append(parameters(method)).append(")\n        {\n");

                if (finalStage)
                {
                    code.append("            return widget.").append(method.getSimpleName())
                            .append('(').append(arguments(method)).append(");\n");
                }
                else
                {
                    code.append("            widget.").append(method.getSimpleName())
                            .append('(').append(arguments(method)).append(");\n")
                            .append("            return this;\n");
                }

                code.append("        }\n\n");
            }
        }

        code.append("    }\n\n");

        code.append("    public static ")
                .append(stageName(widget, widget.requiredGroups().get(0))).append(' ')
                .append(widget.factoryName()).append("()\n    {\n")
                .append("        return new ").append(implementationName).append("();\n")
                .append("    }\n\n");
    }

    private static String transitionReturnType(WidgetModel widget, int index)
    {
        int nextIndex = index + 1;
        if (nextIndex == widget.requiredGroups().size()) return widget.qualifiedType();
        return stageName(widget, widget.requiredGroups().get(nextIndex));
    }

    private static String stageName(WidgetModel widget, RequiredGroup group)
    {
        return widget.factoryName() + "Needs" + upperFirst(group.logicalName());
    }

    private static String parameters(ExecutableElement method)
    {
        List<String> parameters = new ArrayList<>();
        for (VariableElement parameter : method.getParameters())
        {
            parameters.add(parameter.asType() + " " + parameter.getSimpleName());
        }
        return String.join(", ", parameters);
    }

    private static String arguments(ExecutableElement method)
    {
        return method.getParameters().stream()
                .map(parameter -> parameter.getSimpleName().toString())
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }

    private static String removeWidgetSuffix(String simpleName)
    {
        if (simpleName.length() > 6 && simpleName.endsWith("Widget"))
        {
            return simpleName.substring(0, simpleName.length() - 6);
        }
        return simpleName;
    }

    private static String upperFirst(String value)
    {
        if (value.isEmpty()) return value;
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private void error(Element element, String message)
    {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
    }

    private record WidgetModel(
            String factoryName,
            String qualifiedType,
            List<RequiredGroup> requiredGroups,
            TypeElement originatingElement
    ) { }

    private record RequiredGroup(
            int order,
            String logicalName,
            List<ExecutableElement> methods
    ) { }

    private static final class MutableGroup
    {
        private final int order;
        private final String logicalName;
        private final List<ExecutableElement> methods = new ArrayList<>();

        private MutableGroup(int order, String logicalName)
        {
            this.order = order;
            this.logicalName = logicalName;
        }

        private RequiredGroup freeze()
        {
            return new RequiredGroup(order, logicalName, List.copyOf(methods));
        }
    }
}
```

This reference processor deliberately supports the focused design only:

- directly declared required methods;
- non-generic, non-varargs setters;
- setters returning the exact registered widget type;
- one aggregate generated `demo.generated.Widgets` class;
- all registered widgets present in the first relevant processing round.

Blueprint's production processor should use `AnnotationMirror` parsing to avoid coupling the processor module directly to core annotations, preserve its current import compaction, handle name collisions, and apply its existing late-discovery diagnostics.

### Processor service registration

`processor-src/META-INF/services/javax.annotation.processing.Processor`:

```text
demo.processor.WidgetProcessor
```

The final newline is required.

### Application using generated factories

`src/demo/app/Demo.java`:

```java
package demo.app;

import demo.api.Component;
import demo.api.Widget;

import static demo.generated.Widgets.Image;
import static demo.generated.Widgets.Label;
import static demo.generated.Widgets.Stack;

public final class Demo
{
    private Demo() { }

    public static void main(String[] args)
    {
        int count = 7;

        Widget[] widgets = {
                Stack().alignment("center"),
                Label()
                        .text(Component.literal("Hello"))
                        .textColor("yellow"),
                Label()
                        .text(() -> Component.literal("Count: " + count))
                        .textColor("white"),
                Image()
                        .texture("demo:textures/icon.png")
                        .size(64, 64)
                        .fit("contain")
        };

        for (Widget widget : widgets)
        {
            System.out.println(widget.describe());
        }
    }
}
```

### Build and run the detailed example

From `ordered-stages-demo/`:

```bash
mkdir -p out/processor-classes out/classes out/generated

javac \
  -d out/processor-classes \
  src/demo/api/RegisterWidget.java \
  src/demo/api/RequiredProperty.java \
  processor-src/demo/processor/WidgetProcessor.java

cp -R processor-src/META-INF out/processor-classes/

jar --create \
  --file out/widget-processor.jar \
  -C out/processor-classes .

javac \
  -cp out/widget-processor.jar \
  -processorpath out/widget-processor.jar \
  -processor demo.processor.WidgetProcessor \
  -s out/generated \
  -d out/classes \
  src/demo/api/Component.java \
  src/demo/api/Value.java \
  src/demo/api/Widget.java \
  src/demo/widgets/StackWidget.java \
  src/demo/widgets/LabelWidget.java \
  src/demo/widgets/ImageWidget.java

javac \
  -cp out/widget-processor.jar:out/classes \
  -proc:none \
  -d out/classes \
  src/demo/app/Demo.java

java \
  -cp out/widget-processor.jar:out/classes \
  demo.app.Demo
```

Expected output:

```text
Stack[alignment=center]
Label[text=Hello, color=yellow]
Label[text=Count: 7, color=white]
Image[texture=demo:textures/icon.png, size=64x64, fit=contain]
```

The generated source will be written to:

```text
out/generated/demo/generated/Widgets.java
```

### Exact generated API for the detailed example

Formatting aside, the generated source has this shape:

```java
package demo.generated;

@javax.annotation.processing.Generated("demo.processor.WidgetProcessor")
public final class Widgets
{
    private Widgets() { }

    public interface ImageNeedsTexture
    {
        ImageNeedsSize texture(java.lang.String texture);
    }

    public interface ImageNeedsSize
    {
        demo.widgets.ImageWidget size(int width, int height);
    }

    private static final class ImageRequiredStages
            implements ImageNeedsTexture, ImageNeedsSize
    {
        private final demo.widgets.ImageWidget widget = new demo.widgets.ImageWidget();

        @Override
        public ImageNeedsSize texture(java.lang.String texture)
        {
            widget.texture(texture);
            return this;
        }

        @Override
        public demo.widgets.ImageWidget size(int width, int height)
        {
            return widget.size(width, height);
        }
    }

    public static ImageNeedsTexture Image()
    {
        return new ImageRequiredStages();
    }

    public interface LabelNeedsText
    {
        demo.widgets.LabelWidget text(demo.api.Component text);

        demo.widgets.LabelWidget text(demo.api.Value<demo.api.Component> text);
    }

    private static final class LabelRequiredStages implements LabelNeedsText
    {
        private final demo.widgets.LabelWidget widget = new demo.widgets.LabelWidget();

        @Override
        public demo.widgets.LabelWidget text(demo.api.Component text)
        {
            return widget.text(text);
        }

        @Override
        public demo.widgets.LabelWidget text(demo.api.Value<demo.api.Component> text)
        {
            return widget.text(text);
        }
    }

    public static LabelNeedsText Label()
    {
        return new LabelRequiredStages();
    }

    public static demo.widgets.StackWidget Stack()
    {
        return new demo.widgets.StackWidget();
    }
}
```

### Compile-time failure examples

Replace `Demo.main(...)` temporarily with any of these to see the contract fail at compilation.

Missing label text:

```java
Widget label = Label();
```

Conceptual diagnostic:

```text
incompatible types: Widgets.LabelNeedsText cannot be converted to Widget
```

Trying an optional method before completing the required stage:

```java
Widget label = Label().textColor("yellow");
```

Conceptual diagnostic:

```text
cannot find symbol: method textColor(String)
location: interface Widgets.LabelNeedsText
```

Skipping image texture:

```java
Widget image = Image().size(64, 64);
```

Conceptual diagnostic:

```text
cannot find symbol: method size(int,int)
location: interface Widgets.ImageNeedsTexture
```

Skipping image size:

```java
Widget image = Image()
        .texture("demo:textures/icon.png")
        .fit("contain");
```

Conceptual diagnostic:

```text
cannot find symbol: method fit(String)
location: interface Widgets.ImageNeedsSize
```

Reversing the required order:

```java
Widget image = Image()
        .size(64, 64)
        .texture("demo:textures/icon.png");
```

This fails on `.size(...)` because the first and only visible operation is `.texture(...)`.

## Mapping the detailed example to Blueprint

The demo types correspond directly to current Blueprint concepts:

| Demo | Blueprint |
|---|---|
| `demo.api.Widget` | `com.obscure.blueprintui.ui.core.Widget<?>` |
| `demo.api.Component` | `net.minecraft.network.chat.Component` |
| `demo.api.Value<T>` | `com.obscure.blueprintui.ui.state.Value<T>` |
| `demo.widgets.LabelWidget` | Blueprint's existing `LabelWidget` |
| `demo.generated.Widgets` | Blueprint's generated `Widgets` |
| demo `WidgetProcessor` | Blueprint's existing processor renderer |

The first real Blueprint input change would be small:

```java
@RequiredProperty(order = 10)
public LabelWidget text(Component text)
{
    this.text = Value.of(text);
    return this;
}

@RequiredProperty(order = 10)
public LabelWidget text(Value<Component> text)
{
    this.text = text;
    return this;
}
```

The substantial work belongs in `WidgetProcessor`: grouping annotated overloads, validating their signatures, rendering the stage interfaces and implementation, and adding compilation fixtures.

The application DSL remains the intended result:

```java
Column().children(
    Label()
        .text(() -> Component.literal("Count: " + counter))
        .textColor(Color.YELLOW)
        .drawShadow(false)
);
```

## Scaling demonstrated by the examples

The detailed example has:

- three widgets;
- three logical required groups (`Label.text`, `Image.texture`, and `Image.size`);
- four required overload methods;
- three generated stage interfaces;
- two generated wrapper implementations;
- one wrapper allocation for each constructed staged widget.

Adding a third required image step produces one more interface and one more method on `ImageRequiredStages`. It does not create alternate states for `texture + size`, `texture + decoder`, `size + decoder`, and every other subset because the order permits only one path.

```text
ImageNeedsTexture
  -> ImageNeedsSize
  -> ImageNeedsDecoder
  -> ImageWidget
```

That linear behavior is the main technical benefit of treating defined order as part of the DSL contract.
