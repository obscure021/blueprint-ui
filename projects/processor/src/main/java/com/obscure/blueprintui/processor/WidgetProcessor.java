package com.obscure.blueprintui.processor;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import java.io.IOException;
import java.io.Writer;
import java.util.*;

public final class WidgetProcessor extends AbstractProcessor
{
    private static final String REGISTER_WIDGET = "com.obscure.blueprintui.ui.annotations.RegisterWidget";
    private static final String GENERATED_CLASS = "Widgets";

    private final Map<String, RecordedWidget> detectedElements = new LinkedHashMap<>();
    private final Set<String> lateDiscoveredWidgets = new TreeSet<>();
    private boolean fileWritten;

    @Override
    public Set<String> getSupportedAnnotationTypes() { return Set.of(REGISTER_WIDGET); }

    @Override
    public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv)
    {
        TypeElement registerWidget = processingEnv.getElementUtils().getTypeElement(REGISTER_WIDGET);
        if (registerWidget != null)
        {
            // add classes with annotation
            for (Element element : roundEnv.getElementsAnnotatedWith(registerWidget))
            {
                validateAndAddElement(element);
            }
        }

        if (!fileWritten && !detectedElements.isEmpty())
        {
            writeWidgetsFile();
            fileWritten = true;
        }

        if (fileWritten && !lateDiscoveredWidgets.isEmpty())
        {
            processingEnv.getMessager().printMessage(
                    Diagnostic.Kind.ERROR,
                    "@RegisterWidget discovery after " + GENERATED_CLASS + " was generated: " +
                            String.join(", ", lateDiscoveredWidgets) + ". " +
                            "This module imports the generated class during the same compilation. " +
                            "Move late-generated widgets earlier or compile them in a prior step."
            );
            lateDiscoveredWidgets.clear();
        }

        // Do not claim the annotations, so other processors still see them.
        return false;
    }

    private void validateAndAddElement(Element element)
    {
        Messager messager = processingEnv.getMessager();

        // if not concrete class
        if (!(element instanceof TypeElement type) || !isInstantiableClass(element.getKind()))
        {
            messager.printMessage(
                    Diagnostic.Kind.ERROR,
                    "@RegisterWidget may only be applied to a concrete class.",
                    element
            );
            return;
        }


        // if abstract
        if (type.getModifiers().contains(Modifier.ABSTRACT))
        {
            messager.printMessage(Diagnostic.Kind.ERROR, "@RegisterWidget class must not be abstract.", type);
            return;
        }

        // if nested and not static
        if (type.getNestingKind() == NestingKind.MEMBER && !type.getModifiers().contains(Modifier.STATIC))
        {
            messager.printMessage(
                    Diagnostic.Kind.ERROR,
                    "@RegisterWidget class must be top-level or static nested.",
                    type
            );
            return;
        }

        if (!hasPublicNoArgConstructor(type))
        {
            messager.printMessage(
                    Diagnostic.Kind.ERROR,
                    "@RegisterWidget class must have a public no-argument constructor.",
                    type
            );
            return;
        }

        // validate name
        String methodName = factoryName(type);
        if (!SourceVersion.isName(methodName) || SourceVersion.isKeyword(methodName))
        {
            messager.printMessage(
                    Diagnostic.Kind.ERROR,
                    "Derived factory name \"" + methodName +
                            "\" is not a valid Java identifier; set an explicit @RegisterWidget value.",
                    type,
                    registerWidgetMirror(type)
            );
            return;
        }

        String qualifiedType = type.getQualifiedName().toString();
        RecordedWidget existing = detectedElements.get(methodName);
        if (existing != null && !existing.qualifiedType.equals(qualifiedType))
        {
            messager.printMessage(
                    Diagnostic.Kind.ERROR,
                    "Duplicate @RegisterWidget factory name \"" + methodName + "\" also produced by " +
                            existing.qualifiedType + "; disambiguate with an explicit value.",
                    type,
                    registerWidgetMirror(type)
            );
            return;
        }

        RecordedWidget recordedWidget = new RecordedWidget(
                methodName,
                qualifiedType,
                processingEnv
                        .getElementUtils()
                        .getPackageOf(type)
                        .getQualifiedName()
                        .toString()
        );
        detectedElements.put(methodName, recordedWidget);
        if (fileWritten)
        {
            lateDiscoveredWidgets.add(qualifiedType);
        }
    }

    private void writeWidgetsFile()
    {
        List<RecordedWidget> sorted = new ArrayList<>(detectedElements.values());
        sorted.sort(Comparator.comparing(e -> e.methodName));

        String packageName = commonPackage(sorted);
        String qualifiedName = packageName.isEmpty() ? GENERATED_CLASS : packageName + "." + GENERATED_CLASS;

        Filer filer = processingEnv.getFiler();
        Messager messager = processingEnv.getMessager();

        try
        {
            Element[] originating = sorted.stream().map(e -> processingEnv
                    .getElementUtils()
                    .getTypeElement(e.qualifiedType)).toArray(Element[]::new);

            JavaFileObject file = filer.createSourceFile(qualifiedName, originating);
            try (Writer writer = file.openWriter())
            {
                writer.write(render(packageName, sorted));
            }
        }
        catch (IOException e)
        {
            messager.printMessage(
                    Diagnostic.Kind.ERROR,
                    "Failed to write generated " + qualifiedName + ": " + e.getMessage()
            );
        }
    }

    private String render(String packageName, List<RecordedWidget> widgets)
    {
        StringBuilder sb = new StringBuilder();
        RenderedTypes renderedTypes = renderedTypes(packageName, widgets);

        // package ...;
        if (!packageName.isEmpty())
        {
            sb.append("package ").append(packageName).append(";\n\n");
        }

        for (String importedType : renderedTypes.imports)
        {
            sb.append("import ").append(importedType).append(";\n");
        }
        sb.append('\n');

        sb.append("@Generated(\"").append(WidgetProcessor.class.getName()).append("\")\n");
        sb.append("public final class ").append(GENERATED_CLASS).append(" {\n");
        sb.append("    private ").append(GENERATED_CLASS).append("() {}\n");

        for (RecordedWidget widget : widgets)
        {
            String renderedType = renderedTypes.typeNames.get(widget.qualifiedType);
            sb.append("    public static ").append(renderedType).append(' ').append(widget.methodName) //
              .append("() { return new ").append(renderedType).append("(); }\n");
        }

        sb.append("}\n");
        return sb.toString();
    }

    private RenderedTypes renderedTypes(String packageName, List<RecordedWidget> widgets)
    {
        Map<String, Integer> simpleNameCounts = new HashMap<>();
        for (RecordedWidget widget : widgets)
        {
            simpleNameCounts.merge(simpleTypeName(widget.qualifiedType), 1, Integer::sum);
        }

        Map<String, String> typeNames = new LinkedHashMap<>();
        SortedSet<String> imports = new TreeSet<>();
        imports.add("javax.annotation.processing.Generated");

        for (RecordedWidget widget : widgets)
        {
            String simpleName = simpleTypeName(widget.qualifiedType);
            boolean useSimpleName = simpleNameCounts.get(simpleName) == 1 && !simpleName.equals(GENERATED_CLASS);
            typeNames.put(widget.qualifiedType, useSimpleName ? simpleName : widget.qualifiedType);

            if (useSimpleName && !widget.packageName.equals(packageName))
            {
                imports.add(widget.qualifiedType);
            }
        }

        return new RenderedTypes(typeNames, imports);
    }

    private static String simpleTypeName(String qualifiedType)
    {
        int lastDot = qualifiedType.lastIndexOf('.');
        return lastDot >= 0 ? qualifiedType.substring(lastDot + 1) : qualifiedType;
    }

    /* NAME HELPERS */

    private String factoryName(TypeElement type)
    {
        String explicit = getWidgetValue(type);
        if (explicit != null && !explicit.isEmpty()) return explicit;

        String simpleName = type.getSimpleName().toString();
        if (simpleName.length() > "Widget".length() && simpleName.endsWith("Widget"))
        {
            return simpleName.substring(0, simpleName.length() - "Widget".length());
        }
        return simpleName;
    }

    /** Reads {@code value()} without a compile dependency on the annotation type. */
    private String getWidgetValue(TypeElement type)
    {
        AnnotationMirror mirror = registerWidgetMirror(type);
        if (mirror == null) return null;

        for (var entry : mirror.getElementValues().entrySet())
        {
            if (entry.getKey().getSimpleName().contentEquals("value"))
            {
                return String.valueOf(entry.getValue().getValue());
            }
        }
        return null;
    }

    private AnnotationMirror registerWidgetMirror(TypeElement type)
    {
        for (AnnotationMirror mirror : type.getAnnotationMirrors())
        {
            Element annotationElement = mirror.getAnnotationType().asElement();
            if (annotationElement instanceof TypeElement annotationType &&
                    annotationType.getQualifiedName().contentEquals(REGISTER_WIDGET))
            {
                return mirror;
            }
        }
        return null;
    }

    private String commonPackage(List<RecordedWidget> widgets)
    {
        String prefix = widgets.getFirst().packageName;
        for (RecordedWidget widget : widgets)
        {
            prefix = commonPrefix(prefix, widget.packageName);
        }
        return prefix;
    }

    private static String commonPrefix(String a, String b)
    {
        if (a.equals(b)) return a;

        String[] as = a.isEmpty() ? new String[0] : a.split("\\.");
        String[] bs = b.isEmpty() ? new String[0] : b.split("\\.");

        StringBuilder sb = new StringBuilder();
        int limit = Math.min(as.length, bs.length);
        for (int i = 0; i < limit; i++)
        {
            if (!as[i].equals(bs[i])) break;
            if (!sb.isEmpty()) sb.append('.');
            sb.append(as[i]);
        }
        return sb.toString();
    }

    /* QUERIES */

    private static boolean isInstantiableClass(ElementKind kind)
    {
        return kind == ElementKind.CLASS || kind == ElementKind.RECORD;
    }

    private static boolean hasPublicNoArgConstructor(TypeElement type)
    {
        boolean declaredAnyConstructor = false;
        for (Element enclosed : type.getEnclosedElements())
        {
            if (enclosed.getKind() != ElementKind.CONSTRUCTOR) continue;

            declaredAnyConstructor = true;
            ExecutableElement constructor = (ExecutableElement) enclosed;
            if (constructor.getParameters().isEmpty() && constructor.getModifiers().contains(Modifier.PUBLIC))
            {
                return true;
            }
        }
        // No declared constructors -> implicit no-arg constructor with the class's own visibility.
        return !declaredAnyConstructor && type.getModifiers().contains(Modifier.PUBLIC);
    }

    /* RECORDS */

    private record RenderedTypes(Map<String, String> typeNames, SortedSet<String> imports) { }

    private record RecordedWidget(String methodName, String qualifiedType, String packageName) { }
}
