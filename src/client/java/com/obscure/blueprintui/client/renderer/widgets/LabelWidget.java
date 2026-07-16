package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.utils.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

public class LabelWidget extends Widget<LabelWidget>
{
    private String text;
    private Color color;

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.text(Minecraft.getInstance().font, text(), getLayout().getX(), getLayout().getY(), color().asInt());
    }

    @Override
    public Size measure()
    {
        return new Size(Minecraft.getInstance().font.width(text), Minecraft.getInstance().font.lineHeight);
    }

    @Override
    public Layout layout() { return getLayout(); }

    /* GETTERS & SETTERS */

    public String text() { return text; }

    public LabelWidget text(String text)
    {
        this.text = text;
        return this;
    }

    public Color color() { return color; }

    public LabelWidget color(Color color)
    {
        this.color = color;
        return this;
    }
}
