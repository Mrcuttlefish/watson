package eu.minemania.watson.db;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import eu.minemania.watson.config.Configs;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.render.BlockShapes;
import eu.minemania.watson.render.LineBatch;
import eu.minemania.watson.selection.PlayereditUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public class PlayereditSet
{
    protected String _player;
    protected TreeSet<BlockEdit> _edits = new TreeSet<>(new BlockEditComparator());
    protected boolean _visible = true;

    public PlayereditSet(String player)
    {
        _player = player;
    }

    public TreeSet<BlockEdit> getBlockEdits()
    {
        return _edits;
    }

    public String getPlayer()
    {
        return _player;
    }

    public synchronized BlockEdit findEdit(int x, int y, int z)
    {
        for (BlockEdit edit : _edits)
        {
            if (edit.x == x && edit.y == y && edit.z == z)
            {
                return edit;
            }
        }
        return null;
    }

    public synchronized BlockEdit getEditBefore(BlockEdit edit)
    {
        return _edits.lower(edit);
    }

    public synchronized BlockEdit getEditAfter(BlockEdit edit)
    {
        return _edits.higher(edit);
    }

    public synchronized void addBlockEdit(BlockEdit edit)
    {
        _edits.add(edit);
        edit.playereditSet = this;
        BlockEditSet.markChanged();
    }

    public synchronized int getBlockEditCount()
    {
        int totalEdits = 0;
        for (BlockEdit edit : _edits) {
            totalEdits += Integer.valueOf(PlayereditUtils.getInstance().getRevertAction(edit, 0, 1));
        }
        return totalEdits;
    }

    public void setVisible(boolean visible)
    {
        _visible = visible;
        BlockEditSet.markChanged();
    }

    public boolean isVisible()
    {
        return _visible;
    }

    public synchronized void drawOutlines(LineBatch lines)
    {
        if (!isVisible())
        {
            return;
        }

        List<BlockEdit> edits = new ArrayList<>();
        Set<BlockPos> ores = new HashSet<>();
        for (BlockEdit edit : _edits)
        {
            if (isInWorld(edit) && !isReverted(edit))
            {
                edits.add(edit);
                if (Configs.Outlines.ONLY_ORE_BLOCK.getBooleanValue() && BlockShapes.isOre(edit.block.getName()))
                {
                    ores.add(new BlockPos(edit.x, edit.y, edit.z));
                }
            }
        }
        for (BlockEdit edit : edits)
        {
            // When there was an ore at this position, then the other edits here would hide it
            if (ores.isEmpty() || !ores.contains(new BlockPos(edit.x, edit.y, edit.z)) || BlockShapes.isOre(edit.block.getName()))
            {
                edit.drawOutline(lines);
            }
        }
    }

    private static boolean isInWorld(BlockEdit edit)
    {
        return DataManager.getWorldPlugin().isEmpty() || DataManager.getWorldPlugin().equals(edit.world);
    }

    private static boolean isReverted(BlockEdit edit)
    {
        return !Boolean.parseBoolean(PlayereditUtils.getInstance().getRevertAction(edit, false, true));
    }

    public synchronized void drawVectors(int rgb, LineBatch lines)
    {
        if (!isVisible())
        {
            return;
        }

        BlockEdit prev = null;
        for (BlockEdit next : _edits)
        {
            boolean show = next.isCreated() ? Configs.Edits.LINKED_CREATION.getBooleanValue() : Configs.Edits.LINKED_DESTRUCTION.getBooleanValue();
            if (!isInWorld(next))
            {
                continue;
            }
            if (prev == null)
            {
                prev = next;
            }
            else if (show)
            {
                Vec3 from = new Vec3(prev.x + 0.5, prev.y + 0.5, prev.z + 0.5);
                Vec3 to = new Vec3(next.x + 0.5, next.y + 0.5, next.z + 0.5);
                if (from.distanceTo(to) >= Configs.Edits.VECTOR_LENGTH.getDoubleValue())
                {
                    lines.addArrow(from, to, 0xFF000000 | rgb, 2F);
                }
                prev = next;
            }
        }
    }

    public synchronized int save(PrintWriter writer)
    {
        Calendar calendar = Calendar.getInstance();
        int editCount = 0;
        for (BlockEdit edit : _edits)
        {
            calendar.setTimeInMillis(edit.time);
            int year = calendar.get(Calendar.YEAR);
            int month = calendar.get(Calendar.MONTH) + 1;
            int day = calendar.get(Calendar.DAY_OF_MONTH);
            int hour = calendar.get(Calendar.HOUR_OF_DAY);
            int minute = calendar.get(Calendar.MINUTE);
            int second = calendar.get(Calendar.SECOND);
            String action = edit.action;
            StringBuilder additional = new StringBuilder();
            if (edit.getAdditional() != null)
            {
                additional.append("|");
                for (Map.Entry<?,?> entry : edit.getAdditional().entrySet())
                {
                    additional.append(entry.getKey()).append("~").append(entry.getValue()).append(";");
                }
            }
            writer.format("%4d-%02d-%02d|%02d:%02d:%02d|%s|%s|%s|%d|%d|%d|%s|%d%s\n", year, month, day, hour, minute, second, edit.player, action, edit.block.getName(), edit.x, edit.y, edit.z, edit.world, edit.amount, additional);
            ++editCount;
        }
        return editCount;
    }
}