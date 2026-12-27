package eu.minemania.watson.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;
import com.mojang.blaze3d.platform.InputConstants;
import eu.minemania.watson.client.Teleport;
import eu.minemania.watson.compat.ScreenBase;
import eu.minemania.watson.data.DataManager;
import eu.minemania.watson.db.BlockEdit;
import eu.minemania.watson.db.BlockEditSet;
import eu.minemania.watson.db.TimeStamp;
import eu.minemania.watson.gui.ui.Ui;
import eu.minemania.watson.render.BlockShapes;
import eu.minemania.watson.viewer.MinedBlock;
import eu.minemania.watson.viewer.MiningModel;
import eu.minemania.watson.viewer.MiningScene;
import eu.minemania.watson.viewer.MiningStats;
import eu.minemania.watson.viewer.OrbitCamera;
import eu.minemania.watson.viewer.Palette;
import eu.minemania.watson.viewer.QuadList;
import eu.minemania.watson.viewer.Timeline;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.util.StringUtils;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Shows the edits as a 3D model that can be looked at from all sides, like in a 3D editor. */
public class GuiMiningViewer extends ScreenBase
{
    private static final int TOP = 24;
    private static final int LEFT = 172;
    private static final int RIGHT = 186;
    private static final int BOTTOM = 58;
    private static final double[] SPEEDS = {1, 10, 30, 60, 300};

    // These stay the same when the screen is opened again
    private static final OrbitCamera camera = new OrbitCamera();
    private static MiningScene.Style style = MiningScene.Style.GHOST;
    private static MiningScene.Coloring coloring = MiningScene.Coloring.BLOCK;
    private static boolean showPath = true;
    private static boolean showGrid = true;
    private static boolean showLabels = true;
    private static boolean showPlaced = false;
    private static int speed = 2;
    @Nullable
    private static BlockEditSet lastEdits;

    @Nullable
    private final Screen parent;
    private final Ui ui = new Ui();
    private final MiningScene scene = new MiningScene();
    private final QuadList background = new QuadList();
    private final QuadList foreground = new QuadList();
    private final QuadList overlay = new QuadList();
    private final Set<Integer> heldKeys = new HashSet<>();

    private MiningModel model = new MiningModel(null);
    private int revision = -1;
    /** Blocks of the visible players, without looking at the time */
    private List<MinedBlock> filtered = List.of();
    private List<MinedBlock> visible = List.of();
    private Timeline timeline = new Timeline(List.of());
    private MiningStats stats = MiningStats.of(List.of());
    /** For each player */
    private List<MiningStats> playerStats = List.of();
    private boolean sceneChanged = true;
    private boolean viewChanged = true;
    private long lastUpdate = System.nanoTime();
    private long updateDuration;
    private boolean fitted;

    private double startOffset;
    private double endOffset;
    private boolean playing;
    private long lastFrame = System.nanoTime();
    private int depositScroll;
    @Nullable
    private MinedBlock selected;

    private int lastView;
    private int viewX;
    private int viewY;
    private int viewWidth;
    private int viewHeight;
    private int dragButton = -1;
    private boolean dragged;
    private double pressX;
    private double pressY;

    public GuiMiningViewer(@Nullable Screen parent)
    {
        super(Component.translatable("watson.gui.title.viewer"));
        this.parent = parent;
    }

    @Override
    public void onClose()
    {
        this.minecraft.gui.setScreen(this.parent);
    }

    // ------------------------------------------------------------------ data

    private void updateModel()
    {
        BlockEditSet edits = DataManager.getEditSelection().getBlockEditSet();
        if (this.revision != BlockEditSet.getRevision())
        {
            boolean wasAtEnd = this.endOffset >= this.timeline.getLength();
            this.revision = BlockEditSet.getRevision();
            this.model = new MiningModel(edits);
            this.updateFilter();
            if (wasAtEnd)
            {
                this.endOffset = this.timeline.getLength();
            }
            if (this.selected != null)
            {
                Object source = this.selected.source();
                this.selected = this.model.getBlocks().stream().filter(block -> block.source() == source).findFirst().orElse(null);
            }
            if (!this.fitted && !this.filtered.isEmpty())
            {
                this.fitted = true;
                // Keep the view when the same edits are opened again
                if (lastEdits != edits)
                {
                    lastEdits = edits;
                    this.focusAll();
                    camera.finish();
                }
            }
        }
        // With a very large number of edits this takes a while, so don't do it in each frame of a replay
        long now = System.nanoTime();
        if (this.sceneChanged && (this.updateDuration == 0 || now - this.lastUpdate > this.updateDuration * 3))
        {
            this.sceneChanged = false;
            this.viewChanged = true;
            this.startOffset = Math.clamp(this.startOffset, 0.0, this.timeline.getLength());
            this.endOffset = Math.clamp(this.endOffset, this.startOffset, this.timeline.getLength());
            int from = this.startOffset <= 0 ? 0 : this.timeline.countUntil(this.startOffset - 1);
            this.visible = this.filtered.subList(Math.min(from, this.filtered.size()), Math.max(from, this.timeline.countUntil(this.endOffset)));
            this.stats = MiningStats.of(this.visible);
            List<MiningStats> all = new ArrayList<>();
            for (int i = 0; i < this.model.getPlayers().size(); i++)
            {
                int player = i;
                all.add(MiningStats.of(this.visible.stream().filter(block -> block.player() == player).toList()));
            }
            this.playerStats = all;
            this.scene.update(this.filtered, this.visible, this.model.getPlayerColors(), style, coloring, showPath);
            this.lastUpdate = System.nanoTime();
            this.updateDuration = this.lastUpdate - now;
        }
    }

