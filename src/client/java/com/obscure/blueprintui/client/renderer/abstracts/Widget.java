package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

public abstract class Widget<T extends Widget<T>>
{
    private int x;
    private int y;

    private BlueprintScreen screen;
    private Widget<?> parent;

    public void mount(BlueprintScreen screen) { this.screen = screen; }

    public abstract void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    /* GETTERS & SETTERS */

    public BlueprintScreen getScreen() { return screen; }

    public int x() { return x; }

    public int y() { return y; }

    @SuppressWarnings("unchecked")
    public T x(int x)
    {
        this.x = x;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public T y(int y)
    {
        this.y = y;
        return (T) this;
    }
}
