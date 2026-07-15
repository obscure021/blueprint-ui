package com.obscure.blueprintui.client.utils;

public final class Color
{
    private final int argb;

    public Color(int r, int g, int b, int a)
    {
        if ((r | g | b | a) < 0 || r > 255 || g > 255 || b > 255 || a > 255)
        { throw new IllegalArgumentException("Color components must be between 0 and 255."); }

        this.argb = (a << 24) | (r << 16) | (g << 8) | b;
    }

    public int asInt()
    {
        return argb;
    }

    /* CONSTANTS */

    public static final Color TRANSPARENT = new Color(0, 0, 0, 0);

    public static final Color BLACK = new Color(0, 0, 0, 255);
    public static final Color WHITE = new Color(255, 255, 255, 255);

    public static final Color RED = new Color(255, 0, 0, 255);
    public static final Color GREEN = new Color(0, 255, 0, 255);
    public static final Color BLUE = new Color(0, 0, 255, 255);

    public static final Color YELLOW = new Color(255, 255, 0, 255);
    public static final Color CYAN = new Color(0, 255, 255, 255);
    public static final Color MAGENTA = new Color(255, 0, 255, 255);

    public static final Color GRAY = new Color(128, 128, 128, 255);
    public static final Color LIGHT_GRAY = new Color(192, 192, 192, 255);
    public static final Color DARK_GRAY = new Color(64, 64, 64, 255);

    public static final Color ORANGE = new Color(255, 165, 0, 255);
    public static final Color PINK = new Color(255, 192, 203, 255);
    public static final Color PURPLE = new Color(128, 0, 128, 255);
    public static final Color BROWN = new Color(165, 42, 42, 255);
}
