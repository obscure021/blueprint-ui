package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Property;
import com.obscure.blueprintui.client.renderer.properties.PositionProperty;
import com.obscure.blueprintui.client.renderer.properties.TextProperty;

public class Widgets
{
    public static LabelWidget Label(TextProperty textProperty, PositionProperty positionProperty,
                                    Property<?, ?>... props)
    {
        return new LabelWidget(textProperty, positionProperty, props);
    }
}
