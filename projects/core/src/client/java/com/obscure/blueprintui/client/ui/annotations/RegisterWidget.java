package com.obscure.blueprintui.client.ui.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a widget class so the {@code :processor} annotation processor can generate a
 * static factory method for it on {@code Widgets} (e.g. {@code ButtonWidget} → {@code Button()}).
 *
 * <p>The processor is currently a no-op skeleton and {@code Widgets} is hand-written; this
 * annotation defines the contract for when code generation is turned on.
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface RegisterWidget
{
    /**
     * Factory method name to generate. When empty, the processor derives it from the class's
     * simple name by stripping a trailing {@code "Widget"} (so {@code ButtonWidget} → {@code Button}).
     */
    String value() default "";
}
