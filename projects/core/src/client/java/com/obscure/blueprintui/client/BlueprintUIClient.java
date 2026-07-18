package com.obscure.blueprintui.client;

import com.obscure.blueprintui.BlueprintUI;
import com.obscure.blueprintui.client.config.ModConfig;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.Toml4jConfigSerializer;
import net.fabricmc.api.ClientModInitializer;

public class BlueprintUIClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {
        BlueprintUI.LOGGER.info("Blueprint UI initializing ...");

        // Cloth Config (AutoConfig). Its screen is exposed through Mod Menu — see ModMenuIntegration.
        AutoConfig.register(ModConfig.class, Toml4jConfigSerializer::new);

        // TODO: register your events, HUD renderers, mixins, particles, etc. here.
    }
}
