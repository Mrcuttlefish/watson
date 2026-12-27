package eu.minemania.watson.render;

import java.util.HashSet;
import java.util.Set;
import eu.minemania.watson.config.Configs;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.db.BlockEditSet;
import eu.minemania.watson.db.LocalAnnotation;
import fi.dy.masa.malilib.interfaces.IRenderer;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.util.GuiUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

/**
 * Shows the texts that belong to a position in the world.
 * They are drawn on the screen instead of in the world, so that they can be read from any distance.
 */
public class OverlayRenderer implements IRenderer
{
    private static final int LINE_HEIGHT = 11;

    // https://stackoverflow.com/questions/470690/how-to-automatically-generate-n-distinct-colors
    public static final int[] KELLY_COLORS = {
            0xFFB300,    // Vivid Yellow
            0x803E75,    // Strong Purple
            0xFF6800,    // Vivid Orange
            0xA6BDD7,    // Very Light Blue
            0xC10020,    // Vivid Red
            0xCEA262,    // Grayish Yellow
            0x817066,    // Medium Gray
            // The following don't work well for people with defective color vision
            0x007D34,    // Vivid Green
            0xF6768E,    // Strong Purplish Pink
            0x00538A,    // Strong Blue
            0xFF7A5C,    // Strong Yellowish Pink
            0x53377A,    // Strong Violet
            0xFF8E00,    // Vivid Orange Yellow
            0xB32851,    // Strong Purplish Red
            0xF4C800,    // Vivid Greenish Yellow
            0x7F180D,    // Strong Reddish Brown
            0x93AA00,    // Vivid Yellowish Green
            0x593315,    // Deep Yellowish Brown
            0xF13A13,    // Vivid Reddish Orange
            0x232C16     // Dark Olive Green
    };

    private static GuiContext ctx;
    /** The parts of the screen that already have a text */
    private static final Set<Long> used = new HashSet<>();

    @Override
    public void onExtractGuiOverlayPost(GuiContext context, float partialTicks, ProfilerFiller profiler)
    {
        Minecraft mc = Minecraft.getInstance();
        BlockEditSet edits = DataManager.getEditSelection().getBlockEditSet();
        if (edits == null || mc.level == null || !Configs.Generic.ENABLED.getBooleanValue() || !Configs.Generic.DISPLAYED.getBooleanValue())
        {
            return;
        }

        // This is also called while a screen is open, and would be drawn on top of it
        Screen screen = GuiUtils.getCurrentScreen();
        if (screen != null && !(screen instanceof ChatScreen))
        {
            return;
        }

        profiler.push("watson_labels");
        ctx = context;
        used.clear();
        LocalAnnotation.getInstance().drawAnnotations();
        edits.drawAnnotations();
        edits.getOreDB().drawDepositLabels();
        ctx = null;
        profiler.pop();
    }

    public static void drawBillboard(double x, double y, double z, String text)
    {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 position = new Vec3(x, y, z);
        if (ctx == null || position.subtract(camera.position()).dot(new Vec3(camera.forwardVector())) < 0.1)
        {
            return;
        }

        // From -1 to 1, with 1 at the right and at the top
        Vec3 projected = mc.gameRenderer.projectPointToScreen(position);
        int width = mc.font.width(text) + 5;
        int left = (int) Math.round((projected.x + 1) / 2 * ctx.guiWidth()) - width / 2;
        int top = (int) Math.round((1 - projected.y) / 2 * ctx.guiHeight()) - LINE_HEIGHT / 2;
        if (left + width < 0 || top + LINE_HEIGHT < 0 || left > ctx.guiWidth() || top > ctx.guiHeight() || !used.add((long) (left / 14) << 32 | top / LINE_HEIGHT & 0xFFFFFFFFL))
        {
            return;
        }
        int foreground = Configs.Generic.BILLBOARD_FOREGROUND.getIntegerValue();
        ctx.fill(left, top, left + width, top + LINE_HEIGHT, Configs.Generic.BILLBOARD_BACKGROUND.getIntegerValue());
        ctx.drawString(text, left + 3, top + 2, foreground, false);
    }
}
