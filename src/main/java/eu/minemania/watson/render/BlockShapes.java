package eu.minemania.watson.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import eu.minemania.watson.config.Configs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AmethystBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The outline of each type of block, as a list of edges {x1, y1, z1, x2, y2, z2} within the block. */
public class BlockShapes
{
    private static final Map<String, List<float[]>> CACHE = new HashMap<>();
    private static final List<float[]> FULL = box(0, 0, 0, 1, 1, 1);
    private static final List<float[]> SMALL = box(0.25F, 0.25F, 0.25F, 0.75F, 0.75F, 0.75F);
    /** Item frames and paintings */
    private static final List<float[]> FLAT = box(0.125F, 0.125F, 0.015F, 0.875F, 0.875F, 0.0775F);

    public static List<float[]> getEdges(String name)
    {
        if (Configs.Lists.SMALLER_RENDER_BOX.getStrings().contains(name))
        {
            return SMALL;
        }
        if (name.equals("minecraft:item_frame") || name.equals("minecraft:glow_item_frame") || name.equals("minecraft:painting"))
        {
            return FLAT;
        }
        return Configs.Outlines.FULL_BLOCK_OUTLINE.getBooleanValue() ? FULL : CACHE.computeIfAbsent(name, BlockShapes::createEdges);
    }

    private static List<float[]> createEdges(String name)
    {
        Block block = getBlock(name);
        if (block == Blocks.AIR)
        {
            return FULL;
        }
        VoxelShape shape = block.defaultBlockState().getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty())
        {
            // Fluids for example
            return FULL;
        }
        List<float[]> edges = new ArrayList<>();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> edges.add(new float[]{(float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2}));
        return edges;
    }

    /** Returns air when there is no block with this name, for example because it is an entity. */
    public static Block getBlock(String name)
    {
        Identifier id = Identifier.tryParse(name);
        return id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
    }

    public static boolean isOre(String name)
    {
        Block block = getBlock(name);
        return block instanceof DropExperienceBlock && !name.contains("sculk") || block instanceof RedStoneOreBlock || block instanceof AmethystBlock || block == Blocks.ANCIENT_DEBRIS || block == Blocks.GILDED_BLACKSTONE;
    }

    private static List<float[]> box(float x1, float y1, float z1, float x2, float y2, float z2)
    {
        List<float[]> edges = new ArrayList<>();
        for (int i = 0; i < 4; i++)
        {
            boolean a = (i & 1) != 0;
            boolean b = (i & 2) != 0;
            edges.add(new float[]{x1, a ? y2 : y1, b ? z2 : z1, x2, a ? y2 : y1, b ? z2 : z1});
            edges.add(new float[]{a ? x2 : x1, y1, b ? z2 : z1, a ? x2 : x1, y2, b ? z2 : z1});
            edges.add(new float[]{a ? x2 : x1, b ? y2 : y1, z1, a ? x2 : x1, b ? y2 : y1, z2});
        }
        return edges;
    }
}
