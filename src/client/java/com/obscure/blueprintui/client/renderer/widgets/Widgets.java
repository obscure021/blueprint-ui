package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.args.LabelArgs;
import net.minecraft.world.level.block.state.properties.Property;

public class Widgets
{
    public static LabelWidget Label(LabelArgs args)
    {
        return new LabelWidget(args);
    }
}
