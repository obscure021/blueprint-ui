package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.args.ContainerArgs;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class ContainerWidget extends Widget<ContainerArgs>
{
    private final List<Widget<?>> children;

    public ContainerWidget(ContainerArgs args, Widget<?>... children)
    {
        super(args);
        this.children = List.of(children);
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        this.children.forEach((a) -> a.render(graphics, mouseX, mouseY, delta));
    }
}
