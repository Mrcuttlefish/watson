package eu.minemania.watson.gui.ui;

import java.util.ArrayList;
import java.util.List;
import eu.minemania.watson.compat.MeshElement;
import eu.minemania.watson.viewer.QuadList;
import fi.dy.masa.malilib.render.GuiContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * A small set of controls in the style of an editor. They have no state of their own: a screen
 * calls the methods while it is being drawn, and they return whether they were clicked.
 */
public class Ui
{
    public static final int BACKGROUND = 0xFF1B1E24;
    public static final int PANEL = 0xF2242831;
    public static final int HEADER = 0xFF2C313C;
    public static final int CONTROL = 0xFF363C49;
    public static final int CONTROL_HOVERED = 0xFF465064;
    public static final int BORDER = 0xFF14161B;
    public static final int ACCENT = 0xFF3D7BE0;
    public static final int SELECTED = 0xFFFF9A2E;
    public static final int TEXT = 0xFFE4E8EF;
    public static final int TEXT_DIM = 0xFF98A2B3;

    public static final int BUTTON_HEIGHT = 16;

    private final Minecraft mc = Minecraft.getInstance();
    private GuiContext ctx;
    private float scale = 1;
    private double mouseX;
    private double mouseY;
    private boolean clicked;
    private boolean mouseDown;
    private double scroll;
    private String activeSlider;
    private List<String> tooltip = List.of();

    /** Size of the screen in units of this Ui */
    public int width;
    public int height;

    /**
     * Has to be called before anything is drawn. A large GUI scale leaves too little space for an editor,
     * so when needed everything gets smaller to have the space of a 960x540 screen.
     */
    public void begin(GuiContext ctx, int screenWidth, int screenHeight, double mouseX, double mouseY)
    {
        this.ctx = ctx;
        int guiScale = Math.max(1, Math.round((float) this.mc.getWindow().getWidth() / Math.max(1, screenWidth)));
        int wanted = Math.clamp(Math.min(this.mc.getWindow().getHeight() / 480, this.mc.getWindow().getWidth() / 820), 1, guiScale);
        this.scale = (float) wanted / guiScale;
        this.width = (int) Math.ceil(screenWidth / this.scale);
        this.height = (int) Math.ceil(screenHeight / this.scale);
        this.mouseX = mouseX / this.scale;
        this.mouseY = mouseY / this.scale;
        this.tooltip = List.of();
        ctx.pose().pushMatrix();
        ctx.pose().scale(this.scale, this.scale);
    }

    public void end()
    {
        if (!this.tooltip.isEmpty())
        {
            this.drawTooltip();
        }
        this.ctx.pose().popMatrix();
        this.clicked = false;
        this.scroll = 0;
        if (!this.mouseDown)
        {
            this.activeSlider = null;
        }
    }

    public float getScale()
    {
        return this.scale;
    }

    public GuiContext getContext()
    {
        return this.ctx;
    }

    public double getMouseX()
    {
        return this.mouseX;
    }

    public double getMouseY()
    {
        return this.mouseY;
    }

    public void onMousePressed()
    {
        this.clicked = true;
        this.mouseDown = true;
    }

    public void onMouseReleased()
    {
        this.mouseDown = false;
    }

    public void onScroll(double amount)
    {
        this.scroll += amount;
    }

    public boolean isDraggingSlider()
    {
        return this.activeSlider != null;
    }

    public boolean isHovered(int x, int y, int width, int height)
    {
        return this.mouseX >= x && this.mouseY >= y && this.mouseX < x + width && this.mouseY < y + height;
    }

    /** Whether there was a click in this area. A click is only handled once. */
    public boolean click(int x, int y, int width, int height)
    {
        if (this.clicked && this.isHovered(x, y, width, height))
        {
            this.clicked = false;
            net.minecraft.client.gui.components.AbstractWidget.playButtonClickSound(this.mc.getSoundManager());
            return true;
        }
        return false;
    }

    public double takeScroll(int x, int y, int width, int height)
    {
        double amount = this.isHovered(x, y, width, height) ? this.scroll : 0;
        this.scroll = amount == 0 ? this.scroll : 0;
        return amount;
    }

    public void rect(int x, int y, int width, int height, int color)
    {
        this.ctx.fill(x, y, x + width, y + height, color);
    }

    public void panel(int x, int y, int width, int height)
    {
        this.rect(x, y, width, height, BORDER);
        this.rect(x + 1, y + 1, width - 2, height - 2, PANEL);
    }

    /** A panel with a title. Returns the y position below the title. */
    public int panel(int x, int y, int width, int height, String title)
    {
        this.panel(x, y, width, height);
        this.rect(x + 1, y + 1, width - 2, 14, HEADER);
        this.text(title, x + 6, y + 4, TEXT, width - 12);
        return y + 19;
    }

    public int textWidth(String text)
    {
        return this.mc.font.width(text);
    }

    public void text(String text, int x, int y, int color)
    {
        this.ctx.drawString(text, x, y, color, false);
    }

    /** Text that gets cut off when it is too wide */
    public void text(String text, int x, int y, int color, int maxWidth)
    {
        this.text(this.fit(text, maxWidth), x, y, color);
    }

