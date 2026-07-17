package com.obscure.blueprintui.client.example;

import com.obscure.blueprintui.client.renderer.abstracts.BlueprintScreen;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.math.Insets;
import com.obscure.blueprintui.client.renderer.widgets.ContainerWidget.AlignItems;
import com.obscure.blueprintui.client.renderer.widgets.ContainerWidget.Direction;
import com.obscure.blueprintui.client.renderer.widgets.ContainerWidget.JustifyContent;
import com.obscure.blueprintui.client.utils.Color;
import net.minecraft.network.chat.Component;

import static com.obscure.blueprintui.client.renderer.widgets.Widgets.*;

public class ExampleScreen extends BlueprintScreen
{
    private int counter = 0;

    public ExampleScreen() { super(Component.literal("Example")); }

    @Override
    protected Widget<?> root()
    {
        //@formatter:off
        return Container()
                .direction(Direction.COLUMN)
                .justifyContent(JustifyContent.CENTER)
                .alignItems(AlignItems.CENTER)
                .children(
                        Label()
                            .text(String.valueOf(counter))
                            .padding(Insets.from(8, 2))
                            .textColor(Color.YELLOW)
                            .drawShadow(false)
                            .backgroundColor(Color.RED), //
                        Container()
                            .direction(Direction.ROW).children(
                                Button()
                                    .text("Increment")
                                    .onPress(() -> {
                                        counter++;
                                        rebuild();
                                    }), //
                                Button()
                                    .text("Disabled")
                                    .enabled(false)
                                    .margin(Insets.from(8, 0, 0, 0))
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

return Container
    .direction(Direction.Row)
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
