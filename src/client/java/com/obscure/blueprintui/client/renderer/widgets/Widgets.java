package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Property;

public class Widgets
{
    public static LabelWidget Label(Property<?, ?>... props) { return new LabelWidget(props); }
}
