package eu.minemania.watson.viewer;

/**
 * A camera that orbits around a point, like in most 3D editors.
 * Uses the axes of the game: X is east, Y is up and Z is south.
 */
public class OrbitCamera
{
    private static final double FOV = Math.toRadians(50);
    public static final double NEAR = 0.1;

    public double targetX;
    public double targetY;
    public double targetZ;
    /** The horizontal direction the camera looks in: 0 is south, 90 is east */
    public double yaw = 150;
    /** 90 is straight down */
    public double pitch = 35;
    public double distance = 40;
    public boolean orthographic;

    // The camera moves smoothly to these values
    private double goalX;
    private double goalY;
    private double goalZ;
    private double goalYaw = 150;
    private double goalPitch = 35;
    private double goalDistance = 40;

    private double centerX;
    private double centerY;
    private double width = 1;
    private double height = 1;
    private double scale = 1;
    private double[] forward = new double[3];
    private double[] right = new double[3];
    private double[] up = new double[3];
    private final double[] position = new double[3];

    public void setViewport(double x, double y, double width, double height)
    {
        this.centerX = x + width / 2;
        this.centerY = y + height / 2;
        this.width = width;
        this.height = height;
        this.scale = Math.min(width, height) / 2 / Math.tan(FOV / 2);
        this.updateVectors();
    }

    /** Moves towards the goal. Returns whether anything changed. */
    public boolean update(double seconds)
    {
        double t = 1 - Math.exp(-seconds * 14);
        double before = this.targetX + this.targetY * 3 + this.targetZ * 7 + this.yaw * 11 + this.pitch * 13 + this.distance * 17;
        this.targetX = approach(this.targetX, this.goalX, t);
        this.targetY = approach(this.targetY, this.goalY, t);
        this.targetZ = approach(this.targetZ, this.goalZ, t);
        this.yaw = approach(this.yaw, this.goalYaw, t);
        this.pitch = approach(this.pitch, this.goalPitch, t);
        this.distance = approach(this.distance, this.goalDistance, t);
        this.updateVectors();
        return before != this.targetX + this.targetY * 3 + this.targetZ * 7 + this.yaw * 11 + this.pitch * 13 + this.distance * 17;
    }

    /** Skips the movement */
    public void finish()
    {
        this.update(1000);
    }

    private static double approach(double value, double goal, double t)
    {
        return Math.abs(goal - value) < 1.0E-3 ? goal : value + (goal - value) * t;
    }

    private void updateVectors()
    {
        double y = Math.toRadians(this.yaw);
        double p = Math.toRadians(this.pitch);
        this.forward = new double[]{Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
        this.right = new double[]{-Math.cos(y), 0, Math.sin(y)};
        this.up = new double[]{Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p)};
        this.position[0] = this.targetX - this.forward[0] * this.distance;
        this.position[1] = this.targetY - this.forward[1] * this.distance;
        this.position[2] = this.targetZ - this.forward[2] * this.distance;
    }

    public void orbit(double yaw, double pitch)
    {
        this.goalYaw += yaw;
        this.goalPitch = Math.clamp(this.goalPitch + pitch, -90.0, 90.0);
    }

    /** Moves the target by a distance on the screen */
    public void pan(double x, double y)
    {
        double blocks = this.distance / this.scale;
        for (int i = 0; i < 3; i++)
        {
            double move = (-this.right[i] * x + this.up[i] * y) * blocks;
            this.goalX += i == 0 ? move : 0;
            this.goalY += i == 1 ? move : 0;
            this.goalZ += i == 2 ? move : 0;
        }
    }

    /** Moves the target horizontally in the view direction, and vertically */
    public void fly(double ahead, double sideways, double vertical)
    {
        double y = Math.toRadians(this.yaw);
        this.goalX += Math.sin(y) * ahead - Math.cos(y) * sideways;
        this.goalZ += Math.cos(y) * ahead + Math.sin(y) * sideways;
        this.goalY += vertical;
    }

