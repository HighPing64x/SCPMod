package com.scpmod;

import com.scpmod.command.ScpCommand;
import com.scpmod.config.AnomalyConfig;
import com.scpmod.config.EventConfig;
import com.scpmod.config.ScpModConfig;
import com.scpmod.content.ModBlockEntities;
import com.scpmod.content.ModBlocks;
import com.scpmod.content.ModCreativeTabs;
import com.scpmod.content.ModEffects;
import com.scpmod.content.ModEntities;
import com.scpmod.content.ModFluids;
import com.scpmod.content.ModItems;
import com.scpmod.content.ModSounds;
import com.scpmod.content.ModStructures;
import com.scpmod.event.AnomalyController;
import com.scpmod.event.BreachEventManager;
import com.scpmod.event.HumeHandler;
import com.scpmod.event.ScpModStats;
import com.scpmod.event.ServerTickHandler;
import com.scpmod.scp.ScpRegistry;
import com.scpmod.structure.StructureDiagnostics;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point of the SCP containment framework (M1: foundation layer).
 *
 * <p>Registration order matters: blocks -> block entity types -> items -> SCP registry -> commands.
 */
public class ScpMod implements ModInitializer {
	public static final String MOD_ID = "scpmod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	/** Custom damage type used by SCP-173 (drives the death message, see data/scpmod/damage_type/neck_snap.json). */
	public static final ResourceKey<DamageType> NECK_SNAP = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "neck_snap"));

	@Override
	public void onInitialize() {
		ScpModConfig.load();
		EventConfig.load();
		ScpModStats.load();
		AnomalyConfig.load();
		com.scpmod.config.HumeConfig.load();

		ModFluids.register();
		ModBlocks.register();
		ModBlockEntities.register();
		ModItems.register();
		ModSounds.register();
		ModEffects.register();
		ModCreativeTabs.register();
		ModEntities.register();
		ModStructures.register();
		com.scpmod.dimension.ModDimensions.register();
		ScpRegistry.bootstrap();

		ScpCommand.register();
		ServerTickHandler.register();
		StructureDiagnostics.register();
		BreachEventManager.init();
		// 面板/探测器相关的 C2S/S2C 包与服务端校验
		com.scpmod.net.ServerNetworking.register();
		// 注册休谟同步包（服务端 → 客户端）
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay()
				.register(com.scpmod.hume.HumeSyncPayload.TYPE, com.scpmod.hume.HumeSyncPayload.CODEC);
		
		
		// 玩家重生时重置异常的目标状态（保证重生保护从重生瞬间开始计时）。
		// 玩家断开时清理休谟缓存（避免 UUID 泄漏）
		// 服务器停止时清空锚集合（避免跨存档残留）
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			com.scpmod.event.AnchorManager.clear();
			com.scpmod.event.BreachEventManager.stop();
			com.scpmod.util.PlayerStates.clearAll();
			com.scpmod.hume.HumeField.clear();
			com.scpmod.event.Scp3001Handler.clear();
			com.scpmod.event.AnomalyController.clearRuntime();
		});
		// 玩家断线：一次性清理全部受管状态（无需再逐个 forget）
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			java.util.UUID uuid = handler.getPlayer().getUUID();
			com.scpmod.util.PlayerStates.forget(uuid);
			HumeHandler.forget(uuid);
			AnomalyController.forget(uuid);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			AnomalyController.noteRespawn(newPlayer);
			// 死亡后休谟回到基准，避免带着致死低休谟反复死亡。
			com.scpmod.hume.PlayerHume.set(newPlayer, com.scpmod.hume.Hume.BASELINE);
			if (newPlayer.level().dimension().equals(com.scpmod.dimension.ModDimensions.SCP_3001)) {
				com.scpmod.event.Scp3001Handler.leave(newPlayer);
			}
		});
		// 玩家加入：旧版存档若滞留在红现实高空，立即移回地面。
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				com.scpmod.event.Scp3001Handler.onJoin(handler.getPlayer()));

		LOGGER.info("[scpmod] framework initialised: blocks={}, scps={}, tickHandlers={}",
				ModBlocks.count(), ScpRegistry.size(), com.scpmod.util.TickRegistry.count());
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
