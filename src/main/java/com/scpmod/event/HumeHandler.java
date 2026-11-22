package com.scpmod.event;

import com.scpmod.config.HumeConfig;
import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 休谟（Hume）系统主循环。
 *
 * <p><b>趋近模型</b>：自身休谟以「先快后慢」的曲线趋近环境休谟——
 * 差值大时变化剧烈，越接近目标越缓慢，永远只是无限贴近而不会真正达到
 * （形态对应 y = 1/x^a 双曲线，环境休谟就是那条水平渐近线）。
 *
 * <p><b>死亡条件</b>（按比值判定，与用户确认）：
 * <ul>
 *   <li>自身休谟 ≤ 0：被现实完全同化；</li>
 *   <li>环境/自身 ≥ ratio 阈值：休谟场被两侧拉扯崩断（斯克兰顿式死亡）；</li>
 *   <li>血量上限最低不会 ≤ 0（下限 15%），避免循环死亡。</li>
 * </ul>
 */
public final class HumeHandler {
	private static int counter;

	/** 低于此值开始削减血量上限。 */
	private static final double HARM_THRESHOLD = 40.0D;
	/** 血量上限最低比例（关键：不为 0，避免上限归零导致循环死亡）。 */
	private static final double MIN_CAP_RATIO = 0.15D;

	/** 玩家「原始」血量上限（未被休谟削减过）。 */
	private static final java.util.Map<java.util.UUID, Double> ORIGINAL_MAX_HEALTH = new java.util.HashMap<>();
	/** 刚离开低休谟维度的缓冲期（毫秒时间戳）。 */
	private static final java.util.Map<java.util.UUID, Long> GRACE_UNTIL = new java.util.HashMap<>();
	/** 玩家在 SCP-3001 内已停留的 tick 数。 */
	private static final java.util.Map<java.util.UUID, Integer> INSIDE_TICKS = new java.util.HashMap<>();
	private static final int GRACE_TICKS = 20 * 60;

	private HumeHandler() {
	}

	/** 由 Scp3001Handler 在玩家离开时调用，给予 60 秒缓冲。 */
	public static void grantGrace(net.minecraft.world.entity.player.Player player) {
		GRACE_UNTIL.put(player.getUUID(), System.currentTimeMillis() + GRACE_TICKS * 50L);
	}

	public static void tick(MinecraftServer server) {
		if (++counter % 20 != 0) {
			return;
		}
		HumeConfig cfg = HumeConfig.get();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || player.isCreative()) {
				applyHealthCap(player, Hume.BASELINE);
				continue;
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
				applyHealthCap(player, own);
				continue;
			}

			// ── 1) 先快后慢地趋近环境（双曲线形态）
			double diff = ambient - own;
			if (Math.abs(diff) > 0.01D) {
				double rate = Math.min(cfg.maxRate, cfg.assimilateRate * (1.0D + Math.abs(diff) / 40.0D));
				own += diff * rate;
				PlayerHume.set(player, own);
			}

			// ── 2) 死亡判定
			if (own <= 0.0D) {
				kill(player, "message.scpmod.hume.death.assimilated");
				continue;
			}
			// 比值判定：环境远比自身「浓稠」→ 休谟场崩断
			if (own > 0.0D && ambient / own >= cfg.collapseRatio) {
				kill(player, "message.scpmod.hume.death.collapse");
				continue;
			}

			// ── 3) 血量上限（低休谟区不削，见 lowZoneThreshold）
			boolean lowRealityZone = ambient < cfg.lowZoneThreshold;
			Long grace = GRACE_UNTIL.get(player.getUUID());
			boolean inGrace = grace != null && System.currentTimeMillis() < grace;
			if (lowRealityZone || inGrace) {
				applyHealthCap(player, Hume.BASELINE);
			} else {
				applyHealthCap(player, own);
			}

			// ── 4) SCP-3001 内：物品腐坏 + 精神恶化
			if (player.level().dimension().equals(com.scpmod.dimension.ModDimensions.SCP_3001)) {
				Scp3001Handler.decayTick(player);
				int inside = INSIDE_TICKS.merge(player.getUUID(), 20, Integer::sum);
				Scp3001Handler.ambientTick(player, inside);
				Scp3001Handler.lowHumeEffect(player, own);
			} else {
				INSIDE_TICKS.remove(player.getUUID());
			}
		}
	}

	private static void kill(ServerPlayer player, String messageKey) {
		player.sendSystemMessage(Component.translatable(messageKey), false);
		player.hurtServer((net.minecraft.server.level.ServerLevel) player.level(),
				player.level().damageSources().genericKill(), Float.MAX_VALUE);
	}

	/**
	 * 休谟 → 血量上限比例。
	 *
	 * <p><b>关键保护</b>：最低比例固定为 15%，绝不会变成 0 或负数。
	 * 否则上限归零 → 玩家立即死亡 → 重生后休谟仍低 → 循环死亡。
	 */
	private static void applyHealthCap(ServerPlayer player, double hume) {
		var attribute = player.getAttribute(Attributes.MAX_HEALTH);
		if (attribute == null) {
			return;
		}
		double original = ORIGINAL_MAX_HEALTH.computeIfAbsent(player.getUUID(),
				uuid -> player.getAttributeBaseValue(Attributes.MAX_HEALTH));
		double ratio;
		if (hume >= HARM_THRESHOLD) {
			ratio = 1.0D;
		} else {
			double t = Math.max(0.0D, hume / HARM_THRESHOLD);
			ratio = MIN_CAP_RATIO + (1.0D - MIN_CAP_RATIO) * t;
		}
		float target = (float) (original * ratio);
		if (Math.abs(attribute.getBaseValue() - target) > 0.01F) {
			attribute.setBaseValue(target);
			if (player.getHealth() > target) {
				player.setHealth(target);
			}
		}
	}

	/** 玩家退出时清理记录（由 ServerPlayConnectionEvents 调用）。 */
	public static void forget(java.util.UUID uuid) {
		ORIGINAL_MAX_HEALTH.remove(uuid);
		GRACE_UNTIL.remove(uuid);
		INSIDE_TICKS.remove(uuid);
		com.scpmod.hume.PlayerHume.forgetSync(uuid);
	}
}
