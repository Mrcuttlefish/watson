package eu.minemania.watson.gui;

import java.util.List;
import javax.annotation.Nullable;
import eu.minemania.watson.Reference;
import eu.minemania.watson.compat.ScreenBase;
import eu.minemania.watson.config.Configs;
import eu.minemania.watson.config.Plugins;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.db.BlockEditSet;
import eu.minemania.watson.db.PlayereditSet;
import eu.minemania.watson.gui.ui.Ui;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.util.StringUtils;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class GuiMainMenu extends ScreenBase
{
    private static final int WIDTH = 408;
    private static final int HEIGHT = 246;
    private static final int COLUMN = 188;

    @Nullable
    private final Screen parent;
    private final Ui ui = new Ui();
    /** The edits only get cleared after a second click */
    private long clearClicked;

    public GuiMainMenu()
    {
        this(null);
    }

    public GuiMainMenu(@Nullable Screen parent)
    {
        super(Component.translatable("watson.gui.title.watson_main_menu", "v" + Reference.MOD_VERSION));
        this.parent = parent;
    }

    @Override
    public void onClose()
    {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public void removed()
    {
        Configs.saveToFile();
    }

    @Override
    protected void draw(GuiContext ctx, int mouseX, int mouseY)
    {
        this.ui.begin(ctx, this.width, this.height, mouseX, mouseY);
        this.ui.rect(0, 0, this.ui.width, this.ui.height, 0x90101216);
        int x = (this.ui.width - WIDTH) / 2;
        int y = Math.max(2, (this.ui.height - HEIGHT) / 2);
        this.ui.panel(x, y, WIDTH, HEIGHT, this.getTitle().getString());

        BlockEditSet edits = DataManager.getEditSelection().getBlockEditSet();
        int left = x + 10;
        int top = y + 24;
        this.drawStatus(edits, left, top);
        this.drawNavigation(left, top + 62);
        this.drawActions(edits, left, y + HEIGHT - 44);
        this.ui.rect(x + WIDTH / 2, top, 1, HEIGHT - 34, 0xFF363C49);
        this.drawOptions(x + WIDTH - COLUMN - 8, top);
        this.ui.end();
    }

    private void drawStatus(@Nullable BlockEditSet edits, int x, int y)
    {
        int count = 0;
        int players = 0;
        int deposits = 0;
        if (edits != null)
        {
            players = edits.getPlayereditSet().size();
            deposits = edits.getOreDB().getOreDepositCount();
            for (PlayereditSet set : List.copyOf(edits.getPlayereditSet().values()))
            {
                count += set.getBlockEdits().size();
            }
        }
        this.ui.row(StringUtils.translate("watson.gui.main_menu.edits"), String.valueOf(count), x, y, COLUMN, Ui.TEXT);
        this.ui.row(StringUtils.translate("watson.gui.main_menu.players"), String.valueOf(players), x, y + 12, COLUMN, Ui.TEXT);
        this.ui.row(StringUtils.translate("watson.gui.main_menu.deposits"), String.valueOf(deposits), x, y + 24, COLUMN, Ui.TEXT);

        String label = StringUtils.translate("watson.gui.main_menu.plugin");
        Plugins plugin = (Plugins) Configs.Plugin.PLUGIN.getOptionListValue();
        this.ui.text(label, x, y + 42, Ui.TEXT_DIM);
        if (this.ui.button(plugin.getDisplayName(), x + 80, y + 38, COLUMN - 80, false, true, StringUtils.translate("watson.gui.main_menu.plugin.hover")))
        {
            Configs.Plugin.PLUGIN.setOptionListValue(plugin.cycle(true));
        }
    }

    private void drawNavigation(int x, int y)
    {
        // The menu can also be opened from the title screen
        boolean inGame = this.minecraft.player != null;
        if (this.ui.button(StringUtils.translate("watson.gui.button.change_menu.viewer"), x, y, COLUMN, inGame, inGame, StringUtils.translate("watson.gui.button.change_menu.viewer.hover")))
        {
            this.minecraft.gui.setScreen(new GuiMiningViewer(this));
        }
        if (this.ui.button(StringUtils.translate("watson.gui.button.change_menu.playeredit_loaded_menu"), x, y + 20, COLUMN, false, inGame, null))
        {
            this.open(new GuiPlayereditLoadedList());
        }
        boolean ledger = inGame && Configs.Plugin.PLUGIN.getOptionListValue() == Plugins.LEDGER;
        if (this.ui.button(StringUtils.translate("watson.gui.button.change_menu.ledger_menu"), x, y + 40, COLUMN, false, ledger, ledger ? null : StringUtils.translate("watson.gui.main_menu.ledger.disabled")))
        {
            this.open(new GuiLedger());
        }
        if (this.ui.button(StringUtils.translate("watson.gui.button.change_menu.configuration_menu"), x, y + 60, COLUMN, false))
        {
            this.open(new GuiConfigs());
        }
    }

    private void open(GuiBase gui)
    {
        gui.setParent(this);
        GuiBase.openGui(gui);
    }

    private void drawActions(@Nullable BlockEditSet edits, int x, int y)
    {
        boolean any = edits != null && !edits.getPlayereditSet().isEmpty();
        int half = (COLUMN - 4) / 2;
        if (this.ui.button(StringUtils.translate("watson.gui.main_menu.save"), x, y, half, false, any, StringUtils.translate("watson.gui.main_menu.save.hover")))
        {
            DataManager.saveBlockEditFile(null);
        }
        boolean confirm = System.currentTimeMillis() - this.clearClicked < 3000;
        if (this.ui.button(StringUtils.translate(confirm ? "watson.gui.main_menu.clear.confirm" : "watson.gui.main_menu.clear"), x + half + 4, y, half, confirm, any, StringUtils.translate("watson.gui.main_menu.clear.hover")))
        {
            if (confirm)
            {
                DataManager.getEditSelection().clearBlockEditSet();
            }
            this.clearClicked = confirm ? 0 : System.currentTimeMillis();
        }
        if (this.ui.button(StringUtils.translate("watson.gui.button.change_menu.close"), x, y + 20, COLUMN, false))
        {
            this.onClose();
        }
    }

    private void drawOptions(int x, int y)
    {
        this.ui.text(StringUtils.translate("watson.gui.main_menu.in_world"), x + 4, y, Ui.TEXT_DIM);
        y += 11;
        y = this.option("display", Configs.Generic.DISPLAYED, x, y);
        y = this.option("outlines", Configs.Outlines.OUTLINE_SHOWN, x, y);
        y = this.option("full_blocks", Configs.Outlines.FULL_BLOCK_OUTLINE, x, y);
        y = this.option("thicker_ores", Configs.Outlines.ORE_OUTLINE_THICKER, x, y);
        y = this.option("labels", Configs.Edits.LABEL_SHOWN, x, y);
        y = this.option("time_order", Configs.Edits.TIME_ORDERED_DEPOSITS, x, y);
        y = this.option("annotations", Configs.Generic.ANNOTATION_SHOWN, x, y);
        y = this.option("selection", Configs.Edits.SELECTION_SHOWN, x, y);
        y = this.option("vectors", Configs.Edits.VECTOR_SHOWN, x, y);
        y = this.option("vectors_broken", Configs.Edits.LINKED_DESTRUCTION, x, y);
        y = this.option("vectors_placed", Configs.Edits.LINKED_CREATION, x, y);

        double length = Configs.Edits.VECTOR_LENGTH.getDoubleValue();
        this.ui.row(StringUtils.translate("watson.gui.main_menu.vector_length"), String.format("%.1f", length), x + 4, y + 3, COLUMN - 8, Ui.TEXT);
        double max = Configs.Edits.VECTOR_LENGTH.getMaxDoubleValue();
        double value = Math.round(this.ui.slider("vector_length", x + 4, y + 11, COLUMN - 8, length / max) * max * 10) / 10.0;
        if (value != length)
        {
            Configs.Edits.VECTOR_LENGTH.setDoubleValue(value);
        }
    }

    private int option(String key, ConfigBoolean config, int x, int y)
    {
        boolean value = this.ui.toggle(StringUtils.translate("watson.gui.main_menu.option." + key), x, y, COLUMN, config.getBooleanValue(), StringUtils.translate("watson.gui.main_menu.option." + key + ".hover"));
        if (value != config.getBooleanValue())
        {
            config.setBooleanValue(value);
        }
        return y + Ui.BUTTON_HEIGHT;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        this.ui.onMousePressed();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        this.ui.onMouseReleased();
        return true;
    }
}
