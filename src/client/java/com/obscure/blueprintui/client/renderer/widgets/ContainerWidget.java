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

public abstract class ContainerWidget<T extends ContainerWidget<T>> extends Widget<T>
{
    private final List<Widget<?>> children = new ArrayList<>();

    private JustifyContent justifyContent = JustifyContent.START;
    private AlignItems alignItems = AlignItems.START;
    private int gap = 0;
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
        this.children.forEach((a) -> a.render(graphics, mouseX, mouseY, delta));
    }

    @Override
    public Size measure()
    {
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
        if (children.size() > 1) main += gap * (children.size() - 1);

        return sizeOf(main, cross);
    }

    /* LAYOUT */

    @Override
    public void layoutChildren()
    {
        int innerX = getContentX();
        int innerY = getContentY();
        int innerWidth = getContentWidth();
        int innerHeight = getContentHeight();

        int availableMain = alongMain(innerWidth, innerHeight);
        int availableCross = alongCross(innerWidth, innerHeight);

        int childCount = children.size();
        Size[] childSizes = new Size[childCount];
        int[] childMainSizes = new int[childCount];

        int contentMain = collectMeasurements(childSizes, childMainSizes);
        distributeGrow(availableMain, childMainSizes, contentMain);
        positionChildren(innerX, innerY, availableMain, availableCross, childSizes, childMainSizes, contentMain);
    }

    private int collectMeasurements(Size[] refChildSizes, int[] refChildMainSizes)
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
        if (children.size() > 1) contentMain += gap * (children.size() - 1);

        return contentMain;
    }

    private void distributeGrow(int availableMain, int[] childMainSizes, int contentMain)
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

    private void positionChildren(int innerX, int innerY, int availableMain, int availableCross, Size[] childSizes,
                                  int[] childMainSizes, int contentMain)
    {
        int free = Math.max(0, availableMain - contentMain);

        // justification offsets
        int leading = computeLeadingSpace(free);
        int spacing = computeSpacing(free);

        // starting points
        int mainOrigin = alongMain(innerX, innerY) + leading;
        int crossOrigin = alongCross(innerX, innerY);

        int cursor = mainOrigin;

        for (int i = 0; i < children.size(); i++)
        {
            Widget<?> child = children.get(i);

            Insets margin = child.getMargin();

            int childMain = childMainSizes[i];
            int childCross = crossLength(childSizes[i]);

            // stretch the child across the cross axis
            if (alignItems == AlignItems.STRETCH)
            {
                childCross = clampCross(child, availableCross - crossStartInsets(margin) - crossEndInsets(margin));
            }

            int outerCross = childCross + crossStartInsets(margin) + crossEndInsets(margin);

            // position the child across the cross axis
            int crossPos = switch (alignItems)
            {
                case START, STRETCH -> crossOrigin + crossStartInsets(margin);

                case CENTER -> crossOrigin + (availableCross - outerCross) / 2 + crossStartInsets(margin);

                case END -> crossOrigin + availableCross - outerCross + crossStartInsets(margin);
            };

            // position the child across the main axis
            int mainPos = cursor + mainStartInsets(margin);

            applyBounds(child.getBounds(), mainPos, crossPos, childMain, childCross);

            // recursively bounds
            child.layoutChildren();

            // advance cursor
            cursor += mainStartInsets(margin) + childMain + mainEndInsets(margin) + spacing;
        }
    }

    /* LAYOUT HELPERS */

    private int computeLeadingSpace(int free)
    {
        return switch (justifyContent)
        {
            case START, SPACE_BETWEEN -> 0;
            case CENTER -> free / 2;
            case END -> free;
            case SPACE_AROUND -> children.isEmpty() ? 0 : (free / children.size()) / 2;
            case SPACE_EVENLY -> free / (children.size() + 1);
        };
    }

    private int computeSpacing(int free)
    {
        return switch (justifyContent)
        {
            case START, CENTER, END -> gap;
            case SPACE_BETWEEN -> gap + (children.size() > 1 ? free / (children.size() - 1) : 0);
            case SPACE_AROUND -> gap + (children.isEmpty() ? 0 : free / children.size());
            case SPACE_EVENLY -> gap + free / (children.size() + 1);
        };
    }

    private int clampMain(Widget<?> child, int value)
    {
        return Math.clamp(
                value,
                alongMain(child.getMinWidth(), child.getMinHeight()),
                alongMain(child.getMaxWidth(), child.getMaxHeight())
        );
    }

    private int clampCross(Widget<?> child, int value)
    {
        return Math.clamp(
                value,
                alongCross(child.getMinWidth(), child.getMinHeight()),
                alongCross(child.getMaxWidth(), child.getMaxHeight())
        );
    }

    private int mainStartInsets(Insets insets) { return alongMain(insets.left(), insets.top()); }

    private int mainLength(Size size) { return alongMain(size.width(), size.height()); }

    private int mainEndInsets(Insets insets) { return alongMain(insets.right(), insets.bottom()); }

    private int crossStartInsets(Insets insets) { return alongCross(insets.left(), insets.top()); }

    private int crossLength(Size size) { return alongCross(size.width(), size.height()); }

    private int crossEndInsets(Insets insets) { return alongCross(insets.right(), insets.bottom()); }

    /* INPUT */

    @Override
    public boolean mouseClicked(MouseButtonEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.mouseClicked(event)) return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        for (Widget<?> child : children)
        {
            if (child.mouseReleased(event)) return true;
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
        for (Widget<?> child : children)
        {
            if (child.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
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

    public JustifyContent justifyContent() { return justifyContent; }

    public AlignItems alignItems() { return alignItems; }

    public int gap() { return gap; }

    public Color color() { return color; }

    public T children(Widget<?>... children)
    {
        Collections.addAll(this.children, children);
        return self();
    }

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

    public T color(Color color)
    {
        this.color = color;
        return self();
    }

    /* AXIS */

    protected abstract int alongMain(int horizontal, int vertical);

    protected abstract int alongCross(int horizontal, int vertical);

    protected abstract Size sizeOf(int main, int cross);

    protected abstract void applyBounds(Bounds bounds, int mainStart, int crossStart, int mainSize, int crossSize);

    /* HELPERS */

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
}
