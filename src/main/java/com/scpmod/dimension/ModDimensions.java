package com.scpmod.dimension;

import com.scpmod.ScpMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** 维度注册表（维度本体由数据包 JSON 定义，这里只提供 key）。 */
public final class ModDimensions {
	/** SCP-3001「红实体现实」：空无一物的口袋维度。 */
	public static final ResourceKey<Level> SCP_3001 =
			ResourceKey.create(Registries.DIMENSION, ScpMod.id("scp_3001"));

	private ModDimensions() {
	}

	public static void register() {
		ScpMod.LOGGER.debug("[scpmod] dimension keys ready");
	}
}
