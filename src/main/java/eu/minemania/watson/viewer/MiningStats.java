package eu.minemania.watson.viewer;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Describes how somebody was mining.
 *
 * @param mined          number of blocks that were broken
 * @param ores           number of broken blocks for each type of ore, the highest number first
 * @param veins          number of ore deposits
 * @param valuableVeins  number of deposits of ores that x-rayers look for
 * @param activeSeconds  time spent, without the breaks
 * @param mainLevel      height where most blocks were broken
 * @param directness     from 0 to 1, how close to a straight line the route between the valuable deposits was. -1 when there are too few.
 */
public record MiningStats(int mined, Map<String, Integer> ores, int veins, int valuableVeins, long activeSeconds, int mainLevel, double directness)
{
    /** A longer time between two edits counts as a break */
    public static final long BREAK = 60_000;
    /** Smaller movements are part of digging a tunnel that is more than one block wide or high */
    private static final double STEP = 4;

    /** The blocks have to be in the order of time */
    public static MiningStats of(List<MinedBlock> blocks)
    {
        int mined = 0;
        Map<String, Integer> ores = new TreeMap<>();
        Map<Integer, Integer> levels = new TreeMap<>();
        Set<Integer> veins = new HashSet<>();
        Set<Integer> valuable = new HashSet<>();
        long active = 0;
        Map<Integer, Long> lastTimes = new LinkedHashMap<>();
        Map<Integer, Route> routes = new LinkedHashMap<>();

        for (MinedBlock block : blocks)
        {
            Long last = lastTimes.put(block.player(), block.time());
            if (last != null && block.time() - last <= BREAK)
            {
                active += block.time() - last;
            }
            if (block.created())
            {
                continue;
            }
            mined++;
            levels.merge(block.y(), 1, Integer::sum);
            Route route = routes.computeIfAbsent(block.player(), player -> new Route());
            route.moveTo(block);
            if (block.ore())
            {
                ores.merge(oreName(block.block()), 1, Integer::sum);
                if (block.deposit() != 0)
                {
                    veins.add(block.deposit());
                    if (isValuable(block.block()) && valuable.add(block.deposit()))
                    {
                        route.reachVein(block);
                    }
                }
            }
        }

        double straight = 0;
        double travelled = 0;
        for (Route route : routes.values())
        {
            straight += route.straight;
            travelled += route.travelledBetweenVeins;
        }
        int level = levels.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(0);
        Map<String, Integer> sorted = new LinkedHashMap<>();
        ores.entrySet().stream().sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        return new MiningStats(mined, sorted, veins.size(), valuable.size(), active / 1000, level, travelled > 0 ? Math.min(1, straight / travelled) : -1);
    }

    /** Number of other blocks that were broken for each valuable deposit, or -1 without any */
    public int blocksPerValuableVein()
    {
        return this.valuableVeins == 0 ? -1 : (this.mined - this.ores.values().stream().mapToInt(Integer::intValue).sum()) / this.valuableVeins;
    }

    public static boolean isValuable(String block)
    {
        return block.contains("diamond") || block.contains("ancient_debris") || block.contains("emerald");
    }

    /** The same name for the variants of an ore */
    public static String oreName(String block)
    {
        return block.substring(block.indexOf(':') + 1).replace("deepslate_", "").replace("nether_gold", "gold");
    }

    private static class Route
    {
        private MinedBlock position;
        private MinedBlock lastVein;
        private double travelled;
        private double travelledBetweenVeins;
        private double straight;

        private void moveTo(MinedBlock block)
        {
            double distance = this.position == null ? 0 : distance(this.position, block);
            if (this.position == null || distance >= STEP)
            {
                this.travelled += distance;
                this.position = block;
            }
        }

        private void reachVein(MinedBlock block)
        {
            if (this.lastVein != null)
            {
                double distance = distance(this.lastVein, block);
                this.straight += distance;
                this.travelledBetweenVeins += Math.max(distance, this.travelled + distance(this.position, block));
            }
            this.lastVein = block;
            this.travelled = 0;
            this.position = block;
        }

        private static double distance(MinedBlock a, MinedBlock b)
        {
            double x = a.x() - b.x();
            double y = a.y() - b.y();
            double z = a.z() - b.z();
            return Math.sqrt(x * x + y * y + z * z);
        }
    }
}
