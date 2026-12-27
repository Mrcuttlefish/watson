package eu.minemania.watson.compat;

import fi.dy.masa.malilib.gui.widgets.WidgetListEntrySortable;
import fi.dy.masa.malilib.render.GuiContext;

/** {@link WidgetListEntrySortable} with the same render methods on each Minecraft version */
public abstract class SortableEntryWidget<T> extends WidgetListEntrySortable<T>
{
    protected SortableEntryWidget(int x, int y, int width, int height, T entry, int listIndex)
    {
        super(x, y, width, height, entry, listIndex);
    }

    protected abstract void renderEntry(GuiContext ctx, int mouseX, int mouseY, boolean selected);

    protected void renderEntryHovered(GuiContext ctx, int mouseX, int mouseY)
    {
    }

    protected void renderButtons(GuiContext ctx, int mouseX, int mouseY)
    {
        this.drawSubWidgets(ctx, mouseX, mouseY);
    }

    @Override
    public void render(GuiContext ctx, int mouseX, int mouseY, boolean selected)
    {
        this.renderEntry(ctx, mouseX, mouseY, selected);
    }

    @Override
    public void postRenderHovered(GuiContext ctx, int mouseX, int mouseY, boolean selected)
    {
        this.renderEntryHovered(ctx, mouseX, mouseY);
        super.postRenderHovered(ctx, mouseX, mouseY, selected);
    }
}