    private void updateFilter()
    {
        this.filtered = this.model.getBlocks().stream().filter(block -> this.model.getPlayers().get(block.player()).isVisible() && (showPlaced || !block.created())).toList();
        this.timeline = new Timeline(this.filtered);
        this.sceneChanged = true;
        // The old scene does not belong to these players, so update it right away
        this.updateDuration = 0;
    }

    private void focusAll()
    {
        List<MinedBlock> blocks = this.visible.isEmpty() ? this.filtered : this.visible;
        if (blocks.isEmpty())
        {
            return;
        }
        int[] box = bounds(blocks);
        camera.fit(box[0], box[1], box[2], box[3] + 1, box[4] + 1, box[5] + 1);
    }

    private static int[] bounds(List<MinedBlock> blocks)
    {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (MinedBlock block : blocks)
        {
            box[0] = Math.min(box[0], block.x());
            box[1] = Math.min(box[1], block.y());
            box[2] = Math.min(box[2], block.z());
            box[3] = Math.max(box[3], block.x());
            box[4] = Math.max(box[4], block.y());
            box[5] = Math.max(box[5], block.z());
        }
        return box;
    }

    private void select(@Nullable MinedBlock block, boolean focus)
    {
        this.selected = block;
        if (block != null)
        {
            if (block.source() instanceof BlockEdit edit)
            {
                // Also select it in the world
                DataManager.getEditSelection().selectBlockEdit(edit);
            }
            if (focus)
            {
                camera.focus(block.x() + 0.5, block.y() + 0.5, block.z() + 0.5, 6);
            }
        }
    }

