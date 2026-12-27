package eu.minemania.watson.viewer;

/**
 * One edit in the mining viewer.
 *
 * @param player  index of the player
 * @param block   id of the block
 * @param color   RGB colour of the block
 * @param created true when the block was placed instead of broken
 * @param deposit number of the ore deposit that it belongs to, 0 when it is not an ore
 * @param source  the original edit
 */
public record MinedBlock(int x, int y, int z, long time, int player, String block, int color, boolean ore, boolean created, int deposit, Object source)
{
    public long key()
    {
        return key(this.x, this.y, this.z);
    }

    public static long key(int x, int y, int z)
    {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }
}
