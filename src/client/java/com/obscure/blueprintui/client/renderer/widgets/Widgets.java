package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;

public class Widgets
{
    public static LabelWidget Label() { return new LabelWidget(); }

    public static ContainerWidget Container(Widget<?>... children) { return new ContainerWidget(children); }
}
