package com.obscure.blueprintui.client.renderer.math;

public record Size(int width, int height)
{
    public static final Size ZERO = new Size(0, 0);
}
