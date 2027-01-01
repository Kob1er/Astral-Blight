package io.github.kob1er.astralblight.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.kob1er.astralblight.client.ClientAtmosphere;
import io.github.kob1er.astralblight.registry.ModFluidTags;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererMixin {
    @Shadow
    private static float red;
    @Shadow
    private static float green;
    @Shadow
    private static float blue;

    @Unique
    private static boolean astralblight$inIchor(ClientWorld world, Camera camera) {
        if (world == null) {
            return false;
        }
        BlockPos pos = camera.getBlockPos();
        FluidState fluid = world.getFluidState(pos);
        return fluid.isIn(ModFluidTags.ICHOR) && camera.getPos().y < pos.getY() + fluid.getHeight(world, pos);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private static void astralblight$tintFog(Camera camera, float tickDelta, ClientWorld world, int viewDistance,
                                             float skyDarkness, CallbackInfo ci) {
        if (astralblight$inIchor(world, camera)) {
            red = 0.22F;
            green = 0.02F;
            blue = 0.26F;
            RenderSystem.clearColor(red, green, blue, 0.0F);
            return;
        }
        if (ClientAtmosphere.intensity() <= 0.01F || camera.getSubmersionType() != CameraSubmersionType.NONE) {
            return;
        }
        Vec3d color = ClientAtmosphere.tintFog(new Vec3d(red, green, blue));
        red = (float) color.x;
        green = (float) color.y;
        blue = (float) color.z;
        RenderSystem.clearColor(red, green, blue, 0.0F);
    }

    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void astralblight$ichorFogDistance(Camera camera, BackgroundRenderer.FogType fogType,
                                                      float viewDistance, boolean thickFog, float tickDelta,
                                                      CallbackInfo ci) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (astralblight$inIchor(world, camera)) {
            RenderSystem.setShaderFogStart(-1.0F);
            RenderSystem.setShaderFogEnd(5.5F);
        }
    }
}
