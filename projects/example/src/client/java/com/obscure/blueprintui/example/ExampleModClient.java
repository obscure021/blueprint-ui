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
                int demoTop = scaledHeight / 4 + 120;
                int rowShift = 24;

                for (AbstractWidget widget : Screens.getWidgets(screen))
                {
                    if (widget.getY() >= demoTop)
                    {
                        widget.setY(widget.getY() + rowShift);
                    }
                }

                Button demo = Button.builder(
                                Component.literal("Blueprint Demo"),
                                button -> client.setScreenAndShow(new ExampleScreen()))
                        .bounds(scaledWidth / 2 - 100, demoTop, 200, 20)
                        .build();

                Screens.getWidgets(screen).add(demo);
            }
        });
    }
}
