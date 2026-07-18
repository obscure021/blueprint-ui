package com.obscure.blueprintui.example;

import com.obscure.blueprintui.client.ui.core.BlueprintScreen;
import com.obscure.blueprintui.client.ui.core.Widget;
import com.obscure.blueprintui.client.ui.geometry.Insets;
import com.obscure.blueprintui.client.ui.widgets.ContainerWidget.AlignItems;
import com.obscure.blueprintui.client.ui.widgets.ContainerWidget.JustifyContent;
import com.obscure.blueprintui.client.ui.widgets.StackWidget.Alignment;
import com.obscure.blueprintui.client.util.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;
import org.lwjgl.glfw.GLFW;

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
                    Stack()
                        .color(Color.RED)
                        .width(60 + 8 + 60)
                        .alignment(Alignment.CENTER)
                        .children(
                            Label()
                                .text(String.valueOf(counter))
                                .margin(Insets.from(4))
                                .textColor(Color.YELLOW)
                                .drawShadow(false)
                        ),
                    Row()
                        .margin(Insets.from(8, 0,0,0))
                        .gap(8)
                        .children(
                            Button()
                                .width(60)
                                .text("Add")
                                .onPress(() -> {
                                    counter++;
                                    rebuild();
                                }),
                            Button()
                                .width(60)
                                .text("Reset (R)")
                                .enabled(counter > 0)
                                .onPress(() -> {
                                    counter = 0;
                                    rebuild();
                                })
                    )
                );
        //@formatter:on
    }

    @Override
    public boolean keyReleased(@NonNull KeyEvent event)
    {
        if (event.key() == GLFW.GLFW_KEY_R) counter = 0;
        else counter ++;
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        rebuild();
        return super.keyReleased(event);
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
