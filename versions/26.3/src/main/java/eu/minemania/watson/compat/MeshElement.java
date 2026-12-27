package eu.minemania.watson.compat;

import java.util.function.Consumer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

/** Any number of coloured quads, that are drawn as a single element of a screen. */
public record MeshElement(Consumer<VertexConsumer> mesh, ScreenRectangle bounds) implements GuiElementRenderState
{
    @Override
    public void buildVertices(VertexConsumer consumer)
    {
        this.mesh.accept(consumer);
    }

    @Override
    public RenderPipeline pipeline()
    {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup()
    {
        return TextureSetup.noTexture();
    }

    @Override
    public ScreenRectangle scissorArea()
    {
        return this.bounds;
    }
}
