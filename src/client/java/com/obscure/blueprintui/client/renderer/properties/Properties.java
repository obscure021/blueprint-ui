package com.obscure.blueprintui.client.renderer.properties;

import com.obscure.blueprintui.client.renderer.properties.PositionProperty.PositionVector;

public class Properties
{
    public static TextProperty text(String text) { return new TextProperty().set(text); }

    public static PositionProperty position(int x, int y)
    {
        return new PositionProperty().set(new PositionVector(x, y));
    }
}
