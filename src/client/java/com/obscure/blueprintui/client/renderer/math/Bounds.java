package com.obscure.blueprintui.client.renderer.math;

public final class Bounds
{
    private int x;
    private int y;
    private int width;
    private int height;

    public int getX() { return x; }

    public int getY() { return y; }

    public int getWidth() { return width; }

    public int getHeight() { return height; }

    public Bounds setX(int x)
    {
        this.x = x;
        return this;
    }

    public Bounds setY(int y)
    {
        this.y = y;
        return this;
    }

    public Bounds setWidth(int width)
    {
        this.width = width;
        return this;
    }

    public Bounds setHeight(int height)
    {
        this.height = height;
        return this;
    }
}
