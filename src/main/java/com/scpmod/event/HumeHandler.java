package com.scpmod.event;

import com.scpmod.config.HumeConfig;
import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;
import com.scpmod.util.PlayerStateStore;
import com.scpmod.util.PlayerStates;
import com.scpmod.util.PlayerTicker;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 休谟（Hume）系统主循环。
 *
 * <p><b>趋近模型</b>：自身休谟以「先快后慢」的曲线趋近环境休谟——
 * 差值大时变化剧烈，越接近目标越缓慢，永远只是无限贴近而不会真正达到。
 *
 * <p><b>死亡条件</b>：自身休谟 ≤ 0（被同化）；环境/自身 ≥ collapseRatio（休谟场崩断）。
 * 血量上限最低 15%，绝不归零，避免循环死亡。
 */
public final class HumeHandler {
	/** 玩家原始血量上限。 */
	private static final PlayerStateStore<Double> ORIGINAL_MAX_HEALTH = PlayerStates.create();
	/** 刚离开低休谟维度的缓冲期（毫秒时间戳）。 */
	private static final PlayerStateStore<Long> GRACE_UNTIL = PlayerStates.create();
	private static final int GRACE_TICKS = 20 * 60;

	private HumeHandler() {
	}

	/** 由 SCP-3001 离开时调用，给予 60 秒缓冲。 */
	public static void grantGrace(net.minecraft.world.entity.player.Player player) {
		GRACE_UNTIL.put(player.getUUID(), System.currentTimeMillis() + GRACE_TICKS * 50L);
	}

	/** 每 20 tick 由 TickRegistry 调用。 */
	public static void tick(MinecraftServer server) {
		HumeConfig cfg = HumeConfig.get();
		PlayerTicker.forEach(server, player -> tickPlayer(player, cfg));
	}

	private static void tickPlayer(ServerPlayer player, HumeConfig cfg) {
		if (player.isSpectator() || player.isCreative()) {
			applyHealthCap(player, Hume.BASELINE, cfg);
			return;
		}

		double ambient = HumeField.getAt(player.level(), player.blockPosition());
		double own = PlayerHume.get(player);

		// ── 0) 现实锚：把休谟拉回基准（距离越近越强）
		double anchorStrength = AnchorManager.strengthAt(
				(net.minecraft.server.level.ServerLevel) player.level(), player.blockPosition());
		if (anchorStrength > 0.0D) {
			double pull = Math.max(0.2D, anchorStrength);
			own = own + (Hume.BASELINE - own) * pull;
			PlayerHume.set(player, own);
			applyHealthCap(player, own, cfg);
			return;
		}

		// ── 1) 先快后慢地趋近环境
		double diff = ambient - own;
		if (Math.abs(diff) > 0.01D) {
			double rate = Math.min(cfg.maxRate, cfg.assimilateRate * (1.0D + Math.abs(diff) / 40.0D));
			own += diff * rate;
			PlayerHume.set(player, own);
		}

		// ── 2) 死亡判定
		if (own <= 0.0D) {
			kill(player, "message.scpmod.hume.death.assimilated");
			return;
		}
		if (own > 0.0D && ambient / own >= cfg.collapseRatio) {
			kill(player, "message.scpmod.hume.death.collapse");
			return;
		}

		// ── 3) 血量上限（低休谟区 / 缓冲期不削）
		boolean lowRealityZone = ambient < cfg.lowZoneThreshold;
		Long grace = GRACE_UNTIL.get(player.getUUID());
		boolean inGrace = grace != null && System.currentTimeMillis() < grace;
		applyHealthCap(player, lowRealityZone || inGrace ? Hume.BASELINE : own, cfg);
	}

	private static void kill(ServerPlayer player, String messageKey) {
		player.sendSystemMessage(Component.translatable(messageKey), false);
		player.hurtServer((net.minecraft.server.level.ServerLevel) player.level(),
				player.level().damageSources().genericKill(), Float.MAX_VALUE);
	}

	/** 休谟 → 血量上限比例（最低 {@code minHealthRatio}，绝不归零）。 */
	private static void applyHealthCap(ServerPlayer player, double hume, HumeConfig cfg) {
		var attribute = player.getAttribute(Attributes.MAX_HEALTH);
		if (attribute == null) {
			return;
		}
		double original = ORIGINAL_MAX_HEALTH.computeIfAbsent(player.getUUID(),
				() -> player.getAttributeBaseValue(Attributes.MAX_HEALTH));
		double ratio;
		if (hume >= cfg.harmThreshold) {
			ratio = 1.0D;
		} else {
			double t = Math.max(0.0D, hume / cfg.harmThreshold);
			ratio = cfg.minHealthRatio + (1.0D - cfg.minHealthRatio) * t;
		}
		float target = (float) (original * ratio);
		if (Math.abs(attribute.getBaseValue() - target) > 0.01F) {
			attribute.setBaseValue(target);
			if (player.getHealth() > target) {
				player.setHealth(target);
			}
		}
	}

	/** 断线清理已由 PlayerStates.forget 统一处理，这里保留空实现以兼容旧调用。 */
	public static void forget(java.util.UUID uuid) {
		com.scpmod.hume.PlayerHume.forgetSync(uuid);
	}
}
