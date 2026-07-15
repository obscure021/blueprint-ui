package com.obscure.blueprintui.client.renderer.properties;

import com.obscure.blueprintui.client.renderer.abstracts.Property;
import com.obscure.blueprintui.client.renderer.properties.PositionProperty.PositionVector;

public class PositionProperty extends Property<PositionVector, PositionProperty>
{
    public record PositionVector(int x, int y) { }
}

