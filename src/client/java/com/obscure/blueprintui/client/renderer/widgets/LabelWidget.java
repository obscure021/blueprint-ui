package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.args.LabelArgs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

public class LabelWidget extends Widget<LabelArgs>
{
    public LabelWidget(LabelArgs args)
    {
        super(args);
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.text(
                Minecraft.getInstance().font,
                getArgs().getText(),
                getArgs().getX(),
                getArgs().getY(),
                getArgs().getColor().asInt()
        );
    }
}
