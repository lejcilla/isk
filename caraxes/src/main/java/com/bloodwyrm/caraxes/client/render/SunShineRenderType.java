package com.bloodwyrm.caraxes.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** The sun's shine on a dragon: like the vanilla glowing-eyes pass (added on top, full-bright, unshaded, no depth
 * written). The body's is drawn from both sides, so flat pieces seen from behind (a crest's webbing) shine too. The
 * wings' is drawn from the front only, as the membranes themselves are: each membrane is two sheets in the same place
 * facing opposite ways, cut into triangles along different diagonals, and drawn from both sides they would take turns
 * in front, a pattern of squares. */
final class SunShineRenderType extends RenderType {
    private static final Function<ResourceLocation, RenderType> SHINE = Util.memoize(texture -> make("caraxes_sun_shine", texture, NO_CULL));
    private static final Function<ResourceLocation, RenderType> SHINE_FRONT = Util.memoize(
        texture -> make("caraxes_sun_shine_front", texture, CULL)
    );

    private static RenderType make(String name, ResourceLocation texture, RenderStateShard.CullStateShard cull) {
        return create(
            name,
            DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER)
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(ADDITIVE_TRANSPARENCY)
                .setCullState(cull)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false)
        );
    }

    private SunShineRenderType(
        String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean crumbling, boolean sort, Runnable setup, Runnable clear
    ) {
        super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
    }

    static RenderType shine(ResourceLocation texture) {
        return SHINE.apply(texture);
    }

    /** The shine drawn from the front only (the wings'). */
    static RenderType shineFront(ResourceLocation texture) {
        return SHINE_FRONT.apply(texture);
    }
}
