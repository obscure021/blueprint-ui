package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

public abstract class Widget<A extends WidgetArgs<A>>
{
    private BlueprintScreen screen;
    private Widget<?> parent;
    private Widget<?> child;

    private A args;

    private Widget() { }

    public Widget(A args)
    {
        this.args = args;
    }

    public void mount(BlueprintScreen screen) { this.screen = screen; }

    public abstract void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    /* Args */

    public A getArgs() { return args; }
}
