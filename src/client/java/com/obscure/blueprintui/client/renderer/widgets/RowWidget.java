package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.math.Bounds;
import com.obscure.blueprintui.client.renderer.math.Size;

public class RowWidget extends ContainerWidget<RowWidget>
{
    @Override
    protected int alongMain(int horizontal, int vertical) { return horizontal; }

    @Override
    protected int alongCross(int horizontal, int vertical) { return vertical; }

    @Override
    protected Size sizeOf(int main, int cross) { return new Size(main, cross); }

    @Override
    protected void applyBounds(Bounds bounds, int mainStart, int crossStart, int mainSize, int crossSize)
    {
        bounds.setX(mainStart).setY(crossStart).setWidth(mainSize).setHeight(crossSize);
    }
}
