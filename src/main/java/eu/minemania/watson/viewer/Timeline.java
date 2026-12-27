package eu.minemania.watson.viewer;

import java.util.List;

/** The time of the edits, where long breaks are shortened so that there is no empty space. */
public class Timeline
{
    private static final long MAX_GAP = 30_000;

    private final long[] times;
    /** Time since the start in milliseconds, without the breaks */
    private final long[] offsets;

    /** The blocks have to be in the order of time */
    public Timeline(List<MinedBlock> blocks)
    {
        this.times = new long[blocks.size()];
        this.offsets = new long[blocks.size()];
        for (int i = 0; i < this.times.length; i++)
        {
            this.times[i] = blocks.get(i).time();
            if (i > 0)
            {
                this.offsets[i] = this.offsets[i - 1] + Math.min(this.times[i] - this.times[i - 1], MAX_GAP);
            }
        }
    }

    public long getLength()
    {
        return this.offsets.length == 0 ? 0 : this.offsets[this.offsets.length - 1];
    }

    public long getOffset(int index)
    {
        return this.offsets[index];
    }

    /** Whether there was a break just before this edit */
    public boolean isBreak(int index)
    {
        return index > 0 && this.times[index] - this.times[index - 1] > MAX_GAP;
    }

    /** Number of edits that happened up to and including this offset */
    public int countUntil(double offset)
    {
        int low = 0;
        int high = this.offsets.length;
        while (low < high)
        {
            int middle = (low + high) >>> 1;
            if (this.offsets[middle] <= offset)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        return low;
    }

    /** The real time at this offset */
    public long getTime(double offset)
    {
        if (this.times.length == 0)
        {
            return 0;
        }
        int index = Math.max(0, this.countUntil(offset) - 1);
        long time = this.times[index] + (long) Math.max(0, offset - this.offsets[index]);
        return index + 1 < this.times.length ? Math.min(time, this.times[index + 1]) : this.times[index];
    }
}
