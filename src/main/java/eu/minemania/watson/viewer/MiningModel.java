package eu.minemania.watson.viewer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.db.BlockEdit;
import eu.minemania.watson.db.BlockEditSet;
import eu.minemania.watson.db.OreBlock;
import eu.minemania.watson.db.OreDeposit;
import eu.minemania.watson.db.PlayereditSet;
import eu.minemania.watson.render.BlockShapes;
import eu.minemania.watson.render.OverlayRenderer;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;

/** Everything from a {@link BlockEditSet} that is shown in the mining viewer. */
public class MiningModel
{
    /** The colour of all blocks that have none in the config */
    private static final int DEFAULT_COLOR = 0x05E2F2;

    public record Player(String name, int color, int edits, PlayereditSet source)
    {
        public boolean isVisible()
        {
            return this.source.isVisible();
        }
    }

    /** The number is the same as in the world and in the teleport command. */
    public record Deposit(int number, MinedBlock first, int size)
    {
    }

    private final List<MinedBlock> blocks = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final List<Deposit> deposits = new ArrayList<>();
    private int[] playerColors = new int[0];

    public MiningModel(BlockEditSet edits)
    {
        if (edits == null)
        {
            return;
        }
        synchronized (edits)
        {
            List<OreDeposit> oreDeposits = List.copyOf(edits.getOreDB().getDeposits());
            // Not by edit, because the same edit can be there twice
            Map<List<Object>, Integer> numbers = new HashMap<>();
            for (int i = 0; i < oreDeposits.size(); i++)
            {
                for (OreBlock block : oreDeposits.get(i).getOreBlocks())
                {
                    BlockEdit edit = block.getEdit();
                    numbers.put(List.of(edit.player, edit.x, edit.y, edit.z), i + 1);
                }
            }

            // The same results can be received more than once
            Set<List<Object>> known = new HashSet<>();
            Map<Integer, List<MinedBlock>> depositBlocks = new HashMap<>();
            for (PlayereditSet set : edits.getPlayereditSet().values())
            {
                int index = this.players.size();
                int count = 0;
                for (BlockEdit edit : set.getBlockEdits())
                {
                    if (edit.block == null || !(edit.isBroken() || edit.isCreated()) || !DataManager.getWorldPlugin().isEmpty() && !DataManager.getWorldPlugin().equals(edit.world)
                            || !known.add(List.of(edit.x, edit.y, edit.z, edit.time, edit.action, index)))
                    {
                        continue;
                    }
                    String name = edit.block.getName();
                    int deposit = edit.isCreated() ? 0 : numbers.getOrDefault(List.<Object>of(edit.player, edit.x, edit.y, edit.z), 0);
                    MinedBlock block = new MinedBlock(edit.x, edit.y, edit.z, edit.time, index, name, getColor(edit), !edit.isCreated() && BlockShapes.isOre(name), edit.isCreated(), deposit, edit);
                    this.blocks.add(block);
                    count++;
                    if (deposit != 0)
                    {
                        depositBlocks.computeIfAbsent(deposit, key -> new ArrayList<>()).add(block);
                    }
                }
                this.players.add(new Player(set.getPlayer(), Palette.brighten(OverlayRenderer.KELLY_COLORS[index % OverlayRenderer.KELLY_COLORS.length]), count, set));
            }

            this.blocks.sort(Comparator.comparingLong(MinedBlock::time));
            depositBlocks.forEach((number, list) -> this.deposits.add(new Deposit(number, list.stream().min(Comparator.comparingLong(MinedBlock::time)).orElseThrow(), list.size())));
            this.deposits.sort(Comparator.comparingInt(Deposit::number));
        }
        this.playerColors = this.players.stream().mapToInt(Player::color).toArray();
    }

    private static int getColor(BlockEdit edit)
    {
        int color = edit.getColor() & 0xFFFFFF;
        if (color != DEFAULT_COLOR)
        {
            return color;
        }
        Block block = BlockShapes.getBlock(edit.block.getName());
        int mapColor = block == Blocks.AIR ? 0 : block.defaultBlockState().getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
        return mapColor == 0 ? 0xA0A4AC : mapColor;
    }

    /** All of the blocks in the order of time */
    public List<MinedBlock> getBlocks()
    {
        return this.blocks;
    }

    public List<Player> getPlayers()
    {
        return this.players;
    }

    public int[] getPlayerColors()
    {
        return this.playerColors;
    }

    public List<Deposit> getDeposits()
    {
        return this.deposits;
    }
}
