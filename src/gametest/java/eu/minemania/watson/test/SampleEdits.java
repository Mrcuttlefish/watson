package eu.minemania.watson.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import eu.minemania.watson.db.BlockEdit;
import eu.minemania.watson.db.WatsonBlockRegistery;

/** Generates what two miners could have done: one digs branches, the other goes straight from ore to ore. */
public class SampleEdits
{
    private static final long START = 1_766_840_400_000L;

    private final List<BlockEdit> edits = new ArrayList<>();
    private final Random random = new Random(42);
    private final int originX;
    private final int originZ;
    private long time;

    private SampleEdits(int originX, int originZ)
    {
        this.originX = originX;
        this.originZ = originZ;
    }

    public static List<BlockEdit> create(int originX, int originZ)
    {
        SampleEdits sample = new SampleEdits(originX, originZ);
        sample.branches("Steve");
        sample.direct("Alex");
        return sample.edits;
    }

    private void branches(String player)
    {
        this.time = START;
        for (int z = 0; z < 40; z++)
        {
            this.tunnel(player, 0, -54, z);
            if (z % 4 == 2)
            {
                for (int side = -1; side <= 1; side += 2)
                {
                    for (int x = 1; x <= 14; x++)
                    {
                        this.tunnel(player, x * side, -54, z);
                        if (this.random.nextInt(24) == 0)
                        {
                            this.vein(player, x * side, -55, z, this.random.nextInt(4) == 0 ? "deepslate_diamond_ore" : "deepslate_redstone_ore");
                        }
                    }
                }
            }
        }
    }

    private void direct(String player)
    {
        this.time = START + 600_000;
        int x = 30;
        int y = 12;
        int z = 5;
        int[][] targets = {{34, -20, 9}, {48, -52, 14}, {40, -57, 31}, {56, -55, 38}, {63, -58, 20}};
        for (int[] target : targets)
        {
            while (x != target[0] || y != target[1] || z != target[2])
            {
                if (y != target[1])
                {
                    y += Integer.signum(target[1] - y);
                }
                if (x != target[0])
                {
                    x += Integer.signum(target[0] - x);
                }
                else if (z != target[2])
                {
                    z += Integer.signum(target[2] - z);
                }
                this.tunnel(player, x, y, z);
            }
            this.vein(player, x, y - 1, z, "deepslate_diamond_ore");
        }
    }

    private void tunnel(String player, int x, int y, int z)
    {
        this.add(player, x, y + 1, z, y < 0 ? "deepslate" : "stone");
        this.add(player, x, y, z, y < 0 ? "deepslate" : "stone");
    }

    private void vein(String player, int x, int y, int z, String ore)
    {
        for (int i = 0; i < 4 + this.random.nextInt(4); i++)
        {
            this.add(player, x + (i & 1), y - (i >> 2), z + ((i >> 1) & 1), ore);
        }
    }

    private void add(String player, int x, int y, int z, String block)
    {
        this.time += 1000 + this.random.nextInt(1500);
        this.edits.add(new BlockEdit(this.time, player, "broke", this.originX + x, y, this.originZ + z,
                WatsonBlockRegistery.getInstance().getWatsonBlockByName("minecraft:" + block), "world", 1));
    }
}
