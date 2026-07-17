package com.obscure.blueprintui.client.renderer.abstracts;

import com.obscure.blueprintui.BlueprintUI;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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

    /* INPUT */

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick)
    {
        return (rootWidget != null && rootWidget.mouseClicked(event)) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event)
    {
        return (rootWidget != null && rootWidget.mouseReleased(event)) || super.mouseReleased(event);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY)
    {
        if (rootWidget != null) rootWidget.mouseMoved(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        return (rootWidget != null && rootWidget.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) ||
                super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event)
    {
        return (rootWidget != null && rootWidget.keyPressed(event)) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(@NonNull KeyEvent event)
    {
        return (rootWidget != null && rootWidget.keyReleased(event)) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(@NonNull CharacterEvent event)
    {
        return (rootWidget != null && rootWidget.charTyped(event)) || super.charTyped(event);
    }

    /* STATE */

    public void rebuild()
    {
        this.rootWidget = root();
        this.rootWidget.mount(this);
        this.rootWidget.init();
    }
}
