package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ContainerWidget extends Widget<ContainerWidget>
{
    private final List<Widget<?>> children = new ArrayList<>();

    public ContainerWidget(Widget<?>... children) { children(children); }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        this.children.forEach((a) -> a.render(graphics, mouseX, mouseY, delta));
    }

    /* GETTERS & SETTERS */

    public List<Widget<?>> children() { return children; }

    public ContainerWidget children(Widget<?>... children)
    {
        Collections.addAll(this.children, children);
        return this;
    }
}
