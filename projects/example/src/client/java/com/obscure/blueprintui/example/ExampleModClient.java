package com.obscure.blueprintui.example;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

public class ExampleModClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen)
            {
                // The Realms button is the bottom-most full-width button in the top menu stack.
                AbstractWidget realms = null;
                for (AbstractWidget widget : Screens.getWidgets(screen))
                {
                    if (widget.getWidth() == 200 && widget.getX() == scaledWidth / 2 - 100
                            && (realms == null || widget.getY() > realms.getY()))
                    {
                        realms = widget;
                    }
                }

                if (realms != null)
                {
                    // Shrink Realms to half width and drop the demo button into the freed half.
                    realms.setWidth(98);

                    Button demo = Button.builder(
                                    Component.literal("Demo"),
                                    button -> client.setScreenAndShow(new ExampleScreen()))
                            .bounds(scaledWidth / 2 + 2, realms.getY(), 98, 20)
                            .build();

                    Screens.getWidgets(screen).add(demo);
                }
            }
        });
    }
}
