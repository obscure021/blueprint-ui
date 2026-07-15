package com.obscure.blueprintui.client.example;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.args.LabelArgs;
import com.obscure.blueprintui.client.utils.Color;
import net.minecraft.network.chat.Component;

import static com.obscure.blueprintui.client.renderer.widgets.Widgets.Label;

public class ExampleScreen extends BlueprintScreen
{
    public ExampleScreen() { super(Component.literal("Example")); }

    @Override
    protected Widget<?> root()
    {
        return Label(LabelArgs.builder().setText("test").setColor(Color.CYAN));
    }
}
