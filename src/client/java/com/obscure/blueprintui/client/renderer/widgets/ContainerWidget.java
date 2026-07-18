package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.math.Bounds;
import com.obscure.blueprintui.client.renderer.math.Insets;
import com.obscure.blueprintui.client.renderer.math.Size;
import com.obscure.blueprintui.client.renderer.widgets.abstracts.ParentWidget;

import java.util.List;

public abstract class ContainerWidget<T extends ContainerWidget<T>> extends ParentWidget<T>
{
    private JustifyContent justifyContent = JustifyContent.START;
    private AlignItems alignItems = AlignItems.START;
    private int gap = 0;

    @Override
    public Size measure() { return FlexLayout.create(this).measure(); }

    @Override
    public void layoutChildren() { FlexLayout.create(this).layout(); }

    /* GETTERS & SETTERS */

    public JustifyContent justifyContent() { return justifyContent; }

    public AlignItems alignItems() { return alignItems; }

    public int gap() { return gap; }

    public T justifyContent(JustifyContent justifyContent)
    {
        this.justifyContent = justifyContent;
        return self();
    }

    public T alignItems(AlignItems alignItems)
    {
        this.alignItems = alignItems;
        return self();
    }

    public T gap(int gap)
    {
        this.gap = gap;
        return self();
    }

    /* AXIS */

    protected abstract int alongMain(int horizontal, int vertical);

    protected abstract int alongCross(int horizontal, int vertical);

    protected abstract Size sizeOf(int main, int cross);

    protected abstract void applyBounds(Bounds bounds, int mainStart, int crossStart, int mainSize, int crossSize);

    /* LAYOUT */

    public enum AlignItems
    {
        START,
        CENTER,
        END,
        STRETCH
    }

    public enum JustifyContent
    {
        START,
        CENTER,
        END,
        SPACE_BETWEEN,
        SPACE_AROUND,
        SPACE_EVENLY
    }

    private record FlexLayout(ContainerWidget<?> container)
    {
        private static FlexLayout create(ContainerWidget<?> container) { return new FlexLayout(container); }

        private Size measure()
        {
            List<Widget<?>> children = container.children();

            int main = 0;
            int cross = 0;

            for (Widget<?> child : children)
            {
                Size size = child.prefferredSize();
                Insets margin = child.getMargin();
                // add size for each widget
                main += mainStartInsets(margin) + mainLength(size) + mainEndInsets(margin);
                // track max size of cross axis
                cross = Math.max(cross, crossStartInsets(margin) + crossLength(size) + crossEndInsets(margin));
            }

            // spacing between children
            if (children.size() > 1) main += container.gap() * (children.size() - 1);

            return container.sizeOf(main, cross);
        }

        private void layout()
        {
            List<Widget<?>> children = container.children();

            int innerX = container.getContentX();
            int innerY = container.getContentY();
            int innerWidth = container.getContentWidth();
            int innerHeight = container.getContentHeight();

            int availableMain = container.alongMain(innerWidth, innerHeight);
            int availableCross = container.alongCross(innerWidth, innerHeight);

            int childCount = children.size();
            Size[] childSizes = new Size[childCount];
            int[] childMainSizes = new int[childCount];

            int contentMain = collectMeasurements(children, childSizes, childMainSizes);
            distributeGrow(children, availableMain, childMainSizes, contentMain);
            positionChildren(
                    children,
                    innerX,
                    innerY,
                    availableMain,
                    availableCross,
                    childSizes,
                    childMainSizes,
                    contentMain
            );
        }

        /* HELPERS */

        private int collectMeasurements(List<Widget<?>> children, Size[] refChildSizes, int[] refChildMainSizes)
        {
            int contentMain = 0;

            for (int i = 0; i < children.size(); i++)
            {
                Widget<?> child = children.get(i);

                // put into reference the children sizes
                refChildSizes[i] = child.prefferredSize();
                refChildMainSizes[i] = mainLength(refChildSizes[i]);

                // calculate the size along the main axis
                Insets margin = child.getMargin();
                contentMain += mainStartInsets(margin) + refChildMainSizes[i] + mainEndInsets(margin);
            }

            // spacing between children
            if (children.size() > 1) contentMain += container.gap() * (children.size() - 1);

            return contentMain;
        }

