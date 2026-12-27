package eu.minemania.watson.render;

import java.util.HashSet;
import java.util.Set;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import eu.minemania.watson.Watson;
import fi.dy.masa.malilib.render.MaLiLibPipelines;
import fi.dy.masa.malilib.render.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * A set of coloured lines in the world, visible through blocks, with a width in pixels.
 * The lines are kept until {@link #clear()}, so a batch only needs to be filled again when something changed.
 */
public class LineBatch
{
    private static final double NEAR = 0.05;

    private double[] coords = new double[6 * 256];
    private int[] colors = new int[256];
    private float[] widths = new float[256];
    private int count;
    private final Set<Edge> edges = new HashSet<>();

    private record Edge(double x1, double y1, double z1, double x2, double y2, double z2, int color)
    {
    }

    public void clear()
    {
        this.count = 0;
        this.edges.clear();
    }

    public int size()
    {
        return this.count;
    }

    /** Adds the edge of a block. An edge that was already added by a neighbouring block is skipped. */
    public void addEdge(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width)
    {
        if (this.edges.add(new Edge(x1, y1, z1, x2, y2, z2, argb)))
        {
            this.add(x1, y1, z1, x2, y2, z2, argb, width);
        }
    }

    public void add(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width)
    {
        if (this.count == this.colors.length)
        {
            this.coords = java.util.Arrays.copyOf(this.coords, this.coords.length * 2);
            this.colors = java.util.Arrays.copyOf(this.colors, this.colors.length * 2);
            this.widths = java.util.Arrays.copyOf(this.widths, this.widths.length * 2);
        }
        int i = this.count * 6;
        this.coords[i] = x1;
        this.coords[i + 1] = y1;
        this.coords[i + 2] = z1;
        this.coords[i + 3] = x2;
        this.coords[i + 4] = y2;
        this.coords[i + 5] = z2;
        this.colors[this.count] = argb;
        this.widths[this.count++] = width;
    }

    /** Adds an arrow that points from the first position to the second, with the head halfway. */
    public void addArrow(Vec3 from, Vec3 to, int argb, float width)
    {
        this.add(from.x, from.y, from.z, to.x, to.y, to.z, argb, width);
        Vec3 direction = to.subtract(from);
        double length = direction.length();
        if (length < 1.0E-4)
        {
            return;
        }
        // The size of the head grows with the length of the arrow, up to half a block
        double size = Math.min(0.08 * Math.sqrt(length) + 0.05, 0.5);
        Vec3 unit = direction.scale(1 / length);
        Vec3 middle = from.add(to).scale(0.5);
        Vec3 tip = middle.add(unit.scale(size));
        Vec3 tail = middle.subtract(unit.scale(size));
        Vec3 fin1 = (Math.abs(unit.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(unit).normalize().scale(size);
        Vec3 fin2 = fin1.cross(unit);
        for (Vec3 fin : new Vec3[]{fin1, fin1.scale(-1), fin2, fin2.scale(-1)})
        {
            Vec3 end = tail.add(fin);
            this.add(tip.x, tip.y, tip.z, end.x, end.y, end.z, argb, width);
        }
    }

    /** Draws the lines as quads that face the camera. Has to be called while the world is being rendered. */
    public void draw(Vec3 camera, Vec3 look)
    {
        if (this.count == 0)
        {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        // Half the size of a pixel at a distance of one block
        double pixel = Math.tan(Math.toRadians(mc.options.fov().get()) / 2) / Math.max(1, mc.getWindow().getHeight());

        try (RenderContext context = new RenderContext(() -> "watson:lines", MaLiLibPipelines.POSITION_COLOR_TRANSLUCENT_NO_DEPTH, 0))
        {
            BufferBuilder buffer = context.getBuilder();
            boolean empty = true;
            for (int line = 0; line < this.count; line++)
            {
                empty &= !this.drawLine(buffer, line, camera, look, pixel);
            }
            if (empty)
            {
                return;
            }
            try (MeshData mesh = buffer.build())
            {
                if (mesh != null)
                {
                    context.draw(mesh, false);
                }
            }
        }
        catch (Exception e)
        {
            Watson.logger.error("Could not draw the edits", e);
        }
    }

    private boolean drawLine(BufferBuilder buffer, int line, Vec3 camera, Vec3 look, double pixel)
    {
        int i = line * 6;
        double x1 = this.coords[i] - camera.x;
        double y1 = this.coords[i + 1] - camera.y;
        double z1 = this.coords[i + 2] - camera.z;
        double x2 = this.coords[i + 3] - camera.x;
        double y2 = this.coords[i + 4] - camera.y;
        double z2 = this.coords[i + 5] - camera.z;

        // Cut off the part behind the camera
        double depth1 = x1 * look.x + y1 * look.y + z1 * look.z;
        double depth2 = x2 * look.x + y2 * look.y + z2 * look.z;
        if (depth1 < NEAR && depth2 < NEAR)
        {
            return false;
        }
        if (depth1 < NEAR || depth2 < NEAR)
        {
            double t = (NEAR - depth1) / (depth2 - depth1);
            double x = x1 + (x2 - x1) * t;
            double y = y1 + (y2 - y1) * t;
            double z = z1 + (z2 - z1) * t;
            if (depth1 < NEAR)
            {
                x1 = x;
                y1 = y;
                z1 = z;
                depth1 = NEAR;
            }
            else
            {
                x2 = x;
                y2 = y;
                z2 = z;
                depth2 = NEAR;
            }
        }

        // The normal of the plane through the camera and the line, which is the same for the whole line
        double nx = y1 * z2 - z1 * y2;
        double ny = z1 * x2 - x1 * z2;
        double nz = x1 * y2 - y1 * x2;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-9)
        {
            // Seen exactly from the end
            return false;
        }
        double size1 = this.widths[line] * pixel * depth1 / length;
        double size2 = this.widths[line] * pixel * depth2 / length;
        int color = this.colors[line];
        buffer.addVertex((float) (x1 - nx * size1), (float) (y1 - ny * size1), (float) (z1 - nz * size1)).setColor(color);
        buffer.addVertex((float) (x1 + nx * size1), (float) (y1 + ny * size1), (float) (z1 + nz * size1)).setColor(color);
        buffer.addVertex((float) (x2 + nx * size2), (float) (y2 + ny * size2), (float) (z2 + nz * size2)).setColor(color);
        buffer.addVertex((float) (x2 - nx * size2), (float) (y2 - ny * size2), (float) (z2 - nz * size2)).setColor(color);
        return true;
    }
}