    public String fit(String text, int maxWidth)
    {
        Font font = this.mc.font;
        if (font.width(text) <= maxWidth)
        {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("..."))) + "...";
    }

    public void textRight(String text, int right, int y, int color)
    {
        this.text(text, right - this.textWidth(text), y, color);
    }

    /** A label on the left and a value on the right */
    public void row(String label, String value, int x, int y, int width, int valueColor)
    {
        int valueWidth = this.textWidth(value);
        this.text(label, x, y, TEXT_DIM, width - valueWidth - 4);
        this.textRight(value, x + width, y, valueColor);
    }

    public boolean button(String text, int x, int y, int width, boolean active)
    {
        return this.button(text, x, y, width, active, true, null);
    }

    public boolean button(String text, int x, int y, int width, boolean active, boolean enabled, String tooltip)
    {
        boolean hovered = this.isHovered(x, y, width, BUTTON_HEIGHT);
        this.rect(x, y, width, BUTTON_HEIGHT, BORDER);
        this.rect(x + 1, y + 1, width - 2, BUTTON_HEIGHT - 2, active ? ACCENT : hovered && enabled ? CONTROL_HOVERED : CONTROL);
        String shown = this.fit(text, width - 4);
        this.text(shown, x + (width - this.textWidth(shown) + 1) / 2, y + 4, enabled ? TEXT : 0xFF69717F);
        if (hovered && tooltip != null)
        {
            this.setTooltip(tooltip);
        }
        return enabled && this.click(x, y, width, BUTTON_HEIGHT);
    }

    /** Buttons without space between them, of which one is active. Returns the index of the active one. */
    public int choice(String[] texts, String[] tooltips, int active, int x, int y, int[] widths)
    {
        for (int i = 0; i < texts.length; i++)
        {
            if (this.button(texts[i], x, y, widths[i], i == active, true, tooltips[i]))
            {
                active = i;
            }
            x += widths[i] - 1;
        }
        return active;
    }

    /** A switch with a text on the left. Returns the new value. */
    public boolean toggle(String text, int x, int y, int width, boolean value, String tooltip)
    {
        boolean hovered = this.isHovered(x, y, width, BUTTON_HEIGHT);
        if (hovered)
        {
            this.rect(x, y, width, BUTTON_HEIGHT, 0x18FFFFFF);
            if (tooltip != null)
            {
                this.setTooltip(tooltip);
            }
        }
        this.text(text, x + 4, y + 4, TEXT, width - 34);
        int left = x + width - 26;
        this.rect(left, y + 3, 22, 10, value ? ACCENT : 0xFF4A5160);
        this.rect(value ? left + 13 : left + 1, y + 4, 8, 8, TEXT);
        return this.click(x, y, width, BUTTON_HEIGHT) != value;
    }

    /** Returns the new value, from 0 to 1 */
    public double slider(String id, int x, int y, int width, double value)
    {
        boolean hovered = this.isHovered(x, y, width, BUTTON_HEIGHT);
        if (this.click(x, y, width, BUTTON_HEIGHT))
        {
            this.activeSlider = id;
        }
        if (id.equals(this.activeSlider))
        {
            value = Math.clamp((this.mouseX - x - 3) / (width - 6), 0.0, 1.0);
        }
        int knob = x + 3 + (int) Math.round(value * (width - 6));
        this.rect(x, y + 6, width, 4, 0xFF4A5160);
        this.rect(x, y + 6, knob - x, 4, ACCENT);
        this.rect(knob - 3, y + 3, 6, 10, hovered || id.equals(this.activeSlider) ? 0xFFFFFFFF : TEXT);
        return value;
    }

    /** Starts to drag something else than a slider. Returns whether this is being dragged. */
    public boolean drag(String id, int x, int y, int width, int height)
    {
        if (this.click(x, y, width, height))
        {
            this.activeSlider = id;
        }
        return id.equals(this.activeSlider);
    }

    public void setTooltip(String... lines)
    {
        List<String> result = new ArrayList<>();
        for (String line : lines)
        {
            result.addAll(List.of(line.split("\n")));
        }
        this.tooltip = result;
    }

    private void drawTooltip()
    {
        int textWidth = this.tooltip.stream().mapToInt(this::textWidth).max().orElse(0);
        int boxHeight = this.tooltip.size() * 11 + 7;
        int x = (int) Math.min(this.mouseX + 10, this.width - textWidth - 12);
        int y = (int) (this.mouseY + 14 + boxHeight > this.height ? this.mouseY - boxHeight - 4 : this.mouseY + 14);
        x = Math.max(2, x);
        this.ctx.nextStratum();
        this.rect(x - 1, y - 1, textWidth + 12, boxHeight + 2, 0xFF4A5160);
        this.rect(x, y, textWidth + 10, boxHeight, 0xFA16181D);
        for (int i = 0; i < this.tooltip.size(); i++)
        {
            this.text(this.tooltip.get(i), x + 5, y + 5 + i * 11, i == 0 ? TEXT : TEXT_DIM);
        }
    }

    public void scissor(int x, int y, int width, int height)
    {
        this.ctx.enableScissor(x, y, x + width, y + height);
    }

    public void endScissor()
    {
        this.ctx.disableScissor();
    }

    /** Draws the quads, limited to this area. They have to stay the same until the end of the frame. */
    public void quads(QuadList quads, int x, int y, int width, int height)
    {
        if (quads.size() == 0)
        {
            return;
        }
        float factor = this.scale;
        ScreenRectangle bounds = new ScreenRectangle((int) (x * factor), (int) (y * factor), (int) Math.ceil(width * factor), (int) Math.ceil(height * factor));
        this.ctx.addSimpleElement(new MeshElement(consumer -> {
            for (int quad = 0; quad < quads.size(); quad++)
            {
                int color = quads.getColor(quad);
                for (int corner = 0; corner < 4; corner++)
                {
                    consumer.addVertex(quads.getX(quad, corner) * factor, quads.getY(quad, corner) * factor, 0).setColor(color);
                }
            }
        }, bounds));
        this.ctx.nextStratum();
    }
}
