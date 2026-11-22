package com.scpmod.hume;

import com.scpmod.ScpMod;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** 玩家自身休谟（默认 100），持久化 + 同步到客户端（HUD 用）。 */
public final class PlayerHume {
	private PlayerHume() {
	}

	public static final AttachmentType<Double> VALUE =
			AttachmentRegistry.<Double>builder()
					.persistent(Codec.DOUBLE)
					.initializer(() -> Hume.BASELINE)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.DOUBLE, AttachmentSyncPredicate.targetOnly())
					.buildAndRegister(ScpMod.id("hume"));

	public static double get(Player player) {
		return player.getAttachedOrCreate(VALUE, () -> Hume.BASELINE);
	}

	public static void set(Player player, double hume) {
		player.setAttached(VALUE, Math.max(0.0D, Math.min(2000.0D, hume)));
	}

	/** 客户端只读（可能尚未同步）。 */
	public static double getOrBaseline(Player player) {
		Double value = player.getAttached(VALUE);
		return value == null ? Hume.BASELINE : value;
	}
}
