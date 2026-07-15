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
    public LabelWidget(Property<?, ?>... properties) { super(properties); }

    @Override
    public void render(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        graphics.text(Minecraft.getInstance().font, getText(), getPosition().x(), getPosition().y(), 0xFFFFFFFF);
    }

    /* Props */

    public PositionVector getPosition() { return getProperty(PositionProperty.class).get(); }

    public String getText() { return getProperty(TextProperty.class).get(); }

    public void setText(String newText) { getProperty(TextProperty.class).set(newText); }

    /* GETTERS & SETTERS */
}
