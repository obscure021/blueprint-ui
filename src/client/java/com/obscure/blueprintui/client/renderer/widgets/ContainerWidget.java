package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ContainerWidget extends Widget<ContainerWidget>
{
    private final List<Widget<?>> children = new ArrayList<>();

    private Direction direction = Direction.COLUMN;

    public ContainerWidget(Widget<?>... children) { children(children); }

    @Override
    public void mount(BlueprintScreen screen, Widget<?> parent)
    {
        super.mount(screen, parent);
        this.children.forEach(child -> child.mount(screen, this));
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        this.children.forEach((a) -> a.render(graphics, mouseX, mouseY, delta));
    }

    @Override
    public Size measure()
    {
        int main = 0;
        int cross = 0;

        for (Widget<?> child : children)
        {
            Size size = child.measure();
            main += mainAxis(size);
            cross = Math.max(cross, crossAxis(size));
        }

        Size size = direction == Direction.ROW ? new Size(main, cross) : new Size(cross, main);
        getLayout().setWidth(size.width()).setHeight(size.height());
        return size;
    }

    @Override
    public Layout layout()
    {
        int x = getLayout().getX();
        int y = getLayout().getY();
        int cursor = direction == Direction.ROW ? x : y;

        for (Widget<?> child : children)
        {
            Size size = child.measure();
            Layout childLayout = child.getLayout();

            if (direction == Direction.ROW)
            {
                childLayout.setX(cursor).setY(y);
                cursor += size.width();
            }
            else
            {
                childLayout.setX(x).setY(cursor);
                cursor += size.height();
            }

            childLayout.setWidth(size.width()).setHeight(size.height());
            child.layout();
        }

        return getLayout();
    }

    private int mainAxis(Size size) { return direction == Direction.ROW ? size.width() : size.height(); }

    private int crossAxis(Size size) { return direction == Direction.ROW ? size.height() : size.width(); }

    /* GETTERS & SETTERS */

    public List<Widget<?>> children() { return children; }

    public Direction direction() { return direction; }

    public ContainerWidget children(Widget<?>... children)
    {
        Collections.addAll(this.children, children);
        return this;
    }
    
    public ContainerWidget direction(Direction direction)
    {
        this.direction = direction;
        return this;
    }
}
