package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

public abstract class BlueprintScreen extends Screen
{
    private Widget<?> rootWidget;

    protected abstract Widget<?> root();

    protected BlueprintScreen(Component title) { super(title); }

    @Override
    protected void init() { rebuild(); }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        // base widget get full screen
        rootWidget.getBounds().setWidth(this.width).setHeight(this.height);
        rootWidget.layoutChildren();
        rootWidget.render(graphics, mouseX, mouseY, a);
    }

    /* STATE */

    public void rebuild()
    {
        this.rootWidget = root();
        rootWidget.mount(this);
    }
}
