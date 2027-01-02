package com.scpmod.client.mixin;

import com.scpmod.client.fog.HumeFogTint;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在原版算完雾数据后、写入 GPU 之前，按休谟偏离合雾色（只改 color 向量）。
 */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void scpmod$applyHumeFogTint(Camera camera, int renderDistance, DeltaTracker deltaTracker,
			float partialTick, ClientLevel level, CallbackInfoReturnable<FogData> callback) {
		FogData data = callback.getReturnValue();
		if (data != null && data.color != null) {
			HumeFogTint.apply(data.color);
		}
	}
}