        private void distributeGrow(List<Widget<?>> children, int availableMain, int[] childMainSizes, int contentMain)
        {
            int totalGrow = 0;
            for (Widget<?> child : children) totalGrow += child.getGrow();

            // space that may be distributed
            int freeSpace = availableMain - contentMain;

            if (freeSpace <= 0 || totalGrow == 0) return;

            int remaining = freeSpace;
            int usedGrow = 0;

            // Divide the remaining space according to each child's grow weight.
            for (int i = 0; i < children.size(); i++)
            {
                int grow = children.get(i).getGrow();

                // default size
                if (grow <= 0) continue;

                usedGrow += grow;

                // TODO:
                int share = usedGrow == totalGrow ? remaining : (int) ((long) freeSpace * grow / totalGrow);
                remaining -= share;
                childMainSizes[i] = clampMain(children.get(i), childMainSizes[i] + share);
            }
        }

        private void positionChildren(List<Widget<?>> children, int innerX, int innerY, int availableMain,
                                      int availableCross, Size[] childSizes, int[] childMainSizes, int contentMain)
        {
            int count = children.size();
            int free = Math.max(0, availableMain - contentMain);

            // justification offsets
            int leading = computeLeadingSpace(free, count);
            int spacing = computeSpacing(free, count);

            // starting points
            int mainOrigin = container.alongMain(innerX, innerY) + leading;
            int crossOrigin = container.alongCross(innerX, innerY);

            int cursor = mainOrigin;

            for (int i = 0; i < count; i++)
            {
                Widget<?> child = children.get(i);

                Insets margin = child.getMargin();

                int childMain = childMainSizes[i];
                int childCross = crossLength(childSizes[i]);

                // stretch the child across the cross axis
                if (container.alignItems() == AlignItems.STRETCH)
                {
                    childCross = clampCross(child, availableCross - crossStartInsets(margin) - crossEndInsets(margin));
                }

                int outerCross = childCross + crossStartInsets(margin) + crossEndInsets(margin);

                // position the child across the cross axis
                int crossPos = switch (container.alignItems())
                {
                    case START, STRETCH -> crossOrigin + crossStartInsets(margin);

                    case CENTER -> crossOrigin + (availableCross - outerCross) / 2 + crossStartInsets(margin);

                    case END -> crossOrigin + availableCross - outerCross + crossStartInsets(margin);
                };

                // position the child across the main axis
                int mainPos = cursor + mainStartInsets(margin);

                container.applyBounds(child.getBounds(), mainPos, crossPos, childMain, childCross);

                // recursively bounds
                child.layoutChildren();

                // advance cursor
                cursor += mainStartInsets(margin) + childMain + mainEndInsets(margin) + spacing;
            }
        }

        /* LAYOUT HELPERS */

        private int computeLeadingSpace(int free, int count)
        {
            return switch (container.justifyContent())
            {
                case START, SPACE_BETWEEN -> 0;
                case CENTER -> free / 2;
                case END -> free;
                case SPACE_AROUND -> count == 0 ? 0 : (free / count) / 2;
                case SPACE_EVENLY -> free / (count + 1);
            };
        }

        private int computeSpacing(int free, int count)
        {
            int gap = container.gap();
            return switch (container.justifyContent())
            {
                case START, CENTER, END -> gap;
                case SPACE_BETWEEN -> gap + (count > 1 ? free / (count - 1) : 0);
                case SPACE_AROUND -> gap + (count == 0 ? 0 : free / count);
                case SPACE_EVENLY -> gap + free / (count + 1);
            };
        }

        private int clampMain(Widget<?> child, int value)
        {
            return Math.clamp(
                    value,
                    container.alongMain(child.getMinWidth(), child.getMinHeight()),
                    container.alongMain(child.getMaxWidth(), child.getMaxHeight())
            );
        }

        private int clampCross(Widget<?> child, int value)
        {
            return Math.clamp(
                    value,
                    container.alongCross(child.getMinWidth(), child.getMinHeight()),
                    container.alongCross(child.getMaxWidth(), child.getMaxHeight())
            );
        }

        private int mainStartInsets(Insets insets) { return container.alongMain(insets.left(), insets.top()); }

        private int mainLength(Size size) { return container.alongMain(size.width(), size.height()); }

        private int mainEndInsets(Insets insets) { return container.alongMain(insets.right(), insets.bottom()); }

        private int crossStartInsets(Insets insets) { return container.alongCross(insets.left(), insets.top()); }

        private int crossLength(Size size) { return container.alongCross(size.width(), size.height()); }

        private int crossEndInsets(Insets insets) { return container.alongCross(insets.right(), insets.bottom()); }
    }
}
