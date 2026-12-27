package eu.minemania.watson.test;

import java.io.File;
import java.util.Calendar;
import java.util.TimeZone;
import com.mojang.blaze3d.platform.InputConstants;
import eu.minemania.watson.config.Configs;
import eu.minemania.watson.config.Plugins;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.db.BlockEdit;
import eu.minemania.watson.db.BlockEditSet;
import eu.minemania.watson.gui.GuiConfigs;
import eu.minemania.watson.gui.GuiEdits;
import eu.minemania.watson.gui.GuiBlockeditData;
import eu.minemania.watson.db.data.EditListBlockedit;
import eu.minemania.watson.gui.GuiLedger;
import eu.minemania.watson.gui.GuiMainMenu;
import eu.minemania.watson.gui.GuiMiningViewer;
import eu.minemania.watson.gui.GuiPlayereditLoadedList;
import eu.minemania.watson.selection.EditListPlayeredit;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import java.util.function.Supplier;

public class WatsonClientTest implements FabricClientGameTest
{
    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (TestSingleplayerContext game = context.worldBuilder().create())
        {
            context.waitTicks(20);
            game.getServer().runCommand("gamemode spectator @a");
            game.getServer().runCommand("time set 6000");
            game.getServer().runCommand("tp @a 24 -44 -6 -25 20");
            context.waitTicks(40);

            context.runOnClient(mc -> {
                Configs.Edits.LINKED_DESTRUCTION.setBooleanValue(true);
                for (BlockEdit edit : SampleEdits.create(0, 0))
                {
                    edits().addBlockEdit(edit);
                }
            });
            this.checkSaving(context);
            this.checkTranslations(context);
            this.checkCoreProtect(context);
            context.waitTicks(5);
            context.takeScreenshot("world");

            for (String command : new String[]{"calc 800/(57 - 32)", "anno list", "watson ore", "watson help"})
            {
                context.runOnClient(mc -> mc.player.connection.sendCommand(command));
            }
            context.waitTicks(5);
            context.takeScreenshot("commands");
            context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(true));

