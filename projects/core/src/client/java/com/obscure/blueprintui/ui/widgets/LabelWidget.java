package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.ui.annotations.RegisterWidget;
import com.obscure.blueprintui.ui.core.Widget;
import com.obscure.blueprintui.ui.geometry.Size;
import com.obscure.blueprintui.util.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

@RegisterWidget
public class LabelWidget extends Widget<LabelWidget>
{
    private String text;
    private Color textColor = Color.BLACK;
    private Color backgroundColor = Color.TRANSPARENT;
    private boolean drawShadow = true;

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.fill(
                getBounds().getX(),
                getBounds().getY(),
                getBounds().getX() + getBounds().getWidth(),
                getBounds().getY() + getBounds().getHeight(),
                backgroundColor().asInt()
        );
        graphics.text(
                Minecraft.getInstance().font,
                text(),
                getContentX(),
                getContentY(),
                textColor().asInt(),
                drawShadow()
        );
    }

    @Override
    public Size measure()
    {
        return new Size(Minecraft.getInstance().font.width(text), Minecraft.getInstance().font.lineHeight);
    }

    /* GETTERS & SETTERS */

    public String text() { return text; }

    public Color textColor() { return textColor; }

    public Color backgroundColor() { return backgroundColor; }

    public boolean drawShadow() { return drawShadow; }

    public LabelWidget text(String text)
    {
        this.text = text;
        return this;
    }

    public LabelWidget textColor(Color textColor)
    {
        this.textColor = textColor;
        return this;
    }

    public LabelWidget backgroundColor(Color backgroundColor)
    {
        this.backgroundColor = backgroundColor;
        return this;
    }

    public LabelWidget drawShadow(boolean drawShadow)
    {
        this.drawShadow = drawShadow;
        return this;
    }
}
