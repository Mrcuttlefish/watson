package eu.minemania.watson.compat;

import fi.dy.masa.malilib.gui.interfaces.ISelectionListener;
import fi.dy.masa.malilib.gui.widgets.WidgetListBase;
import fi.dy.masa.malilib.gui.widgets.WidgetListEntryBase;
import fi.dy.masa.malilib.render.GuiContext;

/** {@link WidgetListBase} with the same methods on each Minecraft version */
public abstract class ListWidget<T, W extends WidgetListEntryBase<T>> extends WidgetListBase<T, W>
{
    protected ListWidget(int x, int y, int width, int height, ISelectionListener<T> selectionListener)
    {
        super(x, y, width, height, selectionListener);
    }

    protected void onContentsDrawn()
    {
    }

    @Override
    public void drawContents(GuiContext ctx, int mouseX, int mouseY, float partialTicks)
    {
        super.drawContents(ctx, mouseX, mouseY, partialTicks);
        this.onContentsDrawn();
    }
}
