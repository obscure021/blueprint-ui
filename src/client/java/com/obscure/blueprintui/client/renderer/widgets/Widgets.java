package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.args.ContainerArgs;
import com.obscure.blueprintui.client.renderer.args.LabelArgs;

public class Widgets
{
    public static LabelWidget Label(LabelArgs args) { return new LabelWidget(args); }

    public static ContainerWidget Container(ContainerArgs args, Widget<?>... children)
    {
        return new ContainerWidget(args, children);
    }
}
