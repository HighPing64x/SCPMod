package com.scpmod.client.hud;

import com.scpmod.hume.Hume;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** 屏幕左上角的休谟读数（模拟康德计数器的常驻显示）。 */
public class HumeHud implements HudElement {
	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || !com.scpmod.config.HumeConfig.get().showHud) {
			return;
		}
		double own = PlayerHume.getClientValue();
		double ambient = HumeField.getAt(minecraft.player.level(), minecraft.player.blockPosition());
		// 只在休谟偏离基准或环境异常时显示，避免正常游玩时干扰视野。
		if (Math.abs(own - Hume.BASELINE) < 1.0D && Math.abs(ambient - Hume.BASELINE) < 1.0D) {
			return;
		}
		int x = 6;
		int y = 6;
		int color = own < 40.0D ? 0xFFFF5555 : (own < 90.0D ? 0xFFFFAA55 : 0xFFAAAAAA);
		graphics.text(minecraft.font, Component.translatable("hud.scpmod.hume.title"), x, y, 0xFFFFCC55);
		graphics.text(minecraft.font, Component.literal("自身 " + Hume.format(own)), x, y + 11, color);
		graphics.text(minecraft.font, Component.literal("环境 " + Hume.format(ambient)), x, y + 21, 0xFF888888);
		// 低休谟区标记：与原文一致，这里不削血量上限（斯克兰顿能活下来）
		if (ambient < 50.0D) {
			graphics.text(minecraft.font,
					Component.translatable("message.scpmod.hume.low_zone"), x, y + 33, 0xFF9966AA);
		}
	}
}