    public void zoom(double amount)
    {
        this.goalDistance = Math.clamp(this.goalDistance * Math.pow(0.85, amount), 2.0, 5000.0);
    }

    public void lookFrom(double yaw, double pitch)
    {
        // Take the shortest way around
        this.goalYaw = this.yaw + Math.IEEEremainder(yaw - this.yaw, 360);
        this.goalPitch = pitch;
    }

    /** Moves to where the whole box is just visible */
    public void fit(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
    {
        this.goalX = (minX + maxX) / 2;
        this.goalY = (minY + maxY) / 2;
        this.goalZ = (minZ + maxZ) / 2;
        OrbitCamera test = new OrbitCamera();
        test.orthographic = this.orthographic;
        test.targetX = this.goalX;
        test.targetY = this.goalY;
        test.targetZ = this.goalZ;
        test.yaw = this.goalYaw;
        test.pitch = this.goalPitch;
        test.distance = 4;
        test.centerX = this.centerX;
        test.centerY = this.centerY;
        test.scale = this.scale;
        float[] point = new float[3];
        boolean visible = false;
        while (!visible && test.distance < 5000)
        {
            test.distance *= 1.05;
            test.updateVectors();
            visible = true;
            for (int i = 0; i < 8 && visible; i++)
            {
                visible = test.project((i & 1) == 0 ? minX : maxX, (i & 2) == 0 ? minY : maxY, (i & 4) == 0 ? minZ : maxZ, point)
                        && Math.abs(point[0] - this.centerX) < this.width * 0.44 && Math.abs(point[1] - this.centerY) < this.height * 0.42;
            }
        }
        this.goalDistance = test.distance;
    }

    public void focus(double x, double y, double z, double radius)
    {
        this.goalX = x;
        this.goalY = y;
        this.goalZ = z;
        this.goalDistance = Math.max(4, radius / Math.sin(FOV / 2));
    }

    /**
     * Calculates the position on the screen: {x, y, depth}
     * Returns false when the position is behind the camera.
     */
    public boolean project(double x, double y, double z, float[] out)
    {
        double dx = x - this.position[0];
        double dy = y - this.position[1];
        double dz = z - this.position[2];
        double depth = dx * this.forward[0] + dy * this.forward[1] + dz * this.forward[2];
        if (!this.orthographic && depth < NEAR)
        {
            return false;
        }
        double size = this.scale / (this.orthographic ? this.distance : depth);
        out[0] = (float) (this.centerX + (dx * this.right[0] + dz * this.right[2]) * size);
        out[1] = (float) (this.centerY - (dx * this.up[0] + dy * this.up[1] + dz * this.up[2]) * size);
        out[2] = (float) depth;
        return true;
    }

    /** The order to draw things in: whatever has the highest value goes first */
    public double sortDistance(double x, double y, double z)
    {
        double dx = x - this.position[0];
        double dy = y - this.position[1];
        double dz = z - this.position[2];
        return this.orthographic ? dx * this.forward[0] + dy * this.forward[1] + dz * this.forward[2] : Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Whether the front of a plane that is perpendicular to the axis is visible */
    public boolean canSee(int axis, int sign, double plane)
    {
        return this.orthographic ? this.forward[axis] * sign < -1.0E-6 : (this.position[axis] - plane) * sign > 0;
    }

    /** The size of a block on the screen, at the target */
    public double getBlockSize()
    {
        return this.scale / this.distance;
    }

    /** Where the end of an axis is on the screen, for a gizmo with a radius of 1: {right, down, depth} */
    public float[] projectDirection(double x, double y, double z)
    {
        return new float[]{
                (float) (x * this.right[0] + z * this.right[2]),
                (float) -(x * this.up[0] + y * this.up[1] + z * this.up[2]),
                (float) (x * this.forward[0] + y * this.forward[1] + z * this.forward[2])};
    }

    public boolean isAbove(double y)
    {
        return this.orthographic ? this.pitch > 0 : this.position[1] > y;
    }
}
