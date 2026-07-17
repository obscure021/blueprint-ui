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

public class ContainerWidget extends Widget<ContainerWidget>
{
    private final List<Widget<?>> children = new ArrayList<>();

    private Direction direction = Direction.COLUMN;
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

        return direction == Direction.ROW ? new Size(main, cross) : new Size(cross, main);
    }

    @Override
    public void layoutChildren()
    {
        int innerX = getContentX();
        int innerY = getContentY();
        int innerWidth = getContentWidth();
        int innerHeight = getContentHeight();

        int availableMain = direction == Direction.ROW ? innerWidth : innerHeight;
        int availableCross = direction == Direction.ROW ? innerHeight : innerWidth;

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
        int mainOrigin = (direction == Direction.ROW ? innerX : innerY) + leading;
        int crossOrigin = direction == Direction.ROW ? innerY : innerX;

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

            Bounds bounds = child.getBounds();

            if (direction == Direction.ROW)
            {
                bounds.setX(mainPos).setY(crossPos).setWidth(childMain).setHeight(childCross);
            }
            else
            {
                bounds.setX(crossPos).setY(mainPos).setWidth(childCross).setHeight(childMain);
            }

            // recursively bounds
            child.layoutChildren();

            // advance cursor
            cursor += mainStartInsets(margin) + childMain + mainEndInsets(margin) + spacing;
        }
    }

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
        int min = direction == Direction.ROW ? child.getMinWidth() : child.getMinHeight();
        int max = direction == Direction.ROW ? child.getMaxWidth() : child.getMaxHeight();
        return Math.clamp(value, min, max);
    }

    private int clampCross(Widget<?> child, int value)
    {
        int min = direction == Direction.ROW ? child.getMinHeight() : child.getMinWidth();
        int max = direction == Direction.ROW ? child.getMaxHeight() : child.getMaxWidth();
        return Math.clamp(value, min, max);
    }

    private int mainStartInsets(Insets insets) { return direction == Direction.ROW ? insets.left() : insets.top(); }

    private int mainLength(Size size) { return direction == Direction.ROW ? size.width() : size.height(); }

    private int mainEndInsets(Insets insets) { return direction == Direction.ROW ? insets.right() : insets.bottom(); }

    private int crossStartInsets(Insets insets) { return direction == Direction.ROW ? insets.top() : insets.left(); }

    private int crossLength(Size size) { return direction == Direction.ROW ? size.height() : size.width(); }

    private int crossEndInsets(Insets insets) { return direction == Direction.ROW ? insets.bottom() : insets.right(); }

    /* GETTERS & SETTERS */

    public List<Widget<?>> children() { return children; }

    public Direction direction() { return direction; }

    public JustifyContent justifyContent() { return justifyContent; }

    public AlignItems alignItems() { return alignItems; }

    public int gap() { return gap; }

    public Color color() { return color; }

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

    public ContainerWidget justifyContent(JustifyContent justifyContent)
    {
        this.justifyContent = justifyContent;
        return this;
    }

    public ContainerWidget alignItems(AlignItems alignItems)
    {
        this.alignItems = alignItems;
        return this;
    }

    public ContainerWidget gap(int gap)
    {
        this.gap = gap;
        return this;
    }

    public ContainerWidget color(Color color)
    {
        this.color = color;
        return this;
    }

    /* HELPERS */

    public enum Direction
    {
        ROW,
        COLUMN
    }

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
