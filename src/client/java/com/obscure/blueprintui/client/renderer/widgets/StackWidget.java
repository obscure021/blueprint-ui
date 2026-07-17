package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.math.Bounds;
import com.obscure.blueprintui.client.renderer.math.Insets;
import com.obscure.blueprintui.client.renderer.math.Size;
import com.obscure.blueprintui.client.utils.Color;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StackWidget extends Widget<StackWidget>
{
    private final List<Widget<?>> children = new ArrayList<>();

    private Alignment alignment = Alignment.TOP_LEFT;
    private Fit fit = Fit.LOOSE;
    private Color color = Color.TRANSPARENT;

    @Override
    public void mount(BlueprintScreen screen, Widget<?> parent)
    {
        super.mount(screen, parent);
        this.children.forEach(child -> child.mount(screen, this));
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.fill(
                getBounds().getX(),
                getBounds().getY(),
                getBounds().getX() + getBounds().getWidth(),
                getBounds().getY() + getBounds().getHeight(),
                color().asInt()
        );
        this.children.forEach(child -> child.render(graphics, mouseX, mouseY, delta));
    }

    @Override
    public Size measure()
    {
        int width = 0;
        int height = 0;

        for (Widget<?> child : children)
        {
            Size size = child.prefferredSize();
            Insets margin = child.getMargin();
            // the stack is as large as its biggest child
            width = Math.max(width, size.width() + margin.calcHorizontal());
            height = Math.max(height, size.height() + margin.calcVertical());
        }

        return new Size(width, height);
    }

    @Override
    public void layoutChildren()
    {
        int innerX = getContentX();
        int innerY = getContentY();
        int innerWidth = getContentWidth();
        int innerHeight = getContentHeight();

        for (Widget<?> child : children)
        {
            Insets margin = child.getMargin();

            int availWidth = Math.max(0, innerWidth - margin.calcHorizontal());
            int availHeight = Math.max(0, innerHeight - margin.calcVertical());

            int childWidth;
            int childHeight;

            if (fit == Fit.EXPAND)
            {
                childWidth = Math.clamp(availWidth, child.getMinWidth(), child.getMaxWidth());
                childHeight = Math.clamp(availHeight, child.getMinHeight(), child.getMaxHeight());
            }
            else
            {
                Size preferred = child.prefferredSize();
                childWidth = preferred.width();
                childHeight = preferred.height();
            }

            // anchor factor: 0 = start, 1 = center, 2 = end
            int x = innerX + margin.left() + (availWidth - childWidth) * alignment.horizontal() / 2;
            int y = innerY + margin.top() + (availHeight - childHeight) * alignment.vertical() / 2;

            Bounds bounds = child.getBounds();
            bounds.setX(x).setY(y).setWidth(childWidth).setHeight(childHeight);

            child.layoutChildren();
        }
    }

    /* INPUT */

    @Override
    public boolean mouseClicked(MouseButtonEvent event)
    {
        // topmost child (painted last) gets first refusal of the click
        for (int i = children.size() - 1; i >= 0; i--)
        {
            if (children.get(i).mouseClicked(event)) return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        for (int i = children.size() - 1; i >= 0; i--)
        {
            if (children.get(i).mouseReleased(event)) return true;
        }
        return false;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY)
    {
        this.children.forEach(child -> child.mouseMoved(mouseX, mouseY));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        for (int i = children.size() - 1; i >= 0; i--)
        {
            if (children.get(i).mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.keyPressed(event)) return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.keyReleased(event)) return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.charTyped(event)) return true;
        }
        return false;
    }

    /* GETTERS & SETTERS */

    public List<Widget<?>> children() { return children; }

    public Alignment alignment() { return alignment; }

    public Fit fit() { return fit; }

    public Color color() { return color; }

    public StackWidget children(Widget<?>... children)
    {
        Collections.addAll(this.children, children);
        return this;
    }

    public StackWidget alignment(Alignment alignment)
    {
        this.alignment = alignment;
        return this;
    }

    public StackWidget fit(Fit fit)
    {
        this.fit = fit;
        return this;
    }

    public StackWidget color(Color color)
    {
        this.color = color;
        return this;
    }

    /* HELPERS */

    public enum Fit
    {
        /// Each child keeps its own preferred size.
        LOOSE,
        /// Each child is stretched to fill the stack.
        EXPAND
    }

    public enum Alignment
    {
        TOP_LEFT(0, 0),
        TOP_CENTER(1, 0),
        TOP_RIGHT(2, 0),
        CENTER_LEFT(0, 1),
        CENTER(1, 1),
        CENTER_RIGHT(2, 1),
        BOTTOM_LEFT(0, 2),
        BOTTOM_CENTER(1, 2),
        BOTTOM_RIGHT(2, 2);

        private final int horizontal;
        private final int vertical;

        Alignment(int horizontal, int vertical)
        {
            this.horizontal = horizontal;
            this.vertical = vertical;
        }

        public int horizontal() { return horizontal; }

        public int vertical() { return vertical; }
    }
}
