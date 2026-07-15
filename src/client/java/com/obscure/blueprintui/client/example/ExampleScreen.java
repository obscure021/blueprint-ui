package com.obscure.blueprintui.client.example;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.args.ContainerArgs;
import com.obscure.blueprintui.client.renderer.args.LabelArgs;
import com.obscure.blueprintui.client.utils.Color;
import net.minecraft.network.chat.Component;

import static com.obscure.blueprintui.client.renderer.widgets.Widgets.Container;
import static com.obscure.blueprintui.client.renderer.widgets.Widgets.Label;

public class ExampleScreen extends BlueprintScreen
{
    public ExampleScreen() { super(Component.literal("Example")); }

    @Override
    protected Widget<?> root()
    {
        //@formatter:off
        return Container(
                ContainerArgs.builder(),
                Label(
                        LabelArgs.builder()
                                .setText("test")
                                .setColor(Color.CYAN)
                ),
                Label(
                        LabelArgs.builder()
                                .setY(20)
                                .setText("second")
                                .setColor(Color.CYAN)
                )
        );
        //@formatter:on
    }
}
