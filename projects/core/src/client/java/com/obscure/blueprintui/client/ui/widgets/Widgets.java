package com.obscure.blueprintui.client.ui.widgets;

/**
 * Static-factory entry points for the built-in widgets. Import statically
 * ({@code import static ...Widgets.*}) to write screens declaratively:
 *
 * <pre>{@code
 * Column().children(
 *     Label().text("Hello"),
 *     Button().text("Click").onPress(() -> ...));
 * }</pre>
 *
 * <p>Hand-written for now. The {@code :processor} module and
 * {@link com.obscure.blueprintui.client.ui.annotations.RegisterWidget} are the
 * seed of generating these factories from the annotated widget classes later.
 */
public final class Widgets
{
    private Widgets() { }

    public static LabelWidget Label() { return new LabelWidget(); }

    public static ButtonWidget Button() { return new ButtonWidget(); }

    public static RowWidget Row() { return new RowWidget(); }

    public static ColumnWidget Column() { return new ColumnWidget(); }

    public static StackWidget Stack() { return new StackWidget(); }
}
