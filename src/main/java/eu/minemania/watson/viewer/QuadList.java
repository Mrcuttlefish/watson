package eu.minemania.watson.viewer;

import java.util.Arrays;

/** A list of coloured quads on the screen, and the shapes that can be made of them. */
public class QuadList
{
    /** x and y of the 4 corners of each quad */
    private float[] coords = new float[8 * 1024];
    private int[] colors = new int[1024];
    private int count;

    public void clear()
    {
        this.count = 0;
    }

    public int size()
    {
        return this.count;
    }

    public float getX(int quad, int corner)
    {
        return this.coords[quad * 8 + corner * 2];
    }

    public float getY(int quad, int corner)
    {
        return this.coords[quad * 8 + corner * 2 + 1];
    }

    public int getColor(int quad)
    {
        return this.colors[quad];
    }

    public void add(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int argb)
    {
        if (argb >>> 24 == 0)
        {
            return;
        }
        if (this.count == this.colors.length)
        {
            this.coords = Arrays.copyOf(this.coords, this.coords.length * 2);
            this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
        }
        int i = this.count * 8;
        // The game does not draw quads that are seen from behind, so all of them get the same direction
        boolean flip = (x3 - x1) * (y4 - y2) - (y3 - y1) * (x4 - x2) > 0;
        this.coords[i] = x1;
        this.coords[i + 1] = y1;
        this.coords[i + 2] = flip ? x4 : x2;
        this.coords[i + 3] = flip ? y4 : y2;
        this.coords[i + 4] = x3;
        this.coords[i + 5] = y3;
        this.coords[i + 6] = flip ? x2 : x4;
        this.coords[i + 7] = flip ? y2 : y4;
        this.colors[this.count++] = argb;
    }

    public void line(float x1, float y1, float x2, float y2, float width, int argb)
    {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.01F)
        {
            return;
        }
        float nx = -dy / length * width / 2;
        float ny = dx / length * width / 2;
        this.add(x1 + nx, y1 + ny, x1 - nx, y1 - ny, x2 - nx, y2 - ny, x2 + nx, y2 + ny, argb);
    }

    public void rect(float x1, float y1, float x2, float y2, int argb)
    {
        this.add(x1, y1, x1, y2, x2, y2, x2, y1, argb);
    }

    public void disc(float x, float y, float radius, int argb)
    {
        int steps = 12;
        for (int i = 0; i < steps; i++)
        {
            double a = Math.PI * i / steps - Math.PI / 2;
            double b = Math.PI * (i + 1) / steps - Math.PI / 2;
            float y1 = y + (float) Math.sin(a) * radius;
            float y2 = y + (float) Math.sin(b) * radius;
            float w1 = (float) Math.cos(a) * radius;
            float w2 = (float) Math.cos(b) * radius;
            this.add(x - w1, y1, x - w2, y2, x + w2, y2, x + w1, y1, argb);
        }
    }
}
