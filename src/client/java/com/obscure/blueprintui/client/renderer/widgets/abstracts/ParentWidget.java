package com.obscure.blueprintui.client.renderer.widgets.abstracts;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.utils.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class ParentWidget<T extends ParentWidget<T>> extends Widget<T>
{
    private final List<Widget<?>> children = new ArrayList<>();
    private Color color = Color.TRANSPARENT;

    @Override
    public void mount(BlueprintScreen screen, Widget<?> parent)
    {
        super.mount(screen, parent);
        this.children.forEach(child -> child.mount(screen, this));
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.fill(
                getBounds().getX(),
                getBounds().getY(),
                getBounds().getX() + getBounds().getWidth(),
                getBounds().getY() + getBounds().getHeight(),
                color.asInt()
        );
        this.children.forEach(child -> child.render(graphics, mouseX, mouseY, delta));
    }

    /* INPUT */

    /// Order in which children are offered hit-tested pointer events (click, release, scroll).
    protected List<Widget<?>> hitTestOrder() { return children; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event)
    {
        for (Widget<?> child : hitTestOrder())
        {
            if (child.mouseClicked(event)) return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        for (Widget<?> child : hitTestOrder())
        {
            if (child.mouseReleased(event)) return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        for (Widget<?> child : hitTestOrder())
        {
            if (child.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        }
        return false;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY)
    {
        this.children.forEach(child -> child.mouseMoved(mouseX, mouseY));
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.keyPressed(event)) return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.keyReleased(event)) return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.charTyped(event)) return true;
        }
        return false;
    }

    /* GETTERS & SETTERS */

    public List<Widget<?>> children() { return children; }

    public Color color() { return color; }

    public T children(boolean clearPrevious, Widget<?>... children)
    {
        if (clearPrevious) this.children.clear();
        Collections.addAll(this.children, children);
        return self();
    }

    /// Clear Previous Children
    public T children(Widget<?>... children) { return children(true, children); }

    public T color(Color color)
    {
        this.color = color;
        return self();
    }
}