    /** Selects the edit before or after the selected one of the same player */
    private void step(int direction)
    {
        if (this.filtered.isEmpty())
        {
            return;
        }
        int index = this.selected == null ? direction > 0 ? -1 : this.filtered.size() : this.filtered.indexOf(this.selected);
        for (index += direction; index >= 0 && index < this.filtered.size(); index += direction)
        {
            MinedBlock block = this.filtered.get(index);
            if (this.selected == null || block.player() == this.selected.player())
            {
                this.select(block, false);
                camera.focus(block.x() + 0.5, block.y() + 0.5, block.z() + 0.5, camera.distance * Math.sin(Math.toRadians(25)));
                return;
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void draw(GuiContext ctx, int mouseX, int mouseY)
    {
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - this.lastFrame) / 1.0E9);
        this.lastFrame = now;

        this.ui.begin(ctx, this.width, this.height, mouseX, mouseY);
        this.viewX = LEFT;
        this.viewY = TOP;
        this.viewWidth = this.ui.width - LEFT - RIGHT;
        this.viewHeight = this.ui.height - TOP - BOTTOM;

        camera.setViewport(this.viewX, this.viewY, this.viewWidth, this.viewHeight);
        this.updateModel();
        this.play(seconds);
        this.updateModel();
        this.fly(seconds);
        // Everything that has influence on the view, except for the camera
        int view = Objects.hash(this.viewWidth, this.viewHeight, camera.orthographic, showGrid);
        this.viewChanged |= camera.update(seconds) | view != this.lastView;
        this.lastView = view;

        this.ui.rect(0, 0, this.ui.width, this.ui.height, Ui.BACKGROUND);
        this.drawViewport();
        this.drawToolbar();
        this.drawPlayers();
        this.drawProperties();
        this.drawTimeline();
        this.ui.end();
    }

    private void play(double seconds)
    {
        if (this.playing)
        {
            this.endOffset += seconds * 1000 * SPEEDS[speed];
            if (this.endOffset >= this.timeline.getLength())
            {
                this.endOffset = this.timeline.getLength();
                this.playing = false;
            }
            this.sceneChanged = true;
        }
    }

    private void fly(double seconds)
    {
        double move = camera.distance * seconds;
        camera.fly((this.key(InputConstants.KEY_W) - this.key(InputConstants.KEY_S)) * move,
                (this.key(InputConstants.KEY_D) - this.key(InputConstants.KEY_A)) * move,
                (this.key(InputConstants.KEY_E) - this.key(InputConstants.KEY_Q)) * move);
    }

    private int key(int key)
    {
        return this.heldKeys.contains(key) ? 1 : 0;
    }

    private void drawViewport()
    {
        this.foreground.clear();
        this.overlay.clear();

        int[] box = this.filtered.isEmpty() ? new int[]{-8, 0, -8, 8, 0, 8} : bounds(this.filtered);
        int minX = Math.floorDiv(box[0] - 4, 16) * 16;
        int minZ = Math.floorDiv(box[2] - 4, 16) * 16;
        int maxX = (Math.floorDiv(box[3] + 4, 16) + 1) * 16;
        int maxZ = (Math.floorDiv(box[5] + 4, 16) + 1) * 16;
        if (this.viewChanged)
        {
            this.viewChanged = false;
            this.background.clear();
            boolean gridBehind = camera.isAbove(box[1]);
            if (showGrid && gridBehind)
            {
                MiningScene.drawGrid(camera, this.background, minX, minZ, maxX, maxZ, box[1]);
            }
            this.scene.draw(camera, this.background);
            if (showGrid && !gridBehind)
            {
                MiningScene.drawGrid(camera, this.background, minX, minZ, maxX, maxZ, box[1]);
            }
        }

        boolean inView = this.dragButton == -1 && !this.ui.isDraggingSlider() && this.ui.isHovered(this.viewX, this.viewY, this.viewWidth, this.viewHeight) && !this.isOverGizmo(this.ui.getMouseX(), this.ui.getMouseY());
        MinedBlock hovered = inView ? this.scene.pick(this.ui.getMouseX(), this.ui.getMouseY()) : null;
        if (hovered != null)
        {
            MiningScene.drawBox(camera, this.foreground, hovered.x(), hovered.y(), hovered.z(), 0.02, 1.2F, 0xC0FFFFFF);
        }
        if (this.selected != null)
        {
            MiningScene.drawBox(camera, this.foreground, this.selected.x(), this.selected.y(), this.selected.z(), 0.06, 2, Ui.SELECTED);
        }

        this.ui.scissor(this.viewX, this.viewY, this.viewWidth, this.viewHeight);
        this.ui.quads(this.background, this.viewX, this.viewY, this.viewWidth, this.viewHeight);
        this.ui.quads(this.foreground, this.viewX, this.viewY, this.viewWidth, this.viewHeight);
        if (showGrid && !this.filtered.isEmpty())
        {
            this.drawHeights(box[0] - 2, box[2] - 2, box[3] + 3, box[5] + 3, box[1], box[4]);
        }
        if (showLabels)
        {
            this.drawDepositLabels();
        }
        this.drawGizmo();
        if (this.filtered.isEmpty())
        {
            String text = StringUtils.translate(this.model.getBlocks().isEmpty() ? "watson.gui.viewer.empty" : "watson.gui.viewer.all_hidden");
            this.ui.text(text, this.viewX + (this.viewWidth - this.ui.textWidth(text)) / 2, this.viewY + this.viewHeight / 2 - 4, Ui.TEXT_DIM);
        }
        else
        {
            this.ui.text(StringUtils.translate("watson.gui.viewer.help"), this.viewX + 6, this.viewY + this.viewHeight - 13, 0x80E4E8EF, this.viewWidth - 12);
        }
        this.ui.endScissor();

        if (hovered != null)
        {
            this.ui.setTooltip(displayName(hovered.block()),
                    this.model.getPlayers().get(hovered.player()).name() + "  " + TimeStamp.formatMonthDayTime(hovered.time()),
                    hovered.x() + " " + hovered.y() + " " + hovered.z());
        }
    }

    /** A scale next to the blocks, at the corner that is the furthest to the left */
    private void drawHeights(int minX, int minZ, int maxX, int maxZ, int minY, int maxY)
    {
        float[] point = new float[3];
        double bestX = Double.MAX_VALUE;
        int x = minX;
        int z = minZ;
        for (int i = 0; i < 4; i++)
        {
            int cornerX = (i & 1) == 0 ? minX : maxX;
            int cornerZ = (i & 2) == 0 ? minZ : maxZ;
            if (camera.project(cornerX, minY, cornerZ, point) && point[0] < bestX)
            {
                bestX = point[0];
                x = cornerX;
                z = cornerZ;
            }
        }
        double size = camera.getBlockSize() * Math.cos(Math.toRadians(camera.pitch));
        int step = 1;
        while (step * size < 22 && step < 1024)
        {
            step *= 2;
        }
        if (Math.abs(camera.pitch) > 80)
        {
            return;
        }
        this.overlay.clear();
        float[] end = new float[3];
        if (camera.project(x, minY, z, point) && camera.project(x, maxY + 1, z, end))
        {
            this.overlay.line(point[0], point[1], end[0], end[1], 0.8F, 0x70A0AEC4);
        }
        List<Integer> levels = new ArrayList<>();
        levels.add(minY);
        for (int y = Math.floorDiv(minY, step) * step + step; y <= maxY + 1; y += step)
        {
            if (y - minY >= step / 2.0)
            {
                levels.add(y);
            }
        }
        for (int y : levels)
        {
            if (camera.project(x, y, z, point))
            {
                this.overlay.line(point[0] - 3, point[1], point[0] + 3, point[1], 0.8F, 0xA0A0AEC4);
            }
        }
        this.ui.quads(this.overlay, this.viewX, this.viewY, this.viewWidth, this.viewHeight);
        for (int y : levels)
        {
            if (camera.project(x, y, z, point))
            {
                String text = "Y " + y;
                // On the other side of the line when there is no space
                boolean left = point[0] - 8 - this.ui.textWidth(text) > this.viewX;
                this.ui.text(text, (int) point[0] + (left ? -6 - this.ui.textWidth(text) : 7), (int) point[1] - 4, 0xB0A0AEC4);
            }
        }
    }

    private void drawDepositLabels()
    {
        float[] point = new float[3];
        Set<Integer> shown = new HashSet<>();
        for (MinedBlock block : this.visible)
        {
            shown.add(block.deposit());
        }
        List<int[]> used = new ArrayList<>();
        for (MiningModel.Deposit deposit : this.model.getDeposits())
        {
            MinedBlock block = deposit.first();
            if (!shown.contains(deposit.number()) || !camera.project(block.x() + 0.5, block.y() + 1.6, block.z() + 0.5, point))
            {
                continue;
            }
            String text = String.valueOf(deposit.number());
            int width = this.ui.textWidth(text) + 5;
            int x = Math.round(point[0]) - width / 2;
            int y = Math.round(point[1]) - 11;
            // Skip the ones that would cover each other. The most important deposits have the lowest number.
            if (used.stream().anyMatch(other -> Math.abs(other[0] - x) < 14 && Math.abs(other[1] - y) < 11))
            {
                continue;
            }
            used.add(new int[]{x, y});
            this.ui.rect(x, y, width, 11, 0xD014161B);
            this.ui.text(text, x + 3, y + 2, 0xFF000000 | Palette.mix(Palette.ensureVisible(block.color()), 0xFFFFFF, 0.3));
        }
    }

    // ------------------------------------------------------------------ gizmo

    private static final int GIZMO = 34;
    private static final String[] AXIS_KEYS = {"west", "east", "down", "up", "north", "south"};
    private static final int[] AXIS_COLORS = {0xE5484D, 0x5BB450, 0x4C8DFF};
    /** The yaw and pitch to look from each side */
    private static final double[][] AXIS_VIEWS = {{90, 0}, {-90, 0}, {180, -90}, {180, 90}, {0, 0}, {180, 0}};

    private int gizmoX()
    {
        return this.viewX + this.viewWidth - GIZMO - 14;
    }

    private int gizmoY()
    {
        return this.viewY + GIZMO + 14;
    }

    private boolean isOverGizmo(double x, double y)
    {
        return Math.hypot(x - this.gizmoX(), y - this.gizmoY()) < GIZMO + 9;
    }

    private static float[] axis(int side)
    {
        int sign = (side & 1) * 2 - 1;
        return camera.projectDirection(side / 2 == 0 ? sign : 0, side / 2 == 1 ? sign : 0, side / 2 == 2 ? sign : 0);
    }

    private int getHoveredAxis(double x, double y)
    {
        int result = -1;
        float depth = Float.MAX_VALUE;
        for (int side = 0; side < 6; side++)
        {
            float[] axis = axis(side);
            if (Math.hypot(x - this.gizmoX() - axis[0] * GIZMO, y - this.gizmoY() - axis[1] * GIZMO) < 8 && axis[2] < depth)
            {
                result = side;
                depth = axis[2];
            }
        }
        return result;
    }

    private void drawGizmo()
    {
        QuadList quads = this.gizmoQuads;
        quads.clear();
        if (this.isOverGizmo(this.ui.getMouseX(), this.ui.getMouseY()))
        {
            quads.disc(this.gizmoX(), this.gizmoY(), GIZMO + 9, 0x20FFFFFF);
        }
        int hovered = this.dragButton == -1 ? this.getHoveredAxis(this.ui.getMouseX(), this.ui.getMouseY()) : -1;
        List<Integer> sides = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        sides.sort((a, b) -> Float.compare(axis(b)[2], axis(a)[2]));
        for (int side : sides)
        {
            float[] axis = axis(side);
            float x = this.gizmoX() + axis[0] * GIZMO;
            float y = this.gizmoY() + axis[1] * GIZMO;
            int color = Palette.mix(AXIS_COLORS[side / 2], 0x1B1E24, Math.clamp(axis[2] * 0.35 + 0.15, 0.0, 0.5));
            if ((side & 1) == 1)
            {
                quads.line(this.gizmoX(), this.gizmoY(), x, y, 1.6F, 0xFF000000 | color);
            }
            quads.disc(x, y, 7, 0xFF000000 | (side == hovered ? 0xFFFFFF : color));
            if ((side & 1) == 0 && side != hovered)
            {
                quads.disc(x, y, 5.8F, 0xFF000000 | Palette.mix(color, 0x1B1E24, 0.65));
            }
        }
        this.ui.quads(quads, this.viewX, this.viewY, this.viewWidth, this.viewHeight);
        for (int side : sides)
        {
            float[] axis = axis(side);
            String text = StringUtils.translate("watson.gui.viewer.axis." + AXIS_KEYS[side]);
            this.ui.text(text, Math.round(this.gizmoX() + axis[0] * GIZMO - this.ui.textWidth(text) / 2F + 0.5F), Math.round(this.gizmoY() + axis[1] * GIZMO - 3.5F), side == hovered ? 0xFF14161B : axis[2] > 0.3 ? 0x90FFFFFF : 0xFFFFFFFF);
        }
        if (hovered != -1)
        {
            this.ui.setTooltip(StringUtils.translate("watson.gui.viewer.axis.look", StringUtils.translate("watson.gui.viewer.axis." + AXIS_KEYS[hovered] + ".name")));
        }
    }

    private final QuadList gizmoQuads = new QuadList();

    // ------------------------------------------------------------------ panels

    private void drawToolbar()
    {
        this.ui.rect(0, 0, this.ui.width, TOP, Ui.BORDER);
        this.ui.rect(0, 0, this.ui.width, TOP - 1, Ui.HEADER);
        int y = 4;
        this.ui.text(this.getTitle().getString(), 8, y + 4, Ui.TEXT, LEFT - 12);

        int x = LEFT;
        MiningScene.Style newStyle = MiningScene.Style.values()[this.choice("style", MiningScene.Style.values(), style.ordinal(), x, y)];
        x += this.choiceWidth("style", MiningScene.Style.values()) + 10;
        String label = StringUtils.translate("watson.gui.viewer.color_by");
        if (this.ui.width > 780)
        {
            this.ui.text(label, x, y + 4, Ui.TEXT_DIM);
            x += this.ui.textWidth(label) + 5;
        }
        MiningScene.Coloring newColoring = MiningScene.Coloring.values()[this.choice("color", MiningScene.Coloring.values(), coloring.ordinal(), x, y)];
        x += this.choiceWidth("color", MiningScene.Coloring.values()) + 10;
        if (newStyle != style || newColoring != coloring)
        {
            style = newStyle;
            coloring = newColoring;
            this.sceneChanged = true;
        }
        if (this.toolButton("all", x, y, false))
        {
            this.focusAll();
        }
        x += this.toolWidth("all") + 3;
        if (this.toolButton("ortho", x, y, camera.orthographic))
        {
            camera.orthographic = !camera.orthographic;
        }
        String close = StringUtils.translate("watson.gui.button.change_menu.close");
        int width = this.ui.textWidth(close) + 12;
        if (this.ui.button(close, this.ui.width - width - 4, y, width, false))
        {
            this.onClose();
        }
    }

    private int toolWidth(String key)
    {
        return this.ui.textWidth(StringUtils.translate("watson.gui.viewer." + key)) + 10;
    }

    private boolean toolButton(String key, int x, int y, boolean active)
    {
        return this.ui.button(StringUtils.translate("watson.gui.viewer." + key), x, y, this.toolWidth(key), active, true, StringUtils.translate("watson.gui.viewer." + key + ".hover"));
    }

    private int choice(String key, Enum<?>[] values, int active, int x, int y)
    {
        String[] texts = new String[values.length];
        String[] tooltips = new String[values.length];
        int[] widths = new int[values.length];
        for (int i = 0; i < values.length; i++)
        {
            String translation = "watson.gui.viewer." + key + "." + values[i].name().toLowerCase();
            texts[i] = StringUtils.translate(translation);
            tooltips[i] = StringUtils.translate(translation + ".hover");
            widths[i] = this.ui.textWidth(texts[i]) + 10;
        }
        return this.ui.choice(texts, tooltips, active, x, y, widths);
    }

    private int choiceWidth(String key, Enum<?>[] values)
    {
        int width = 0;
        for (Enum<?> value : values)
        {
            width += this.ui.textWidth(StringUtils.translate("watson.gui.viewer." + key + "." + value.name().toLowerCase())) + 9;
        }
        return width + 1;
    }

    private void drawPlayers()
    {
        int height = this.ui.height - TOP - BOTTOM;
        int playerRows = Math.min(this.model.getPlayers().size(), Math.max(3, (height - 200) / 16));
        int panelHeight = 24 + Math.max(1, playerRows) * 16;
        int y = this.ui.panel(0, TOP, LEFT, panelHeight, StringUtils.translate("watson.gui.viewer.players"));
        this.playerScroll = this.scroll(this.playerScroll, this.model.getPlayers().size() - playerRows, 0, TOP, LEFT, panelHeight);
        for (int i = 0; i < playerRows; i++)
        {
            MiningModel.Player player = this.model.getPlayers().get(i + this.playerScroll);
            boolean hovered = this.ui.isHovered(2, y, LEFT - 4, 16);
            if (hovered)
            {
                this.ui.rect(2, y, LEFT - 4, 16, 0x18FFFFFF);
                MiningStats own = this.playerStats.get(i + this.playerScroll);
                this.ui.setTooltip(player.name(),
                        StringUtils.translate("watson.gui.viewer.info.per_vein") + ": " + formatPerVein(own),
                        StringUtils.translate("watson.gui.viewer.info.directness") + ": " + formatDirectness(own),
                        StringUtils.translate("watson.gui.viewer.player.hover"));
            }
            this.ui.rect(7, y + 4, 8, 8, player.isVisible() ? 0xFF000000 | player.color() : 0xFF4A5160);
            if (!player.isVisible())
            {
                this.ui.rect(8, y + 5, 6, 6, Ui.BACKGROUND);
            }
            String count = String.valueOf(player.edits());
            this.ui.text(player.name(), 20, y + 4, player.isVisible() ? Ui.TEXT : 0xFF69717F, LEFT - 32 - this.ui.textWidth(count));
            this.ui.textRight(count, LEFT - 7, y + 4, Ui.TEXT_DIM);
            if (this.ui.click(2, y, LEFT - 4, 16))
            {
                if (this.minecraft.hasShiftDown())
                {
                    // Only this one
                    this.model.getPlayers().forEach(other -> other.source().setVisible(other == player));
                }
                else
                {
                    player.source().setVisible(!player.isVisible());
                }
            }
            y += 16;
        }

        int optionsHeight = 4 + 16 * 4 + 4;
        int top = TOP + panelHeight;
        int listHeight = height - panelHeight - optionsHeight;
        this.drawDeposits(top, listHeight);

        y = top + listHeight;
        this.ui.panel(0, y, LEFT, optionsHeight);
        y += 4;
        boolean path = this.option("path", y, showPath);
        boolean placed = this.option("placed", y + 48, showPlaced);
        showGrid = this.option("grid", y + 16, showGrid);
        showLabels = this.option("labels", y + 32, showLabels);
        if (path != showPath)
        {
            showPath = path;
            this.sceneChanged = true;
        }
        if (placed != showPlaced)
        {
            showPlaced = placed;
            this.updateFilter();
            this.endOffset = this.timeline.getLength();
        }
    }

    private int playerScroll;

    private boolean option(String key, int y, boolean value)
    {
        return this.ui.toggle(StringUtils.translate("watson.gui.viewer.show." + key), 3, y, LEFT - 6, value, StringUtils.translate("watson.gui.viewer.show." + key + ".hover"));
    }

    private int scroll(int value, int max, int x, int y, int width, int height)
    {
        return Math.clamp(value - (int) Math.signum(this.ui.takeScroll(x, y, width, height)) * 2, 0, Math.max(0, max));
    }

    private void drawDeposits(int top, int height)
    {
        List<MiningModel.Deposit> deposits = this.model.getDeposits().stream().filter(deposit -> this.model.getPlayers().get(deposit.first().player()).isVisible()).toList();
        int y = this.ui.panel(0, top, LEFT, height, StringUtils.translate("watson.gui.viewer.deposits", deposits.size()));
        int rows = Math.max(0, (height - 23) / 14);
        this.depositScroll = this.scroll(this.depositScroll, deposits.size() - rows, 0, top, LEFT, height);
        for (int i = 0; i < Math.min(rows, deposits.size() - this.depositScroll); i++)
        {
            MiningModel.Deposit deposit = deposits.get(i + this.depositScroll);
            MinedBlock block = deposit.first();
            boolean active = this.selected != null && this.selected.deposit() == deposit.number();
            if (active || this.ui.isHovered(2, y, LEFT - 6, 14))
            {
                this.ui.rect(2, y, LEFT - 6, 14, active ? 0x60FF9A2E : 0x18FFFFFF);
            }
            this.ui.textRight(String.valueOf(deposit.number()), 22, y + 3, Ui.TEXT_DIM);
            this.ui.rect(27, y + 3, 8, 8, 0xFF000000 | Palette.ensureVisible(block.color()));
            String level = "Y " + block.y();
            this.ui.textRight(level, LEFT - 9, y + 3, Ui.TEXT_DIM);
            this.ui.text(displayName(MiningStats.oreName(block.block())) + " ×" + deposit.size(), 39, y + 3, Ui.TEXT, LEFT - 52 - this.ui.textWidth(level));
            if (this.ui.click(2, y, LEFT - 6, 14))
            {
                this.select(block, true);
            }
            y += 14;
        }
        if (deposits.size() > rows && rows > 0)
        {
            int track = rows * 14;
            int size = Math.max(8, track * rows / deposits.size());
            this.ui.rect(LEFT - 4, top + 18 + (track - size) * this.depositScroll / (deposits.size() - rows), 2, size, 0xFF69717F);
        }
    }

    private void drawProperties()
    {
        int x = this.ui.width - RIGHT;
        int inner = RIGHT - 14;
        int height = this.ui.height - TOP - BOTTOM;
        int selectionHeight = 124;
        int y = this.ui.panel(x, TOP, RIGHT, selectionHeight, StringUtils.translate("watson.gui.viewer.selection"));
        if (this.selected == null)
        {
            this.ui.text(StringUtils.translate("watson.gui.viewer.selection.none"), x + 7, y + 2, Ui.TEXT_DIM, inner);
        }
        else
        {
            MinedBlock block = this.selected;
            this.ui.rect(x + 7, y, 8, 8, 0xFF000000 | Palette.ensureVisible(block.color()));
            this.ui.text(displayName(block.block()), x + 19, y, Ui.TEXT, inner - 12);
            this.row("player", this.model.getPlayers().get(block.player()).name(), y + 13);
            this.row("time", TimeStamp.formatMonthDayTime(block.time()), y + 25);
            this.row("position", block.x() + " " + block.y() + " " + block.z(), y + 37);
            this.row("deposit", block.deposit() == 0 ? "-" : String.valueOf(block.deposit()), y + 49);

            int half = (inner - 3) / 2;
            if (this.ui.button(StringUtils.translate("watson.gui.viewer.previous"), x + 7, y + 63, half, false, true, StringUtils.translate("watson.gui.viewer.previous.hover")))
            {
                this.step(-1);
            }
            if (this.ui.button(StringUtils.translate("watson.gui.viewer.next"), x + 10 + half, y + 63, half, false, true, StringUtils.translate("watson.gui.viewer.next.hover")))
            {
                this.step(1);
            }
            if (this.ui.button(StringUtils.translate("watson.gui.viewer.focus"), x + 7, y + 81, half, false, true, StringUtils.translate("watson.gui.viewer.focus.hover")))
            {
                this.select(block, true);
            }
            if (this.ui.button(StringUtils.translate("watson.gui.viewer.teleport"), x + 10 + half, y + 81, half, false, true, StringUtils.translate("watson.gui.viewer.teleport.hover")))
            {
                String world = block.source() instanceof BlockEdit edit ? edit.world : "";
                this.minecraft.gui.setScreen(null);
                Teleport.teleport(block.x(), block.y(), block.z(), world);
                return;
            }
        }

        int top = TOP + selectionHeight;
        y = this.ui.panel(x, top, RIGHT, height - selectionHeight, this.getPatternTitle());
        this.row("mined", String.valueOf(this.stats.mined()), y);
        this.row("active", formatDuration(this.stats.activeSeconds()), y + 12);
        this.row("level", this.stats.mined() == 0 ? "-" : "Y " + this.stats.mainLevel(), y + 24);
        this.row("veins", this.stats.valuableVeins() + " / " + this.stats.veins(), y + 36);
        this.row("per_vein", formatPerVein(this.stats), y + 48);
        double directness = this.stats.directness();
        this.row("directness", formatDirectness(this.stats), y + 60);
        this.ui.rect(x + 7, y + 71, inner, 3, 0xFF4A5160);
        if (directness > 0)
        {
            this.ui.rect(x + 7, y + 71, (int) (inner * directness), 3, 0xFF000000 | Palette.mix(0x4C8DFF, 0xFF9A2E, directness));
        }
        y += 80;

        int most = this.stats.ores().values().stream().findFirst().orElse(1);
        int bottom = TOP + height - 5;
        for (Map.Entry<String, Integer> entry : this.stats.ores().entrySet())
        {
            if (y + 14 > bottom)
            {
                break;
            }
            int color = this.oreColor(entry.getKey());
            this.ui.rect(x + 7, y, 8, 8, 0xFF000000 | color);
            this.ui.text(displayName(entry.getKey()), x + 19, y, Ui.TEXT, inner - 40);
            this.ui.textRight(String.valueOf(entry.getValue()), x + 7 + inner, y, Ui.TEXT_DIM);
            this.ui.rect(x + 7, y + 10, Math.max(1, inner * entry.getValue() / most), 1, 0xFF000000 | color);
            y += 15;
        }
    }

    private String getPatternTitle()
    {
        List<MiningModel.Player> players = this.model.getPlayers().stream().filter(MiningModel.Player::isVisible).toList();
        String name = players.size() == 1 ? players.getFirst().name() : StringUtils.translate("watson.gui.viewer.pattern.players", players.size());
        return StringUtils.translate("watson.gui.viewer.pattern", name);
    }

    private static String formatPerVein(MiningStats stats)
    {
        return stats.blocksPerValuableVein() < 0 ? "-" : String.valueOf(stats.blocksPerValuableVein());
    }

    private static String formatDirectness(MiningStats stats)
    {
        return stats.directness() < 0 ? "-" : Math.round(stats.directness() * 100) + "%";
    }

    private int oreColor(String ore)
    {
        return this.visible.stream().filter(block -> block.ore() && MiningStats.oreName(block.block()).equals(ore)).findFirst().map(block -> Palette.ensureVisible(block.color())).orElse(0xFFFFFF);
    }

    private void row(String key, String value, int y)
    {
        int x = this.ui.width - RIGHT;
        this.ui.row(StringUtils.translate("watson.gui.viewer.info." + key), value, x + 7, y, RIGHT - 14, Ui.TEXT);
        String hover = "watson.gui.viewer.info." + key + ".hover";
        String text = StringUtils.translate(hover);
        if (!text.equals(hover) && this.ui.isHovered(x + 5, y - 2, RIGHT - 10, 12))
        {
            this.ui.setTooltip(text);
        }
    }

    private void drawTimeline()
    {
        int y = this.ui.height - BOTTOM;
        this.ui.panel(0, y, this.ui.width, BOTTOM);
        int buttonX = 6;
        String key = this.playing ? "watson.gui.viewer.pause" : "watson.gui.viewer.play";
        if (this.ui.button(StringUtils.translate(key), buttonX, y + 6, 50, this.playing, !this.filtered.isEmpty(), StringUtils.translate("watson.gui.viewer.play.hover")))
        {
            this.togglePlaying();
        }
        if (this.ui.button((int) SPEEDS[speed] + "x", buttonX + 53, y + 6, 36, false, true, StringUtils.translate("watson.gui.viewer.speed.hover")))
        {
            speed = (speed + 1) % SPEEDS.length;
        }
        boolean full = this.startOffset <= 0 && this.endOffset >= this.timeline.getLength();
        if (this.ui.button(StringUtils.translate("watson.gui.viewer.reset"), buttonX + 92, y + 6, LEFT - 104, false, !full, StringUtils.translate("watson.gui.viewer.reset.hover")))
        {
            this.startOffset = 0;
            this.endOffset = this.timeline.getLength();
            this.playing = false;
            this.sceneChanged = true;
        }
        this.ui.text(StringUtils.translate("watson.gui.viewer.shown", this.visible.size(), this.filtered.size()), buttonX + 1, y + 28, Ui.TEXT_DIM, LEFT - 14);
        if (!this.filtered.isEmpty())
        {
            this.ui.text(TimeStamp.formatMonthDayTime(this.timeline.getTime(this.endOffset)), buttonX + 1, y + 41, Ui.TEXT, LEFT - 14);
        }

        int x = LEFT + 4;
        int width = this.ui.width - x - 10;
        int top = y + 6;
        int height = 33;
        this.ui.rect(x, top, width, height, Ui.BACKGROUND);
        double length = this.timeline.getLength();
        if (this.filtered.isEmpty() || length <= 0)
        {
            return;
        }

        this.drawActivity(x, top, width, height);

        int start = x + (int) Math.round(this.startOffset / length * width);
        int end = x + (int) Math.round(this.endOffset / length * width);
        this.ui.rect(x, top, start - x, height, 0xA014161B);
        this.ui.rect(end, top, x + width - end, height, 0xA014161B);
        this.ui.rect(start - 1, top - 2, 2, height + 4, 0xFFB8C2D2);
        this.ui.rect(end - 1, top - 2, 2, height + 4, Ui.SELECTED);
        this.ui.rect(end - 3, top - 3, 6, 5, Ui.SELECTED);
        this.ui.rect(start - 3, top + height - 1, 6, 5, 0xFFB8C2D2);

        double mouse = Math.clamp((this.ui.getMouseX() - x) / width, 0.0, 1.0) * length;
        // The handle of the start is at the bottom, so that both can be reached when they are at the same place
        boolean dragStart = this.ui.drag("start", start - 5, top + height / 2, 10, height / 2 + 6);
        boolean dragEnd = !dragStart && this.ui.drag("end", x - 3, top - 4, width + 6, height + 8);
        if (dragStart)
        {
            this.startOffset = Math.min(mouse, this.endOffset);
            this.sceneChanged = true;
        }
        else if (dragEnd)
        {
            this.endOffset = Math.max(mouse, this.startOffset);
            this.playing = false;
            this.sceneChanged = true;
        }
        else if (this.ui.isHovered(x, top, width, height))
        {
            this.ui.setTooltip(TimeStamp.formatMonthDayTime(this.timeline.getTime(mouse)), StringUtils.translate("watson.gui.viewer.timeline.hover"));
        }
        String first = TimeStamp.formatMonthDayTime(this.filtered.getFirst().time());
        String last = TimeStamp.formatMonthDayTime(this.filtered.getLast().time());
        this.ui.text(first, x, y + 46, Ui.TEXT_DIM);
        this.ui.textRight(last, x + width, y + 46, Ui.TEXT_DIM);
    }

    /** Number of edits over time, with a mark for each ore deposit */
    private void drawActivity(int x, int y, int width, int height)
    {
        int columns = Math.max(1, width / 3);
        int[] counts = new int[columns];
        int[] marks = new int[columns];
        Set<Integer> seen = new HashSet<>();
        double length = this.timeline.getLength();
        for (int i = 0; i < this.filtered.size(); i++)
        {
            int column = (int) Math.min(columns - 1, this.timeline.getOffset(i) / length * columns);
            MinedBlock block = this.filtered.get(i);
            counts[column]++;
            if (this.timeline.isBreak(i))
            {
                this.ui.rect(x + column * 3, y, 1, height, 0x40FFFFFF);
            }
            if (block.deposit() != 0 && seen.add(block.deposit()) && (marks[column] == 0 || MiningStats.isValuable(block.block())))
            {
                marks[column] = 0xFF000000 | Palette.ensureVisible(block.color());
            }
        }
        int most = 1;
        for (int count : counts)
        {
            most = Math.max(most, count);
        }
        for (int i = 0; i < columns; i++)
        {
            int size = counts[i] * (height - 10) / most;
            if (counts[i] > 0)
            {
                this.ui.rect(x + i * 3, y + height - Math.max(1, size), 2, Math.max(1, size), 0xFF52607A);
            }
            if (marks[i] != 0)
            {
                this.ui.rect(x + i * 3 - 1, y + 2, 4, 5, marks[i]);
            }
        }
    }

    private void togglePlaying()
    {
        this.playing = !this.playing && !this.filtered.isEmpty();
        if (this.playing && this.endOffset >= this.timeline.getLength())
        {
            this.endOffset = this.startOffset;
            this.sceneChanged = true;
        }
    }

    private static String formatDuration(long seconds)
    {
        return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private static String displayName(String id)
    {
        return BlockShapes.getBlock(id).getName().getString();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double x = event.x() / this.ui.getScale();
        double y = event.y() / this.ui.getScale();
        boolean inView = x >= this.viewX && y >= this.viewY && x < this.viewX + this.viewWidth && y < this.viewY + this.viewHeight;
        if (inView)
        {
            this.dragButton = event.button();
            this.dragged = false;
            this.pressX = x;
            this.pressY = y;
        }
        else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT)
        {
            this.ui.onMousePressed();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if (this.dragButton == -1)
        {
            return false;
        }
        double x = dx / this.ui.getScale();
        double y = dy / this.ui.getScale();
        if (!this.dragged && Math.hypot(event.x() / this.ui.getScale() - this.pressX, event.y() / this.ui.getScale() - this.pressY) < 3)
        {
            return true;
        }
        this.dragged = true;
        if (this.dragButton == InputConstants.MOUSE_BUTTON_RIGHT || this.minecraft.hasShiftDown())
        {
            camera.pan(x, y);
        }
        else
        {
            camera.orbit(-x * 0.5, y * 0.5);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        this.ui.onMouseReleased();
        if (this.dragButton != -1)
        {
            if (!this.dragged && this.dragButton == InputConstants.MOUSE_BUTTON_LEFT)
            {
                int axis = this.getHoveredAxis(this.pressX, this.pressY);
                if (axis != -1)
                {
                    camera.lookFrom(AXIS_VIEWS[axis][0], AXIS_VIEWS[axis][1]);
                }
                else if (!this.isOverGizmo(this.pressX, this.pressY))
                {
                    this.select(this.scene.pick(this.pressX, this.pressY), false);
                }
            }
            this.dragButton = -1;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical)
    {
        double x = mouseX / this.ui.getScale();
        double y = mouseY / this.ui.getScale();
        if (x >= this.viewX && y >= this.viewY && x < this.viewX + this.viewWidth && y < this.viewY + this.viewHeight)
        {
            camera.zoom(vertical);
        }
        else
        {
            this.ui.onScroll(vertical);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        this.heldKeys.add(event.key());
        switch (event.key())
        {
            case InputConstants.KEY_SPACE -> this.togglePlaying();
            case InputConstants.KEY_HOME -> this.focusAll();
            case InputConstants.KEY_F, InputConstants.KEY_NUMPADCOMMA ->
            {
                if (this.selected != null)
                {
                    this.select(this.selected, true);
                }
                else
                {
                    this.focusAll();
                }
            }
            case InputConstants.KEY_LEFT -> this.step(-1);
            case InputConstants.KEY_RIGHT -> this.step(1);
            // The same as in Blender. North is at the top when looking down.
            case InputConstants.KEY_1, InputConstants.KEY_NUMPAD1 -> camera.lookFrom(180, 0);
            case InputConstants.KEY_3, InputConstants.KEY_NUMPAD3 -> camera.lookFrom(-90, 0);
            case InputConstants.KEY_7, InputConstants.KEY_NUMPAD7 -> camera.lookFrom(180, 90);
            case InputConstants.KEY_5, InputConstants.KEY_NUMPAD5 -> camera.orthographic = !camera.orthographic;
            default ->
            {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        this.heldKeys.remove(event.key());
        return super.keyReleased(event);
    }
}
