package eu.minemania.watson.viewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MiningViewerTest
{
    private static final int[] COLORS = {0xFFB300, 0x803E75};

    private long time = 1_000_000;

    private MinedBlock block(int x, int y, int z, String name, int deposit)
    {
        this.time += 1000;
        return new MinedBlock(x, y, z, this.time, 0, "minecraft:" + name, 0x808080, deposit != 0, false, deposit, null);
    }

    private static OrbitCamera camera()
    {
        OrbitCamera camera = new OrbitCamera();
        camera.setViewport(0, 0, 400, 300);
        return camera;
    }

    private static OrbitCamera cameraFrom(double yaw, double pitch, double x, double y, double z)
    {
        OrbitCamera camera = camera();
        camera.lookFrom(yaw, pitch);
        camera.focus(x, y, z, 10);
        camera.finish();
        return camera;
    }

    @Test
    void targetIsInTheMiddle()
    {
        for (boolean orthographic : new boolean[]{false, true})
        {
            OrbitCamera camera = cameraFrom(37, 21, 100, -54, -300);
            camera.orthographic = orthographic;
            float[] point = new float[3];
            assertTrue(camera.project(100, -54, -300, point));
            assertEquals(200, point[0], 0.01);
            assertEquals(150, point[1], 0.01);
        }
    }

    @Test
    void northIsUpAndEastIsRightFromAbove()
    {
        OrbitCamera camera = cameraFrom(180, 90, 0, 0, 0);
        float[] north = new float[3];
        float[] east = new float[3];
        camera.project(0, 0, -5, north);
        camera.project(5, 0, 0, east);
        assertEquals(200, north[0], 0.01);
        assertTrue(north[1] < 150);
        assertTrue(east[0] > 200);
        assertEquals(150, east[1], 0.01);
    }

    @Test
    void cameraDoesNotSeeWhatIsBehind()
    {
        OrbitCamera camera = cameraFrom(0, 0, 0, 0, 0);
        assertFalse(camera.project(0, 0, -100, new float[3]));
    }

    @Test
    void everythingIsVisibleAfterFitting()
    {
        for (int yaw = 0; yaw < 360; yaw += 45)
        {
            OrbitCamera camera = cameraFrom(yaw, 30, 0, 0, 0);
            camera.fit(-10, -60, 5, 70, 14, 45);
            camera.finish();
            float[] point = new float[3];
            for (int i = 0; i < 8; i++)
            {
                assertTrue(camera.project((i & 1) == 0 ? -10 : 70, (i & 2) == 0 ? -60 : 14, (i & 4) == 0 ? 5 : 45, point));
                assertTrue(point[0] > 0 && point[0] < 400 && point[1] > 0 && point[1] < 300);
            }
        }
    }

    @Test
    void panningFollowsTheMouse()
    {
        OrbitCamera camera = cameraFrom(30, 20, 5, 5, 5);
        camera.pan(40, -25);
        camera.finish();
        float[] point = new float[3];
        camera.project(5, 5, 5, point);
        assertEquals(240, point[0], 0.5);
        assertEquals(125, point[1], 0.5);
    }

    @Test
    void hiddenSidesAreSkipped()
    {
        List<MinedBlock> blocks = List.of(this.block(0, 0, 0, "stone", 0), this.block(1, 0, 0, "stone", 0));
        MiningScene scene = new MiningScene();
        scene.update(blocks, blocks, COLORS, MiningScene.Style.SOLID, MiningScene.Coloring.BLOCK, false);
        // Straight from above only the 2 top sides are visible. Each has 3 edges: there is none between the blocks.
        QuadList quads = new QuadList();
        OrbitCamera camera = cameraFrom(180, 90, 1, 0, 0.5);
        camera.orthographic = true;
        scene.draw(camera, quads);
        assertEquals(2 + 6, quads.size());
    }

    @Test
    void allQuadsHaveTheSameDirection()
    {
        List<MinedBlock> blocks = List.of(this.block(0, 0, 0, "stone", 0), this.block(1, 1, 0, "diamond_ore", 1), this.block(5, 2, 3, "stone", 0));
        MiningScene scene = new MiningScene();
        scene.update(blocks, blocks, COLORS, MiningScene.Style.GHOST, MiningScene.Coloring.TIME, true);
        for (int yaw = 0; yaw < 360; yaw += 31)
        {
            QuadList quads = new QuadList();
            scene.draw(cameraFrom(yaw, yaw / 4.0 - 45, 2, 1, 1), quads);
            assertTrue(quads.size() > 0);
            for (int i = 0; i < quads.size(); i++)
            {
                double area = (quads.getX(i, 2) - quads.getX(i, 0)) * (quads.getY(i, 3) - quads.getY(i, 1)) - (quads.getY(i, 2) - quads.getY(i, 0)) * (quads.getX(i, 3) - quads.getX(i, 1));
                assertTrue(area <= 0.001, "Quad " + i + " would be invisible");
            }
        }
    }

    @Test
    void pickFindsTheBlockInFront()
    {
        MinedBlock front = this.block(0, 0, 0, "stone", 0);
        MinedBlock behind = this.block(0, 0, -3, "diamond_ore", 1);
        List<MinedBlock> blocks = List.of(front, behind);
        MiningScene scene = new MiningScene();
        OrbitCamera camera = cameraFrom(180, 0, 0.5, 0.5, 0.5);

        scene.update(blocks, blocks, COLORS, MiningScene.Style.SOLID, MiningScene.Coloring.BLOCK, false);
        scene.draw(camera, new QuadList());
        assertEquals(front, scene.pick(200, 150));
        assertNull(scene.pick(2, 2));

        // An ore can be selected through a see-through block
        scene.update(blocks, blocks, COLORS, MiningScene.Style.GHOST, MiningScene.Coloring.BLOCK, false);
        scene.draw(camera, new QuadList());
        assertEquals(behind, scene.pick(200, 150));
    }

    @Test
    void timelineShortensBreaks()
    {
        List<MinedBlock> blocks = new ArrayList<>();
        blocks.add(this.block(0, 0, 0, "stone", 0));
        blocks.add(this.block(1, 0, 0, "stone", 0));
        this.time += 86_400_000;
        blocks.add(this.block(2, 0, 0, "stone", 0));
        Timeline timeline = new Timeline(blocks);
        assertEquals(31_000, timeline.getLength());
        assertTrue(timeline.isBreak(2));
        assertEquals(2, timeline.countUntil(1000));
        assertEquals(3, timeline.countUntil(timeline.getLength()));
        assertEquals(blocks.get(2).time(), timeline.getTime(timeline.getLength()));
        assertEquals(0, new Timeline(List.of()).getLength());
    }

    @Test
    void goingFromVeinToVeinIsMoreDirectThanBranchMining()
    {
        List<MinedBlock> branches = new ArrayList<>();
        int deposit = 0;
        for (int z = 0; z < 40; z += 4)
        {
            for (int x = 0; x < 20; x++)
            {
                branches.add(this.block(z % 8 == 0 ? x : 19 - x, -54, z, "deepslate", 0));
            }
            if (z % 12 == 0)
            {
                branches.add(this.block(10, -55, z, "deepslate_diamond_ore", ++deposit));
            }
        }
        List<MinedBlock> direct = new ArrayList<>();
        for (int x = 0; x < 60; x++)
        {
            direct.add(this.block(x, -53, 0, "deepslate", 0));
            direct.add(this.block(x, -54, 0, "deepslate", 0));
            if (x % 15 == 14)
            {
                direct.add(this.block(x, -55, 0, "deepslate_diamond_ore", ++deposit));
            }
        }
        MiningStats branchStats = MiningStats.of(branches);
        MiningStats directStats = MiningStats.of(direct);
        assertTrue(branchStats.directness() < 0.4, "branches: " + branchStats.directness());
        assertTrue(directStats.directness() > 0.9, "direct: " + directStats.directness());
        assertEquals(4, directStats.valuableVeins());
        assertEquals(30, directStats.blocksPerValuableVein());
        assertEquals(4, directStats.ores().get("diamond_ore"));
        assertEquals(-1, MiningStats.of(List.of()).directness());
    }

    @Test
    void keysAreUniqueForNegativePositions()
    {
        assertTrue(MinedBlock.key(-1, -64, 5) != MinedBlock.key(-1, 64, 5));
        assertTrue(MinedBlock.key(-1, -1, 0) != MinedBlock.key(0, -1, -1));
        assertNotNull(this.block(-30_000_000, -64, 30_000_000, "stone", 0));
    }
}
