package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.math.Bounds;
import com.obscure.blueprintui.client.renderer.math.Size;

public class ColumnWidget extends ContainerWidget<ColumnWidget>
{
    @Override
    protected int alongMain(int horizontal, int vertical) { return vertical; }

    @Override
    protected int alongCross(int horizontal, int vertical) { return horizontal; }

    @Override
    protected Size sizeOf(int main, int cross) { return new Size(cross, main); }

    @Override
    protected void applyBounds(Bounds bounds, int mainStart, int crossStart, int mainSize, int crossSize)
    {
        bounds.setX(crossStart).setY(mainStart).setWidth(crossSize).setHeight(mainSize);
    }
}
