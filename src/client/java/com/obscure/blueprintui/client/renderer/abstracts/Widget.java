package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class Widget<T extends Widget<T>>
{
    private final Layout layout = new Layout();

    private BlueprintScreen screen;
    private @Nullable Widget<?> parent;

    public void mount(BlueprintScreen screen) { mount(screen, null); }

    public void mount(BlueprintScreen screen, Widget<?> parent)
    {
        this.screen = screen;
        this.parent = parent;
    }

    /* ABSTRACTS */

    public abstract void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    public abstract Size measure();

    public abstract Layout layout();

    /* GETTERS & SETTERS */

    public BlueprintScreen getScreen() { return screen; }

    public @Nullable Widget<?> getParent() { return parent; }

    public Layout getLayout() { return layout; }

    /* HELPERS */

    @SuppressWarnings("unchecked")
    public T self() { return (T) this; }

    public static final class Layout
    {
        private int x;
        private int y;
        private int width;
        private int height;

        public int getX() { return x; }

        public int getY() { return y; }

        public int getWidth() { return width; }

        public int getHeight() { return height; }

        public Layout setX(int x)
        {
            this.x = x;
            return this;
        }

        public Layout setY(int y)
        {
            this.y = y;
            return this;
        }

        public Layout setWidth(int width)
        {
            this.width = width;
            return this;
        }

        public Layout setHeight(int height)
        {
            this.height = height;
            return this;
        }
    }

    public record Size(int width, int height)
    {
        public static final Size ZERO = new Size(0, 0);
    }
}
