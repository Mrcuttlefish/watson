package eu.minemania.watson.db;

import java.util.HashMap;
import eu.minemania.watson.config.Configs;
import eu.minemania.watson.render.BlockShapes;
import eu.minemania.watson.render.LineBatch;
import fi.dy.masa.malilib.util.data.Color4f;

public class BlockEdit
{
    public long time;
    public String player;
    public String action;
    public int amount;
    public int x;
    public int y;
    public int z;
    public WatsonBlock block;
    public String world;
    public PlayereditSet playereditSet;
    public boolean disabled;
    private HashMap<String,Object> additional;

    public BlockEdit(long time, String player, String action, int x, int y, int z, WatsonBlock block, String world, int amount)
    {
        this.time = time;
        this.player = player;
        this.action = action;
        this.amount = amount;
        this.x = x;
        this.y = y;
        this.z = z;
        this.block = block;
        this.world = world;
    }

    public void setAdditional(HashMap<String,Object> additional)
    {
        this.additional = additional;
    }

    public HashMap<String,Object> getAdditional()
    {
        return this.additional;
    }

    public void drawOutline(LineBatch lines)
    {
        String name = this.block.getName();
        float width = this.block.getLineWidth();
        if (Configs.Outlines.ORE_OUTLINE_THICKER.getBooleanValue() && BlockShapes.isOre(name))
        {
            width = Configs.Outlines.ORE_LINEWIDTH.getIntegerValue();
        }
        int color = this.getColor();
        for (float[] edge : BlockShapes.getEdges(name))
        {
            lines.addEdge(this.x + edge[0], this.y + edge[1], this.z + edge[2], this.x + edge[3], this.y + edge[4], this.z + edge[5], color, width);
        }
    }

    /** Returns the colour of the block in the ARGB format */
    public int getColor()
    {
        Color4f override = this.block.getOverrideColor();
        Color4f color = override != null && override != Color4f.ZERO ? override : this.block.getColor();
        // Alpha of 0 would make the edit invisible
        return color == null ? 0xFFFFFFFF : (color.intValue >>> 24) == 0 ? color.intValue | 0xFF000000 : color.intValue;
    }

    public boolean isCreated()
    {
        return this.action.equals("placed") || this.action.equals("created") || this.action.equals("block-place");
    }

    public boolean isBroken()
    {
        return this.action.equals("broke") || this.action.equals("destroyed") || this.action.equals("block-break");
    }

    public boolean isContAdded()
    {
        return this.action.equals("added") || this.action.equals("put") || this.action.equals("item-insert");
    }

    public boolean isContRemoved()
    {
        return this.action.equals("removed") || this.action.equals("took") || this.action.equals("remove") || this.action.equals("item-remove");
    }

}
