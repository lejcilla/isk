package com.bloodwyrm.caraxes.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** The sun's shine on a dragon: like the vanilla glowing-eyes pass (added on top, full-bright, unshaded, no depth
 * written) but drawn from both sides, so flat pieces seen from behind (a crest's webbing) shine too. */
final class SunShineRenderType extends RenderType {
    private static final Function<ResourceLocation, RenderType> SHINE = Util.memoize(
        texture -> create(
            "caraxes_sun_shine",
            DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER)
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(ADDITIVE_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false)
        )
    );

    private SunShineRenderType(
        String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean crumbling, boolean sort, Runnable setup, Runnable clear
    ) {
        super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
    }

    static RenderType shine(ResourceLocation texture) {
        return SHINE.apply(texture);
    }
}
