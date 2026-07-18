package com.obscure.blueprintui.processor;

import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;

/**
 * Skeleton annotation processor for {@code @RegisterWidget}.
 *
 * <p>It is fully wired and discovered (see {@code META-INF/services}) but intentionally does
 * no code generation yet — the {@code Widgets} factory is hand-written for now. This exists so
 * the multi-module build (a mod applying {@code annotationProcessor project(":processor")})
 * compiles and is ready for the generator to be filled in later.
 *
 * <p>Referenced annotation is named by String to avoid a compile dependency on {@code :runtime}.
 */
public final class WidgetProcessor extends AbstractProcessor
{
    private static final String REGISTER_WIDGET =
            "com.obscure.blueprintui.client.ui.annotations.RegisterWidget";

    @Override
    public Set<String> getSupportedAnnotationTypes()
    {
        return Set.of(REGISTER_WIDGET);
    }

    @Override
    public SourceVersion getSupportedSourceVersion()
    {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv)
    {
        // TODO: generate the Widgets factory from @RegisterWidget-annotated classes.
        // No-op for now; do not claim the annotations so other processors still see them.
        return false;
    }
}
