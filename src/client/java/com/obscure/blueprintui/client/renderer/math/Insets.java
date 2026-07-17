package com.obscure.blueprintui.client.renderer.math;

public final class Insets
{
    public static final Insets ZERO = new Insets(0, 0, 0, 0);
    private final int top;
    private final int bottom;
    private final int right;
    private final int left;

    private Insets(int top, int bottom, int right, int left)
    {
        this.top = top;
        this.bottom = bottom;
        this.right = right;
        this.left = left;
    }

    /* GETTERS */

    public int top() { return top; }

    public int right() { return right; }

    public int bottom() { return bottom; }

    public int left() { return left; }

    /* HELPERS */

    public int calcHorizontal() { return left + right; }

    public int calcVertical() { return top + bottom; }

    /* FACTORY */

    public static Insets from(int top, int bottom, int right, int left)
    {
        return new Insets(top, bottom, right, left);
    }

    public static Insets from(int horizontal, int vertical)
    {
        return from(vertical, vertical, horizontal, horizontal);
    }

    public static Insets from(int value) { return from(value, value); }
}
