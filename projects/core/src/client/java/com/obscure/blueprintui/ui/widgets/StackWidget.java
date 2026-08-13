package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.ui.annotations.RegisterWidget;
import com.obscure.blueprintui.ui.widgets.abstracts.ParentWidget;
import com.obscure.blueprintui.ui.core.Widget;
import com.obscure.blueprintui.ui.geometry.Bounds;
import com.obscure.blueprintui.ui.geometry.Insets;
import com.obscure.blueprintui.ui.geometry.Size;

import java.util.List;

@RegisterWidget
public class StackWidget extends ParentWidget<StackWidget>
{
    private Alignment alignment = Alignment.TOP_LEFT;
    private Fit fit = Fit.LOOSE;

    @Override
    public Size measure()
    {
        int width = 0;
        int height = 0;

        for (Widget<?> child : children())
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

        for (Widget<?> child : children())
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
    protected List<Widget<?>> hitTestOrder()
    {
        // topmost child (painted last) gets first refusal of pointer events
        return children().reversed();
    }

    /* GETTERS & SETTERS */

    public Alignment alignment() { return alignment; }

    public Fit fit() { return fit; }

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
