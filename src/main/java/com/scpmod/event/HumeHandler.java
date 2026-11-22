package com.scpmod.event;

import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 休谟系统主循环。
 *
 * <p><b>趋近模型</b>：自身休谟以「先快后慢」的曲线趋近环境休谟——
 * 差值大时变化剧烈，越接近目标越缓慢，永远只是无限贴近而不会真正达到
 * （形态对应 y = 1/x^a 这类双曲线，环境休谟就是那条水平渐近线）。
 *
 * <p><b>死亡条件</b>：
 * <ul>
 *   <li>自身休谟 ≤ 0：被现实完全同化，当场死亡；</li>
 *   <li>自身休谟过低且环境休谟过高：休谟场被两侧拉扯崩断（斯克兰顿博士就是这么死的）；</li>
 * </ul>
 * 此外自身休谟越低，**血量上限**会按比例被削掉，作为缓刑阶段的体现。
 */
public final class HumeHandler {
	private static int counter;


	/** 刚离开低休谟维度的玩家获得一段缓冲期（避免一出门就被撕裂）。 */
	private static final java.util.Map<java.util.UUID, Long> GRACE_UNTIL = new java.util.HashMap<>();
	private static final int GRACE_TICKS = 20 * 60;

	/** 由 Scp3001Handler 在玩家离开时调用，给予缓冲。 */
	public static void grantGrace(net.minecraft.world.entity.player.Player player) {
		GRACE_UNTIL.put(player.getUUID(), System.currentTimeMillis() + GRACE_TICKS * 50L);
	}

	private HumeHandler() {
	}

	public static void tick(MinecraftServer server) {
		if (++counter % 20 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || player.isCreative()) {
				// 创造/旁观不参与同化；但保证血量上限回到原始值（防止切回生存后残留削减）
				applyHealthCap(player, com.scpmod.hume.Hume.BASELINE);
				continue;
			}
			double ambient = HumeField.get(player.level());
			double own = PlayerHume.get(player);

			// ── 0) 现实锚覆盖时：休谟被强制固定在基准值（原文 SRA 的作用）
			if (AnchorManager.isAnchored((net.minecraft.server.level.ServerLevel) player.level(),
					player.blockPosition())) {
				if (Math.abs(own - Hume.BASELINE) > 0.01D) {
					PlayerHume.set(player, own + (Hume.BASELINE - own) * 0.2D);
					applyHealthCap(player, PlayerHume.get(player));
				}
				continue;
			}

			// ── 1) 先快后慢地趋近环境（双曲线形态：差值越大步长越大）
			double diff = ambient - own;
			if (Math.abs(diff) > 0.01D) {
				com.scpmod.config.HumeConfig cfg = com.scpmod.config.HumeConfig.get();
				double rate = Math.min(cfg.maxRate, cfg.assimilateRate * (1.0D + Math.abs(diff) / 40.0D));
				own += diff * rate;
				PlayerHume.set(player, own);
			}

			// ── 2) 死亡判定
			if (own <= 0.0D) {
				kill(player, "message.scpmod.hume.death.assimilated");
				continue;
			}
			com.scpmod.config.HumeConfig c = com.scpmod.config.HumeConfig.get();
			if (own < c.collapseOwn && ambient > c.collapseAmbient) {
				kill(player, "message.scpmod.hume.death.collapse");
				continue;
			}

			// ── 3) 缓刑：血量上限随休谟下降
			// 原文关键：在 SCP-3001 这类**低休谟环境**里，即使物质腐坏、组织崩解，
			// 「生物/电子功能仍不受影响」——斯克兰顿博士因此在里面活了 5 年 11 个月。
			// 所以只有在**离开低休谟环境、置身浓稠现实**时，休谟差才会真正撕裂身体。
			boolean lowRealityZone = ambient < 50.0D;
			if (lowRealityZone) {
				// 低休谟区：不削上限（只腐坏物品），并保证上限回到原始值
				applyHealthCap(player, Hume.BASELINE);
			} else {
				// 浓稠现实：自身休谟越低，身体越撑不住；
				// 刚从低休谟维度归来的玩家有缓冲期，不会一出门就被撕开。
				Long grace = GRACE_UNTIL.get(player.getUUID());
				boolean inGrace = grace != null && System.currentTimeMillis() < grace;
				if (!inGrace) {
					applyHealthCap(player, own);
				}
			}

			// ── 4) 在 SCP-3001 中，随身物质缓慢腐坏（原文设定）
			if (player.level().dimension().equals(com.scpmod.dimension.ModDimensions.SCP_3001)) {
				Scp3001Handler.decayTick(player);
			}
		}
	}

	private static void kill(ServerPlayer player, String messageKey) {
		player.sendSystemMessage(Component.translatable(messageKey), false);
		player.hurtServer((net.minecraft.server.level.ServerLevel) player.level(),
				player.level().damageSources().genericKill(), Float.MAX_VALUE);
	}

	/**
	 * 玩家的「原始」血量上限（未被休谟削减过的值）。
	 * 必须单独记录：否则每次 setBaseValue 后 getAttributeBaseValue 返回的是
	 * **已削减**的值，再乘比例会指数收缩到 15% 以下直到归零。
	 */
	private static final java.util.Map<java.util.UUID, Double> ORIGINAL_MAX_HEALTH = new java.util.HashMap<>();

	/** 休谟 → 血量上限比例（100 → 1.0，低于 HARM_THRESHOLD 后线性下降，最低 MIN_CAP_RATIO）。 */
	private static void applyHealthCap(ServerPlayer player, double hume) {
		var attribute = player.getAttribute(Attributes.MAX_HEALTH);
		if (attribute == null) {
			return;
		}
		// 首次见到玩家时记为原始值；之后一律基于这个常量计算，保证幂等。
		double original = ORIGINAL_MAX_HEALTH.computeIfAbsent(player.getUUID(),
				uuid -> player.getAttributeBaseValue(Attributes.MAX_HEALTH));
		double ratio;
		com.scpmod.config.HumeConfig cfg = com.scpmod.config.HumeConfig.get();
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

	/** 玩家退出时清理记录（由 ServerPlayConnectionEvents 调用）。 */
	public static void forget(java.util.UUID uuid) {
		ORIGINAL_MAX_HEALTH.remove(uuid);
		GRACE_UNTIL.remove(uuid);
	}
}
