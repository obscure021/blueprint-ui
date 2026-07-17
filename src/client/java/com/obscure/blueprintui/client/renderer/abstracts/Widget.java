package com.obscure.blueprintui.client.renderer.abstracts;

import com.obscure.blueprintui.client.renderer.math.Bounds;
import com.obscure.blueprintui.client.renderer.math.Insets;
import com.obscure.blueprintui.client.renderer.math.Size;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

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

    public void init() { }

    public abstract void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    public abstract Size measure();

    public void layoutChildren() { }

    /* INPUT */

    public boolean mouseClicked(MouseButtonEvent event) { return false; }

    public boolean mouseReleased(MouseButtonEvent event) { return false; }

    public void mouseMoved(double mouseX, double mouseY) { }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) { return false; }

    public boolean keyPressed(KeyEvent event) { return false; }

    public boolean keyReleased(KeyEvent event) { return false; }

    public boolean charTyped(CharacterEvent event) { return false; }

    /* HELPERS */

    public boolean contains(double x, double y)
    {
        return x >= bounds.getX() && x < bounds.getX() + bounds.getWidth()
                && y >= bounds.getY() && y < bounds.getY() + bounds.getHeight();
    }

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

    /* GETTERS */

    public BlueprintScreen getScreen() { return screen; }

    public @Nullable Widget<?> getParent() { return parent; }

    public Bounds getBounds() { return bounds; }

    /* PROPERTIES */

    public int getGrow() { return grow; }

    public int getMaxHeight() { return maxHeight; }

    public int getMinHeight() { return minHeight; }

    public int getMaxWidth() { return maxWidth; }

    public int getMinWidth() { return minWidth; }

    public Insets getMargin() { return margin; }

    public Insets getPadding() { return padding; }

    public T margin(Insets margin)
    {
        this.margin = margin;
        return self();
    }

    public T padding(Insets padding)
    {
        this.padding = padding;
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

    public T apply(Consumer<T> consumer)
    {
        consumer.accept(self());
        return self();
    }

    @SuppressWarnings("unchecked")
    public T self() { return (T) this; }
}
