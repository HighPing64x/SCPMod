package com.scpmod.event;

import com.scpmod.ScpMod;
import com.scpmod.config.HumeConfig;
import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;
import com.scpmod.util.PlayerStateStore;
import com.scpmod.util.PlayerStates;
import com.scpmod.util.PlayerTicker;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 休谟系统主循环。
 *
 * <p>血量削减使用**临时修饰符**（不写入存档），因此不会污染玩家的 MAX_HEALTH 基础值；
 * 断开重连后修饰符自然消失，再由这里按当前休谟重新计算。
 *
 * <p>死亡规则：先同化再判定；虫洞安全区与归返缓冲都豁免崩断。
 */
public final class HumeHandler {
	private static final Identifier HEALTH_MODIFIER_ID = ScpMod.id("hume_health");

	/** 玩家原始血量上限（仅用于旧档修复命令；正常路径直接读属性基础值）。 */
	private static final PlayerStateStore<Double> ORIGINAL_MAX_HEALTH = PlayerStates.create();
	/** 归返缓冲到期时间（毫秒）。 */
	private static final PlayerStateStore<Long> GRACE_UNTIL = PlayerStates.create();
	private static final int GRACE_TICKS = 20 * 60;

	private HumeHandler() {
	}

	/** 由红现实离开时调用：60 秒内免疫崩断与削上限。 */
	public static void grantGrace(ServerPlayer player) {
		GRACE_UNTIL.put(player.getUUID(), System.currentTimeMillis() + GRACE_TICKS * 50L);
	}

	public static boolean inGrace(ServerPlayer player) {
		Long until = GRACE_UNTIL.get(player.getUUID());
		return until != null && System.currentTimeMillis() < until;
	}

	public static void tick(MinecraftServer server) {
		HumeConfig cfg = HumeConfig.get();
		PlayerTicker.forEach(server, player -> tickPlayer(player, cfg));
	}

	private static void tickPlayer(ServerPlayer player, HumeConfig cfg) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}

		HumeField.Sample sample = HumeField.sample(level, player.blockPosition());
		double ambient = sample.ambient();
		double own = PlayerHume.get(player);

		// 环境读数对所有玩家同步（HUD 与雾色在创造/旁观下也需要），
		// 同化与血量修正只对生存/冒险玩家生效。
		PlayerHume.sync(player, own, ambient);

		// 旁观/创造/死亡：不参与同化，并确保血量上限恢复。
		if (player.isSpectator() || player.isCreative() || !player.isAlive()) {
			applyHealthCap(player, Hume.BASELINE, cfg);
			return;
		}

		// 归零死亡：用同化前的数值判定，避免被一次同化“救活”。
		if (own <= 0.0D) {
			kill(player, "message.scpmod.hume.death.assimilated");
			return;
		}

		// 崩断死亡：虫洞安全区、锚核心与归返缓冲豁免。
		boolean safe = inGrace(player) || sample.core() || sample.wormhole();
		if (!safe && ambient / own >= cfg.collapseRatio) {
			kill(player, "message.scpmod.hume.death.collapse");
			return;
		}

		// 同化：先快后慢趋近环境。
		double diff = ambient - own;
		if (Math.abs(diff) > 0.01D) {
			double rate = Math.min(cfg.maxRate, cfg.assimilateRate * (1.0D + Math.abs(diff) / 40.0D));
			own += diff * rate;
			PlayerHume.set(player, own);
		}

		boolean shield = inGrace(player) || ambient < cfg.lowZoneThreshold;
		applyHealthCap(player, shield ? Hume.BASELINE : own, cfg);
		// 同化后的自身值再同步一次（环境值未变时这里只会更新自身值）。
		PlayerHume.sync(player, own, ambient);
	}

	private static void kill(ServerPlayer player, String messageKey) {
		player.sendSystemMessage(Component.translatable(messageKey), false);
		// 死亡后重置，避免带着致死低休谟反复死亡。
		PlayerHume.set(player, Hume.BASELINE);
		applyHealthCap(player, Hume.BASELINE, HumeConfig.get());
		player.hurtServer((ServerLevel) player.level(),
				player.level().damageSources().genericKill(), Float.MAX_VALUE);
	}

	/** 用临时修饰符表达休谟削减比例；不改 baseValue，因此不会被存档保存。 */
	private static void applyHealthCap(ServerPlayer player, double hume, HumeConfig cfg) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);
		if (attribute == null) {
			return;
		}
		double ratio;
		if (hume >= cfg.harmThreshold) {
			ratio = 1.0D;
		} else {
			double t = Math.max(0.0D, hume / cfg.harmThreshold);
			ratio = cfg.minHealthRatio + (1.0D - cfg.minHealthRatio) * t;
		}
		double modifier = ratio - 1.0D;
		if (Math.abs(modifier) < 1.0E-4D) {
			attribute.removeModifier(HEALTH_MODIFIER_ID);
		} else {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(
					HEALTH_MODIFIER_ID, modifier, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	/** 管理员修复旧档：把 MAX_HEALTH 基础值恢复为指定值，并清掉休谟修饰符。 */
	public static boolean repairHealthCap(ServerPlayer player, double baseValue) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);
		if (attribute == null || !Double.isFinite(baseValue) || baseValue <= 0.0D) {
			return false;
		}
		attribute.removeModifier(HEALTH_MODIFIER_ID);
		attribute.setBaseValue(Math.min(baseValue, 1024.0D));
		ORIGINAL_MAX_HEALTH.put(player.getUUID(), attribute.getBaseValue());
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
		return true;
	}

	/** 断线清理（PlayerStates.forget 已覆盖大部分，这里只清同步缓存）。 */
	public static void forget(java.util.UUID uuid) {
		PlayerHume.forgetSync(uuid);
	}
}
