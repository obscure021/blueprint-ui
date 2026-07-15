package com.obscure.blueprintui.client.renderer.abstracts;

public abstract class WidgetArgs<T extends WidgetArgs<T>>
{
    protected WidgetArgs() { }

    private int x;
    private int y;

    /* GETTERS & SETTERS */

    public int getX() { return x; }

    public int getY() { return y; }

    @SuppressWarnings("unchecked")
    public T setX(int x)
    {
        this.x = x;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public T setY(int y)
    {
        this.y = y;
        return (T) this;
    }
}
