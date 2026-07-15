package com.obscure.blueprintui.client.renderer.widgets;

import com.obscure.blueprintui.client.renderer.abstracts.Property;
import com.obscure.blueprintui.client.renderer.abstracts.Widget;
import com.obscure.blueprintui.client.renderer.properties.PositionProperty;
import com.obscure.blueprintui.client.renderer.properties.PositionProperty.PositionVector;
import com.obscure.blueprintui.client.renderer.properties.TextProperty;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

public class LabelWidget extends Widget
{
    public LabelWidget(TextProperty textProperty, PositionProperty positionProperty, Property<?, ?>... properties)
    {
        super(properties);
        addProp(textProperty);
        addProp(positionProperty);
    }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.text(Minecraft.getInstance().font, getText(), getPosition().x(), getPosition().y(), 0xFFFFFFFF);
    }

    /* Props */

    public PositionVector getPosition() { return getPropValue(PositionProperty.class).orElseThrow(); }

    public String getText() { return getPropValue(TextProperty.class).orElseThrow(); }

    public void setText(final String newText) { getProp(TextProperty.class).map(prop -> prop.set(newText)); }

    /* GETTERS & SETTERS */
}
