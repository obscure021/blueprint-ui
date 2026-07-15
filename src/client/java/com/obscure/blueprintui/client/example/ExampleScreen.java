package com.obscure.blueprintui.client.example;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import net.minecraft.network.chat.Component;

import static com.obscure.blueprintui.client.renderer.properties.Properties.position;
import static com.obscure.blueprintui.client.renderer.properties.Properties.text;
import static com.obscure.blueprintui.client.renderer.widgets.Widgets.Label;

public class ExampleScreen extends BlueprintScreen
{
    public ExampleScreen() { super(Component.literal("Example")); }

    @Override
    protected Widget root()
    {
        return Label(
                text("text"),
                position(10, 20)
        );
    }
}
