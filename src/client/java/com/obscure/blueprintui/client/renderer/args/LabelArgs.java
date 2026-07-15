package com.obscure.blueprintui.client.renderer.args;

import com.obscure.blueprintui.client.renderer.abstracts.WidgetArgs;
import com.obscure.blueprintui.client.utils.Color;

public final class LabelArgs extends WidgetArgs<LabelArgs>
{
    private String text;
    private Color color = Color.WHITE;

    /* BUILDER */

    private LabelArgs() { super(); }

    public static LabelArgs builder()
    {
        return new LabelArgs();
    }

    /* GETTERS & SETTERS */

    public String getText() { return text; }

    public Color getColor() { return color; }

    public LabelArgs setText(String text)
    {
        this.text = text;
        return this;
    }

    public LabelArgs setColor(Color color)
    {
        this.color = color;
        return this;
    }
}
