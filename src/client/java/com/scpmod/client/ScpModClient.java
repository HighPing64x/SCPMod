package com.scpmod.client;

import com.scpmod.client.hud.HumeHud;
import com.scpmod.client.fog.HumeFogTint;
import com.scpmod.client.model.Scp131Model;
import com.scpmod.client.model.Scp173Model;
import com.scpmod.client.screen.AnchorPanelScreen;
import com.scpmod.client.screen.HumeDetectorScreen;
import com.scpmod.client.screen.ScpArchiveScreen;
import com.scpmod.client.render.Scp131Renderer;
import com.scpmod.client.render.Scp173Renderer;
import com.scpmod.content.ModEntities;
import com.scpmod.content.ModFluids;
import com.scpmod.content.ModItems;
import com.scpmod.net.AnchorPanelPayload;
import com.scpmod.net.DetectorPanelPayload;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

public class ScpModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModelLayerRegistry.registerModelLayer(Scp173Model.LAYER_LOCATION, Scp173Model::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(Scp131Model.LAYER_LOCATION, Scp131Model::createBodyLayer);
		EntityRendererRegistry.register(ModEntities.SCP_173, Scp173Renderer::new);
		EntityRendererRegistry.register(ModEntities.SCP_131, Scp131Renderer::new);
		// 接收休谟同步包
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
				com.scpmod.hume.HumeSyncPayload.TYPE,
				(payload, context) -> com.scpmod.hume.PlayerHume.setClientValues(
						payload.own(), payload.ambient(), payload.reference()));
		// 现实锚面板：右键后服务端发来快照 → 打开或刷新面板；切换后也会回传新状态。
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
				AnchorPanelPayload.TYPE, (payload, context) -> context.client().execute(() -> {
					Minecraft minecraft = context.client();
					if (minecraft.gui.screen() instanceof AnchorPanelScreen screen
							&& screen.pos().equals(payload.pos())
							&& screen.dimension().equals(payload.dimension())) {
						screen.update(payload.ambient(), payload.own(), payload.active());
					} else if (payload.open() && minecraft.player != null) {
						minecraft.setScreenAndShow(new AnchorPanelScreen(payload.pos(), payload.dimension(),
								payload.ambient(), payload.own(), payload.active()));
					}
				}));
		// 探测器面板：首次右键与每秒刷新都走这里；同一方块刷新已有面板，否则新开。
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
				DetectorPanelPayload.TYPE, (payload, context) -> context.client().execute(() -> {
					Minecraft minecraft = context.client();
					if (minecraft.gui.screen() instanceof HumeDetectorScreen screen && screen.pos().equals(payload.pos())) {
						screen.update(payload.ambient(), payload.signal(), payload.history());
					} else if (payload.open() && minecraft.player != null) {
						minecraft.setScreenAndShow(new HumeDetectorScreen(payload.pos(),
								payload.ambient(), payload.signal(), payload.history()));
					}
				}));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
				(handler, client) -> {
					// 切换世界/服务器时同时清掉雾色动画与客户端缓存的休谟读数。
					HumeFogTint.reset();
					com.scpmod.hume.PlayerHume.resetClientValues();
				});
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("scpmod", "hume_hud"), new HumeHud());
		FluidRenderingRegistry.register(ModFluids.SCP_006, ModFluids.SCP_006_FLOWING,
				new FluidModel.Unbaked(
						new Material(Identifier.fromNamespaceAndPath("minecraft", "block/water_still")),
						new Material(Identifier.fromNamespaceAndPath("minecraft", "block/water_flow")),
						new Material(Identifier.fromNamespaceAndPath("minecraft", "block/water_overlay")),
						state -> 0xFF3FC8D0),
				new net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler() {
				});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() && player.getItemInHand(hand).is(ModItems.SCP_DOCUMENT)) {
				net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
				// 调度到客户端主线程打开界面（避免在服务端线程调用 setScreen）。
				Minecraft.getInstance().execute(() ->
						Minecraft.getInstance().setScreenAndShow(new ScpArchiveScreen(stack)));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}
}
