package com.obscure.blueprintui.client.renderer.abstracts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public abstract class Widget
{
    private BlueprintScreen screen;
    private Widget parent;
    private Widget child;

    private final Map<Class<?>, Property<?, ?>> properties = new HashMap<>();

    private Widget() { }

    public Widget(Property<?, ?>... properties)
    {
        for (Property<?, ?> property : properties)
            addProperty(property);
    }

    public void mount(BlueprintScreen screen) { this.screen = screen; }

    public abstract void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);

    /* PROPERTIES */

    public <P extends Property<?, ?>> void addProperty(P prop) { this.properties.put(prop.getClass(), prop); }

    public <P extends Property<?, ?>> P getProperty(Class<P> type) { return type.cast(this.properties.get(type)); }
}
