package eu.minemania.watson.compat;

import fi.dy.masa.malilib.render.GuiContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** {@link Screen} with the same draw method on each Minecraft version */
public abstract class ScreenBase extends Screen
{
    protected ScreenBase(Component title)
    {
        super(title);
    }

    protected abstract void draw(GuiContext ctx, int mouseX, int mouseY);

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics)
    {
        this.draw(GuiContext.fromGuiGraphics(graphics), graphics.mouseX(), graphics.mouseY());
    }

    /** The screens draw their own background */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics)
    {
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