            this.screen(context, "main_menu", GuiMainMenu::new);
            this.screen(context, "players", GuiPlayereditLoadedList::new);
            this.screen(context, "edits", () -> new GuiEdits(new EditListPlayeredit(edits().getPlayereditSet().get("alex"), true), null));
            this.screen(context, "blocks", () -> new GuiBlockeditData(new EditListBlockedit(java.util.List.copyOf(edits().getPlayereditSet().get("alex").getBlockEdits()), true), "Blocks", null));
            this.screen(context, "configs", GuiConfigs::new);
            this.screen(context, "ledger", GuiLedger::new);
            this.checkViewer(context);
            context.setScreen(() -> null);
        }
    }

    private void screen(ClientGameTestContext context, String name, Supplier<Screen> screen)
    {
        context.setScreen(screen);
        context.waitTicks(3);
        context.takeScreenshot(name);
    }

    private void checkViewer(ClientGameTestContext context)
    {
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(5);
        // The chat screen has to be gone, and the viewer open
        context.setScreen(() -> null);
        context.runOnClient(mc -> mc.player.connection.sendCommand("watson view"));
        context.waitForScreen(GuiMiningViewer.class);
        context.waitTicks(10);
        context.takeScreenshot("viewer");

        // Orbit by dragging, and select a block by clicking
        int width = context.computeOnClient(mc -> mc.getWindow().getScreenWidth());
        int height = context.computeOnClient(mc -> mc.getWindow().getScreenHeight());
        context.getInput().setCursorPos(width * 0.5, height * 0.45);
        context.waitTick();
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        context.getInput().moveCursor(90, 30);
        context.waitTicks(2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(15);
        context.takeScreenshot("viewer_orbit");

        this.key(context, InputConstants.KEY_7);
        this.key(context, InputConstants.KEY_5);
        context.waitTicks(20);
        context.takeScreenshot("viewer_top");
        this.key(context, InputConstants.KEY_5);
        this.key(context, InputConstants.KEY_1);
        this.key(context, InputConstants.KEY_RIGHT);
        context.waitTicks(20);
        context.runOnClient(mc -> {
            if (DataManager.getEditSelection().getSelection().block == null)
            {
                throw new AssertionError("Nothing was selected");
            }
        });
        context.takeScreenshot("viewer_selected");
        this.key(context, InputConstants.KEY_HOME);
        this.key(context, InputConstants.KEY_SPACE);
        context.waitTicks(30);
        this.key(context, InputConstants.KEY_SPACE);
        context.waitTicks(5);
        context.takeScreenshot("viewer_replay");

        context.setScreen(GuiMainMenu::new);
        context.waitTicks(3);
        context.takeScreenshot("main_menu_large");
    }

    private void key(ClientGameTestContext context, int key)
    {
        context.getInput().pressKey(key);
        context.waitTicks(2);
    }

    /** The game only replaces %s in translations */
    private void checkTranslations(ClientGameTestContext context)
    {
        context.runOnClient(mc -> {
            String text = Component.translatable("watson.message.edits.edit_removed", 12, "Notch").getString();
            if (!text.contains("12") || !text.contains("Notch"))
            {
                throw new AssertionError("Wrong message: " + text);
            }
        });
    }

    /** The messages of CoreProtect have to become edits, with the exact time from the hover text */
    private void checkCoreProtect(ClientGameTestContext context)
    {
        context.runOnClient(mc -> {
            Configs.Plugin.PLUGIN.setOptionListValue(Plugins.COREPROTECT);
            mc.gui.hud.getChat().addServerSystemMessage(Component.literal("----- CoreProtect | Lookup Results -----"));
            MutableComponent line = Component.empty();
            line.append(Component.literal("0.50/h ago").withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal("2026-12-26 14:03:07 EST")))));
            line.append(" - ").append("Notch").append(" broke ").append("deepslate_diamond_ore").append(".");
            mc.gui.hud.getChat().addServerSystemMessage(line);
            mc.gui.hud.getChat().addServerSystemMessage(Component.literal("                ^ (x-120/y-58/z344/world)"));
            // The inspector shows the position first
            mc.gui.hud.getChat().addServerSystemMessage(Component.literal("----- CoreProtect ----- (x5/y-20/z7)"));
            mc.gui.hud.getChat().addServerSystemMessage(Component.empty().append(Component.literal("0.25/h ago")).append(" - Notch placed torch."));
        });
        context.waitTicks(3);
        context.runOnClient(mc -> {
            BlockEdit edit = edits().findEdit(-120, -58, 344, "Notch");
            if (edit == null)
            {
                throw new AssertionError("The CoreProtect lookup was not added");
            }
            BlockEdit inspected = edits().findEdit(5, -20, 7, "Notch");
            if (inspected == null || !inspected.isCreated() || !inspected.block.getName().equals("minecraft:torch"))
            {
                throw new AssertionError("The CoreProtect inspector result was not added");
            }
            Calendar time = Calendar.getInstance(TimeZone.getTimeZone("America/New_York"));
            time.setTimeInMillis(edit.time);
            if (!edit.isBroken() || !edit.block.getName().equals("minecraft:deepslate_diamond_ore") || time.get(Calendar.MINUTE) != 3 || time.get(Calendar.SECOND) != 7 || time.get(Calendar.DAY_OF_MONTH) != 26)
            {
                throw new AssertionError("Wrong edit: " + edit.action + " " + edit.block.getName() + " " + time.getTime());
            }
            edits().removeEdits("Notch");
            Configs.Plugin.PLUGIN.setOptionListValue(Plugins.NULL);
        });
    }

    /** Everything that gets saved has to be there again after loading, also below Y=0 */
    private void checkSaving(ClientGameTestContext context)
    {
        context.runOnClient(mc -> {
            BlockEditSet loaded = new BlockEditSet();
            int saved;
            int read;
            try
            {
                File file = File.createTempFile("watson", ".txt");
                saved = edits().save(file);
                read = loaded.load(file);
                file.delete();
            }
            catch (Exception e)
            {
                throw new AssertionError(e);
            }
            if (saved == 0 || saved != read)
            {
                throw new AssertionError("Saved " + saved + " edits, but loaded " + read);
            }
        });
    }

    private static BlockEditSet edits()
    {
        return DataManager.getEditSelection().getBlockEditSet();
    }
}
