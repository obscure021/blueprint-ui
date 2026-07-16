package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class Widget<T extends Widget<T>>
{
    private final Bounds bounds = new Bounds();

    private BlueprintScreen screen;
    private @Nullable Widget<?> parent;

    private Insets margin = Insets.ZERO;
    private Insets padding = Insets.ZERO;

    private int width = AUTO;
    private int height = AUTO;
    private int minWidth = 0;
    private int minHeight = 0;
    private int maxWidth = Integer.MAX_VALUE;
    private int maxHeight = Integer.MAX_VALUE;

    private int grow = 0;

    public static final int AUTO = -1;

    public void mount(BlueprintScreen screen) { mount(screen, null); }

    public void mount(BlueprintScreen screen, Widget<?> parent)
    {
        this.screen = screen;
        this.parent = parent;
    }

    /* ABSTRACTS */

    public abstract void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    public abstract Size measure();

    public void layoutChildren() { }

    /* HELPERS */

    public final Size prefferredSize()
    {
        Size content = measure();
        int w = Math.clamp(width == AUTO ? content.width() + padding.calcHorizontal() : width, minWidth, maxWidth);
        int h = Math.clamp(height == AUTO ? content.height() + padding.calcVertical() : height, minHeight, maxHeight);
        return new Size(w, h);
    }

    public int getContentX() { return getBounds().getX() + padding.left(); }

    public int getContentY() { return getBounds().getY() + padding.top(); }

    public int getContentWidth() { return getBounds().getWidth() - padding.calcHorizontal(); }

    public int getContentHeight() { return getBounds().getHeight() - padding.calcVertical(); }

    /* GETTERS & SETTERS */

    public BlueprintScreen getScreen() { return screen; }

    public @Nullable Widget<?> getParent() { return parent; }

    public Bounds getBounds() { return bounds; }

    public Insets getMargin() { return margin; }

    public int getGrow() { return grow; }

    public int getMaxHeight() { return maxHeight; }

    public int getMinHeight() { return minHeight; }

    public int getMaxWidth() { return maxWidth; }

    public int getMinWidth() { return minWidth; }

    public Insets getPadding() { return padding; }

    public T margin(int all) { return margin(all, all, all, all); }

    public T margin(int vertical, int horizontal) { return margin(vertical, horizontal, vertical, horizontal); }

    public T margin(int top, int right, int bottom, int left)
    {
        this.margin = new Insets(top, right, bottom, left);
        return self();
    }

    public T padding(int all) { return padding(all, all, all, all); }

    public T padding(int vertical, int horizontal) { return padding(vertical, horizontal, vertical, horizontal); }

    public T padding(int top, int right, int bottom, int left)
    {
        this.padding = new Insets(top, right, bottom, left);
        return self();
    }

    public T width(int width)
    {
        this.width = width;
        return self();
    }

    public T height(int height)
    {
        this.height = height;
        return self();
    }

    public T minWidth(int minWidth)
    {
        this.minWidth = minWidth;
        return self();
    }

    public T maxWidth(int maxWidth)
    {
        this.maxWidth = maxWidth;
        return self();
    }

    public T minHeight(int minHeight)
    {
        this.minHeight = minHeight;
        return self();
    }

    public T maxHeight(int maxHeight)
    {
        this.maxHeight = maxHeight;
        return self();
    }

    public T grow(int grow)
    {
        this.grow = grow;
        return self();
    }

    /* HELPERS */

    @SuppressWarnings("unchecked")
    public T self() { return (T) this; }

    public static final class Bounds
    {
        private int x;
        private int y;
        private int width;
        private int height;

        public int getX() { return x; }

        public int getY() { return y; }

        public int getWidth() { return width; }

        public int getHeight() { return height; }

        public Bounds setX(int x)
        {
            this.x = x;
            return this;
        }

        public Bounds setY(int y)
        {
            this.y = y;
            return this;
        }

        public Bounds setWidth(int width)
        {
            this.width = width;
            return this;
        }

        public Bounds setHeight(int height)
        {
            this.height = height;
            return this;
        }
    }

    public record Insets(int top, int right, int bottom, int left)
    {
        public static final Insets ZERO = new Insets(0, 0, 0, 0);

        public int calcHorizontal() { return left + right; }

        public int calcVertical() { return top + bottom; }
    }

    public record Size(int width, int height)
    {
        public static final Size ZERO = new Size(0, 0);
    }
}
