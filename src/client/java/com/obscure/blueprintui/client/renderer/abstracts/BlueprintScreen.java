package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

public abstract class BlueprintScreen extends Screen
{
    private Widget<?> root;

    protected abstract Widget<?> root();

    protected BlueprintScreen(Component title) { super(title); }

    @Override
    protected void init()
    {
        this.root = root();
        root.mount(this);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        root.render(graphics, mouseX, mouseY, a);
    }
}
