package eu.minemania.watson.viewer;

/** Calculations with RGB colours */
public class Palette
{
    /** Dark purple to yellow. Gets lighter all the way, so it also works for people who can't see all the colours. */
    private static final int[] GRADIENT = {0x5B3A9E, 0x3F6FC4, 0x2FA3A8, 0x5CC96B, 0xF2E34C};

    /** A colour between the start (0) and the end (1) */
    public static int gradient(double value)
    {
        double position = Math.clamp(value, 0.0, 1.0) * (GRADIENT.length - 1);
        int index = Math.min((int) position, GRADIENT.length - 2);
        return mix(GRADIENT[index], GRADIENT[index + 1], position - index);
    }

    public static int mix(int a, int b, double amount)
    {
        int red = (int) ((a >> 16 & 255) * (1 - amount) + (b >> 16 & 255) * amount);
        int green = (int) ((a >> 8 & 255) * (1 - amount) + (b >> 8 & 255) * amount);
        int blue = (int) ((a & 255) * (1 - amount) + (b & 255) * amount);
        return red << 16 | green << 8 | blue;
    }

    public static int shade(int rgb, double light)
    {
        return (int) Math.min(255, (rgb >> 16 & 255) * light) << 16 | (int) Math.min(255, (rgb >> 8 & 255) * light) << 8 | (int) Math.min(255, (rgb & 255) * light);
    }

    /** Black would not be visible on the dark background */
    public static int ensureVisible(int rgb)
    {
        int brightest = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
        return brightest < 96 ? mix(rgb, 0xB4B8C0, 0.45) : rgb;
    }

    /** Makes dark colours lighter, so that thin lines are visible too */
    public static int brighten(int rgb)
    {
        double light = ((rgb >> 16 & 255) * 0.3 + (rgb >> 8 & 255) * 0.59 + (rgb & 255) * 0.11) / 255;
        return light < 0.6 ? mix(rgb, 0xFFFFFF, 0.6 - light) : rgb;
    }

    public static int alpha(int rgb, double alpha)
    {
        return (int) (Math.clamp(alpha, 0.0, 1.0) * 255) << 24 | rgb & 0xFFFFFF;
    }
}
