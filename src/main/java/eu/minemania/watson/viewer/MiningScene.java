package eu.minemania.watson.viewer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Turns mined blocks into quads on the screen. */
public class MiningScene
{
    /** How the blocks that are not an ore are drawn */
    public enum Style
    {
        GHOST,
        SOLID,
        WIRE,
        ORES
    }

    public enum Coloring
    {
        BLOCK,
        TIME,
        PLAYER,
        DEPTH
    }

    private static final int BACKGROUND = 0x1B1E24;
    /** The 4 corners of each side of a block, in the order of {@link #NORMALS} */
    private static final int[][][] CORNERS = {
            {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
            {{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}},
            {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}},
            {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            {{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}},
            {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}};
    private static final int[][] NORMALS = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
    private static final double[] LIGHT = {0.66, 0.66, 0.5, 1, 0.82, 0.82};

    /** A visible side of a block. An edge gets a line when bit 0 to 3 of edges is set. */
    private record Face(MinedBlock block, int side, int edges)
    {
    }

    private record Segment(double x1, double y1, double z1, double x2, double y2, double z2, int color)
    {
    }

    private final List<Face> faces = new ArrayList<>();
    private final List<Segment> path = new ArrayList<>();
    private Style style = Style.GHOST;
    private Coloring coloring = Coloring.BLOCK;
    private int[] playerColors = {0xFFFFFF};
    private long firstTime;
    private long lastTime;
    private int minY;
    private int maxY;

    // The faces as they were drawn last, from the back to the front
    private long[] order = new long[0];
    private int orderSize;
    /** The 4 corners of each face, NaN when it was not drawn */
    private float[] outlines = new float[0];

    /**
     * Decides what has to be drawn.
     *
     * @param all     every block, for the range of the colours
     * @param visible the blocks to draw in the order of time
     */
    public void update(List<MinedBlock> all, List<MinedBlock> visible, int[] playerColors, Style style, Coloring coloring, boolean showPath)
    {
        this.style = style;
        this.coloring = coloring;
        this.playerColors = playerColors;
        this.firstTime = all.isEmpty() ? 0 : all.getFirst().time();
        this.lastTime = all.isEmpty() ? 0 : all.getLast().time();
        this.minY = all.stream().mapToInt(MinedBlock::y).min().orElse(0);
        this.maxY = all.stream().mapToInt(MinedBlock::y).max().orElse(0);
        this.faces.clear();
        this.path.clear();

        // Only one block can be drawn at each position. Ores are more interesting than what was there later.
        Map<Long, MinedBlock> blocks = new HashMap<>();
        for (MinedBlock block : visible)
        {
            if (block.ore() || style != Style.ORES)
            {
                blocks.merge(block.key(), block, (old, now) -> old.ore() && !now.ore() ? old : now);
            }
        }
        for (MinedBlock block : blocks.values())
        {
            for (int side = 0; side < 6; side++)
            {
                int[] normal = NORMALS[side];
                MinedBlock neighbour = blocks.get(MinedBlock.key(block.x() + normal[0], block.y() + normal[1], block.z() + normal[2]));
                if (neighbour == null || block.ore() && !neighbour.ore() && style != Style.SOLID)
                {
                    this.faces.add(new Face(block, side, this.findEdges(blocks, block, side)));
                }
            }
        }
        if (showPath)
        {
            this.addPath(visible);
        }
    }

    /** Lines are only drawn where the surface ends or bends, or between different types of blocks. */
    private int findEdges(Map<Long, MinedBlock> blocks, MinedBlock block, int side)
    {
        int edges = 0;
        int[] normal = NORMALS[side];
        for (int i = 0; i < 4; i++)
        {
            int[] a = CORNERS[side][i];
            int[] b = CORNERS[side][(i + 1) % 4];
            // The direction from the middle of the side to this edge
            int x = normal[0] != 0 ? 0 : a[0] + b[0] - 1;
            int y = normal[1] != 0 ? 0 : a[1] + b[1] - 1;
            int z = normal[2] != 0 ? 0 : a[2] + b[2] - 1;
            MinedBlock next = blocks.get(MinedBlock.key(block.x() + x, block.y() + y, block.z() + z));
            MinedBlock above = blocks.get(MinedBlock.key(block.x() + x + normal[0], block.y() + y + normal[1], block.z() + z + normal[2]));
            if (next == null || above != null || next.ore() != block.ore() || block.ore() && !next.block().equals(block.block()))
            {
                edges |= 1 << i;
            }
        }
        return edges;
    }

    private void addPath(List<MinedBlock> visible)
    {
        Map<Integer, MinedBlock> last = new HashMap<>();
        for (MinedBlock block : visible)
        {
            if (block.created())
            {
                continue;
            }
            MinedBlock previous = last.get(block.player());
            if (previous == null)
            {
                last.put(block.player(), block);
                continue;
            }
            double distance = Math.sqrt(Math.pow(block.x() - previous.x(), 2) + Math.pow(block.y() - previous.y(), 2) + Math.pow(block.z() - previous.z(), 2));
            // Smaller movements only make it hard to see where the player went
            if (distance < 2)
            {
                continue;
            }
            // Short pieces can be sorted between the blocks
            int pieces = (int) Math.min(64, Math.ceil(distance / 2));
            int color = this.coloring == Coloring.TIME ? this.getColor(block) : Palette.mix(this.playerColors[block.player()], 0xFFFFFF, 0.25);
            for (int i = 0; i < pieces; i++)
            {
                double from = (double) i / pieces;
                double to = (i + 1.0) / pieces;
                this.path.add(new Segment(
                        previous.x() + 0.5 + (block.x() - previous.x()) * from, previous.y() + 0.5 + (block.y() - previous.y()) * from, previous.z() + 0.5 + (block.z() - previous.z()) * from,
                        previous.x() + 0.5 + (block.x() - previous.x()) * to, previous.y() + 0.5 + (block.y() - previous.y()) * to, previous.z() + 0.5 + (block.z() - previous.z()) * to, color));
            }
            last.put(block.player(), block);
        }
    }

    public int getColor(MinedBlock block)
    {
        return switch (this.coloring)
        {
            case BLOCK -> Palette.ensureVisible(block.color());
            case PLAYER -> this.playerColors[block.player()];
            case TIME -> Palette.gradient(this.lastTime == this.firstTime ? 0 : (double) (block.time() - this.firstTime) / (this.lastTime - this.firstTime));
            case DEPTH -> Palette.gradient(this.maxY == this.minY ? 0 : (double) (block.y() - this.minY) / (this.maxY - this.minY));
        };
    }

    public void draw(OrbitCamera camera, QuadList quads)
    {
        int total = this.faces.size() + this.path.size();
        if (this.order.length < total)
        {
            this.order = new long[total];
        }
        this.orderSize = 0;
        if (this.outlines.length < this.faces.size() * 8)
        {
            this.outlines = new float[this.faces.size() * 8];
        }

        for (int i = 0; i < this.faces.size(); i++)
        {
            Face face = this.faces.get(i);
            int axis = face.side / 2;
            int sign = (face.side & 1) * 2 - 1;
            int plane = (axis == 0 ? face.block.x() : axis == 1 ? face.block.y() : face.block.z()) + (face.side & 1);
            if (camera.canSee(axis, sign, plane))
            {
                this.addToOrder(camera.sortDistance(face.block.x() + 0.5, face.block.y() + 0.5, face.block.z() + 0.5), i);
            }
        }
        for (int i = 0; i < this.path.size(); i++)
        {
            Segment segment = this.path.get(i);
            double distance = camera.sortDistance((segment.x1 + segment.x2) / 2, (segment.y1 + segment.y2) / 2, (segment.z1 + segment.z2) / 2);
            // In front of the tunnel around it, unless that is solid
            this.addToOrder(this.style == Style.SOLID ? distance : distance - 1.5, this.faces.size() + i);
        }

        // Sorted from the front to the back
        Arrays.sort(this.order, 0, this.orderSize);
        double blockSize = camera.getBlockSize();
        float lineWidth = (float) Math.clamp(blockSize / 12, 0.6, 1.4);
        float[][] corners = new float[4][3];
        for (int i = this.orderSize - 1; i >= 0; i--)
        {
            int index = (int) this.order[i];
            if (index < this.faces.size())
            {
                this.drawFace(camera, quads, this.faces.get(index), index, corners, lineWidth);
            }
            else
            {
                Segment segment = this.path.get(index - this.faces.size());
                if (camera.project(segment.x1, segment.y1, segment.z1, corners[0]) && camera.project(segment.x2, segment.y2, segment.z2, corners[1]))
                {
                    quads.line(corners[0][0], corners[0][1], corners[1][0], corners[1][1], lineWidth + 0.6F, Palette.alpha(segment.color, 0.95));
                }
            }
        }
    }

    private void addToOrder(double distance, int index)
    {
        // The bits of a float have the same order as its value, when it is positive
        this.order[this.orderSize++] = (long) Float.floatToIntBits((float) Math.max(0, distance + 10_000)) << 32 | index;
    }

    private void drawFace(OrbitCamera camera, QuadList quads, Face face, int index, float[][] corners, float lineWidth)
    {
        MinedBlock block = face.block;
        for (int i = 0; i < 4; i++)
        {
            int[] corner = CORNERS[face.side][i];
            if (!camera.project(block.x() + corner[0], block.y() + corner[1], block.z() + corner[2], corners[i]))
            {
                this.outlines[index * 8] = Float.NaN;
                return;
            }
            this.outlines[index * 8 + i * 2] = corners[i][0];
            this.outlines[index * 8 + i * 2 + 1] = corners[i][1];
        }

        int color = this.getColor(block);
        boolean ghost = !block.ore() && this.style != Style.SOLID;
        if (ghost && this.coloring == Coloring.BLOCK)
        {
            // All of the stone looks the same, so show who dug it
            color = Palette.mix(color, this.playerColors[block.player()], 0.55);
        }
        // Things that are far away fade a bit
        double fade = camera.orthographic ? 0 : Math.clamp((corners[0][2] / camera.distance - 1) * 0.35, 0.0, 0.5);
        int base = Palette.mix(Palette.shade(color, LIGHT[face.side]), BACKGROUND, fade);
        double fill = !ghost ? 1 : this.style == Style.WIRE ? 0.04 : 0.17;
        quads.add(corners[0][0], corners[0][1], corners[1][0], corners[1][1], corners[2][0], corners[2][1], corners[3][0], corners[3][1], Palette.alpha(base, fill));

        int line = Palette.alpha(ghost ? Palette.mix(color, BACKGROUND, fade) : Palette.shade(base, 0.45), ghost ? 0.6 : 0.9);
        for (int i = 0; i < 4; i++)
        {
            if ((face.edges & 1 << i) != 0)
            {
                float[] a = corners[i];
                float[] b = corners[(i + 1) % 4];
                quads.line(a[0], a[1], b[0], b[1], lineWidth, line);
            }
        }
    }

    /** The block at this position of the screen, or null. Ores are found through the see-through tunnels. */
    public MinedBlock pick(double x, double y)
    {
        MinedBlock result = null;
        for (int i = 0; i < this.orderSize; i++)
        {
            int index = (int) this.order[i];
            if (index < this.faces.size() && contains(this.outlines, index * 8, x, y))
            {
                MinedBlock block = this.faces.get(index).block;
                if (block.ore() || this.style == Style.SOLID)
                {
                    return result != null && this.style == Style.SOLID ? result : block;
                }
                if (result == null)
                {
                    result = block;
                }
            }
        }
        return result;
    }

    private static boolean contains(float[] quads, int start, double x, double y)
    {
        if (Float.isNaN(quads[start]))
        {
            return false;
        }
        boolean positive = false;
        boolean negative = false;
        for (int i = 0; i < 4; i++)
        {
            int next = (i + 1) % 4;
            double x1 = quads[start + i * 2];
            double y1 = quads[start + i * 2 + 1];
            double side = (quads[start + next * 2] - x1) * (y - y1) - (quads[start + next * 2 + 1] - y1) * (x - x1);
            positive |= side > 0;
            negative |= side < 0;
        }
        return positive != negative;
    }

    /** Draws the edges of a block in front of everything */
    public static void drawBox(OrbitCamera camera, QuadList quads, double x, double y, double z, double grow, float width, int argb)
    {
        float[] a = new float[3];
        float[] b = new float[3];
        for (int axis = 0; axis < 3; axis++)
        {
            for (int i = 0; i < 4; i++)
            {
                double[] from = {-grow, -grow, -grow};
                from[(axis + 1) % 3] = (i & 1) != 0 ? 1 + grow : -grow;
                from[(axis + 2) % 3] = (i & 2) != 0 ? 1 + grow : -grow;
                double[] to = from.clone();
                to[axis] = 1 + grow;
                if (camera.project(x + from[0], y + from[1], z + from[2], a) && camera.project(x + to[0], y + to[1], z + to[2], b))
                {
                    quads.line(a[0], a[1], b[0], b[1], width, argb);
                }
            }
        }
    }

    /** Draws a horizontal grid with lines at each block (when close enough) and each chunk. */
    public static void drawGrid(OrbitCamera camera, QuadList quads, int minX, int minZ, int maxX, int maxZ, double y)
    {
        int step = camera.getBlockSize() > 9 && maxX - minX <= 128 && maxZ - minZ <= 128 ? 1 : 16;
        while ((long) (maxX - minX) / step > 160 || (long) (maxZ - minZ) / step > 160)
        {
            step *= 2;
        }
        for (int pass = 0; pass < 2; pass++)
        {
            for (int x = Math.floorDiv(minX, step) * step; x <= maxX; x += step)
            {
                if ((x & 15) == 0 == (pass == 1))
                {
                    gridLine(camera, quads, x, y, minZ, x, y, maxZ, x, pass == 1);
                }
            }
            for (int z = Math.floorDiv(minZ, step) * step; z <= maxZ; z += step)
            {
                if ((z & 15) == 0 == (pass == 1))
                {
                    gridLine(camera, quads, minX, y, z, maxX, y, z, z, pass == 1);
                }
            }
        }
    }

    private static void gridLine(OrbitCamera camera, QuadList quads, double x1, double y1, double z1, double x2, double y2, double z2, int coordinate, boolean chunk)
    {
        float[] a = new float[3];
        float[] b = new float[3];
        // Pieces, because a part of the line can be behind the camera
        int pieces = 8;
        for (int i = 0; i < pieces; i++)
        {
            double from = (double) i / pieces;
            double to = (i + 1.0) / pieces;
            if (camera.project(x1 + (x2 - x1) * from, y1, z1 + (z2 - z1) * from, a) && camera.project(x1 + (x2 - x1) * to, y2, z1 + (z2 - z1) * to, b))
            {
                quads.line(a[0], a[1], b[0], b[1], chunk ? 0.9F : 0.5F, chunk ? 0x50A0AEC4 : 0x24A0AEC4);
            }
        }
    }
}
