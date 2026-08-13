package com.obscure.blueprintui.ui.widgets;

import com.obscure.blueprintui.ui.annotations.RegisterWidget;
import com.obscure.blueprintui.ui.core.Widget;
import com.obscure.blueprintui.ui.geometry.Bounds;
import com.obscure.blueprintui.ui.geometry.Size;
import com.obscure.blueprintui.util.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.NonNull;

@RegisterWidget
public class ButtonWidget extends Widget<ButtonWidget>
{
    public static final int DEFAULT_WIDTH = 150;
    public static final int DEFAULT_HEIGHT = 20;

    /** Horizontal breathing room reserved for the label, mirroring {@code AbstractButton.TEXT_MARGIN}. */
    private static final int TEXT_MARGIN = 2;
    /** Vanilla greyed-out label colour used when a button is inactive ({@code 0xFFA0A0A0}). */
    private static final int INACTIVE_TEXT_COLOR = 0xFFA0A0A0;

    private static final WidgetSprites SPRITES = new WidgetSprites(
            Identifier.withDefaultNamespace("widget/button"),
            Identifier.withDefaultNamespace("widget/button_disabled"),
            Identifier.withDefaultNamespace("widget/button_highlighted")
    );

    private String text = "";
    private Color textColor = Color.WHITE;
    private boolean enabled = true;
    private Runnable onPress = () -> { };

    @Override
    public void render(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
    {
        Bounds bounds = getBounds();

        boolean highlighted = enabled && contains(mouseX, mouseY);
        Identifier sprite = SPRITES.get(enabled, highlighted);

        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                sprite,
                bounds.getX(),
                bounds.getY(),
                bounds.getWidth(),
                bounds.getHeight(),
                ARGB.white(1.0f)
        );

        Font font = Minecraft.getInstance().font;
        int color = enabled ? textColor.asInt() : INACTIVE_TEXT_COLOR;

        int textTop = (bounds.getY() + bounds.getY() + bounds.getHeight() - font.lineHeight) / 2 + 1;
        int centerX = bounds.getX() + bounds.getWidth() / 2;

        graphics.text(font, text, centerX - font.width(text) / 2, textTop, color, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event)
    {
        if (!enabled || event.button() != 0 || !contains(event.x(), event.y())) return false;

        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        onPress.run();
        return true;
    }

    @Override
    public Size measure()
    {
        return new Size(
                Math.max(DEFAULT_WIDTH, Minecraft.getInstance().font.width(text) + TEXT_MARGIN * 2),
                DEFAULT_HEIGHT
        );
    }

    /* GETTERS & SETTERS */

    public String text() { return text; }

    public Color textColor() { return textColor; }

    public boolean enabled() { return enabled; }

    public ButtonWidget text(String text)
    {
        this.text = text;
        return this;
    }

    public ButtonWidget textColor(Color textColor)
    {
        this.textColor = textColor;
        return this;
    }

    public ButtonWidget enabled(boolean enabled)
    {
        this.enabled = enabled;
        return this;
    }

    public ButtonWidget onPress(Runnable onPress)
    {
        this.onPress = onPress;
        return this;
    }
}
