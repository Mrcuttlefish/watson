package eu.minemania.watson.render;

import java.util.Objects;
import eu.minemania.watson.config.Configs;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.db.BlockEditSet;
import eu.minemania.watson.selection.EditSelection;
import net.minecraft.client.Minecraft;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

public class WatsonRenderer
{
    private static final WatsonRenderer INSTANCE = new WatsonRenderer();

    /** Outlines and vectors */
    private final LineBatch edits = new LineBatch();
    private final LineBatch selection = new LineBatch();
    private BlockEditSet lastEdits;
    private int lastState;

    public static WatsonRenderer getInstance()
    {
        return INSTANCE;
    }

    public void renderWorld(Minecraft mc, ProfilerFiller profiler)
    {
        if (!Configs.Generic.ENABLED.getBooleanValue() || !Configs.Generic.DISPLAYED.getBooleanValue() || mc.level == null || mc.player == null || mc.getCameraEntity() == null)
        {
            return;
        }

        profiler.push("watson_edits");
        EditSelection editSelection = DataManager.getEditSelection();
        this.updateEdits(editSelection.getBlockEditSet());
        this.selection.clear();
        editSelection.drawSelection(this.selection);

        Vec3 camera = mc.gameRenderer.mainCamera().position();
        Vec3 look = new Vec3(mc.gameRenderer.mainCamera().forwardVector());
        this.edits.draw(camera, look);
        this.selection.draw(camera, look);
        OverlayRenderer.renderOverlays(mc);
        profiler.pop();
    }

    private void updateEdits(BlockEditSet set)
    {
        // Everything that has influence on what the edits look like
        int state = Objects.hash(BlockEditSet.getRevision(), DataManager.getWorldPlugin(),
                Configs.Generic.ACTION_REVERSE.getBooleanValue(),
                Configs.Outlines.OUTLINE_SHOWN.getBooleanValue(),
                Configs.Outlines.FULL_BLOCK_OUTLINE.getBooleanValue(),
                Configs.Outlines.ONLY_ORE_BLOCK.getBooleanValue(),
                Configs.Outlines.ORE_OUTLINE_THICKER.getBooleanValue(),
                Configs.Outlines.ORE_LINEWIDTH.getIntegerValue(),
                Configs.Lists.SMALLER_RENDER_BOX.getStrings(),
                Configs.Edits.VECTOR_SHOWN.getBooleanValue(),
                Configs.Edits.VECTOR_LENGTH.getDoubleValue(),
                Configs.Edits.LINKED_CREATION.getBooleanValue(),
                Configs.Edits.LINKED_DESTRUCTION.getBooleanValue());
        if (set != this.lastEdits || state != this.lastState)
        {
            this.lastEdits = set;
            this.lastState = state;
            this.edits.clear();
            if (set != null)
            {
                set.drawOutlines(this.edits);
                set.drawVectors(this.edits);
            }
        }
    }
}
