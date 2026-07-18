package com.obscure.blueprintui.example;

import com.obscure.blueprintui.client.ui.core.BlueprintScreen;
import com.obscure.blueprintui.client.ui.core.Widget;
import com.obscure.blueprintui.client.ui.geometry.Insets;
import com.obscure.blueprintui.client.ui.widgets.ContainerWidget.AlignItems;
import com.obscure.blueprintui.client.ui.widgets.ContainerWidget.JustifyContent;
import com.obscure.blueprintui.client.util.Color;
import net.minecraft.network.chat.Component;

import static com.obscure.blueprintui.client.ui.widgets.Widgets.*;

public class ExampleScreen extends BlueprintScreen
{
    private int counter = 0;

    public ExampleScreen() { super(Component.literal("Example")); }

    @Override
    protected Widget<?> root()
    {
        //@formatter:off
        return Column()
                .justifyContent(JustifyContent.CENTER)
                .alignItems(AlignItems.CENTER)
                .children(
                    Label()
                        .text(String.valueOf(counter))
                        .padding(Insets.from(8, 2))
                        .textColor(Color.YELLOW)
                        .drawShadow(false)
                        .backgroundColor(Color.RED),
                    Row()
                        .margin(Insets.from(8, 0,0,0))
                        .gap(8)
                        .children(
                            Button()
                                .width(50)
                                .text("Add")
                                .onPress(() -> {
                                    counter++;
                                    rebuild();
                                }),
                            Button()
                                .width(50)
                                .text("Reset")
                                .enabled(counter > 0)
                                .onPress(() -> {
                                    counter = 0;
                                    rebuild();
                                })
                    )
                );
        //@formatter:on
    }
}
/*
REFERENCE:

return Widget
    .arg1(...)
    .arg2(...)
    .margin(1, 1, 1, 1)
    .padding(2, 2, 2, 2)

return Row
    .children(
        Label
            .text("test")
            .textColor(Color.CYAN),
        Label
            .text("second")
            .textColor(Color.RED)
            .margin(1)
    );
*/
