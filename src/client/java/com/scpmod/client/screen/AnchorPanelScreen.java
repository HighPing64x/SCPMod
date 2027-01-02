package com.scpmod.client.screen;

import com.scpmod.hume.Hume;
import com.scpmod.net.AnchorTogglePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * 斯克兰顿现实锚的小面板（Q48/Q51）：显示设备处当前环境休谟、玩家自身休谟与激活状态，
 * 并提供一个切换开关的按钮（按钮回包由服务端校验距离后真正切换）。
 */
public class AnchorPanelScreen extends Screen {
	private static final int PANEL_W = 250;
	private static final int PANEL_H = 140;

	private final BlockPos pos;
	private final String dimension;
	private double ambient;
	private double own;
	private boolean active;

	public AnchorPanelScreen(BlockPos pos, String dimension, double ambient, double own, boolean active) {
		super(Component.translatable("screen.scpmod.anchor.title"));
		this.pos = pos;
		this.dimension = dimension == null ? "" : dimension;
		this.ambient = ambient;
		this.own = own;
		this.active = active;
	}

	public BlockPos pos() {
		return pos;
	}

	/** 面板所对应的维度 ID；与坐标一起才能唯一确定现实锚。 */
	public String dimension() {
		return dimension;
	}

	public void update(double ambient, double own, boolean active) {
		this.ambient = ambient;
		this.own = own;
		this.active = active;
	}

	private int panelX() {
		return (this.width - PANEL_W) / 2;
	}

	private int panelY() {
		return (this.height - PANEL_H) / 2;
	}

	@Override
	protected void init() {
		int x = panelX();
		int y = panelY();
		this.addRenderableWidget(Button.builder(Component.translatable("screen.scpmod.anchor.toggle"), button ->
				ClientPlayNetworking.send(new AnchorTogglePayload(this.pos)))
				.bounds(x + 20, y + 98, PANEL_W - 40, 20)
				.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int x = panelX();
		int y = panelY();
		// 半透明背景 + 面板底色 + 铍青铜色描边
		graphics.fill(0, 0, this.width, this.height, 0x8C0C0E12);
		graphics.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF01C1E23);
		graphics.fill(x, y, x + PANEL_W, y + 1, 0xFFB08D57);
		graphics.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, 0xFF6E5630);
		graphics.fill(x, y, x + 1, y + PANEL_H, 0xFF8C7040);
		graphics.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, 0xFF6E5630);

		graphics.centeredText(this.font, Component.translatable("screen.scpmod.anchor.title"),
				this.width / 2, y + 10, 0xFFE8C87A);
		graphics.fill(x + 12, y + 24, x + PANEL_W - 12, y + 25, 0xFF4B4130);

		graphics.text(this.font,
				Component.translatable("screen.scpmod.anchor.ambient", Hume.format(this.ambient)),
				x + 20, y + 36, 0xFFD0D0C8);
		graphics.text(this.font,
				Component.translatable("screen.scpmod.anchor.own", Hume.format(this.own)),
				x + 20, y + 52, 0xFFD0D0C8);
		Component stateText = Component.translatable("screen.scpmod.anchor.state",
				Component.translatable(this.active ? "screen.scpmod.anchor.active" : "screen.scpmod.anchor.inactive"));
		graphics.text(this.font, stateText, x + 20, y + 68, this.active ? 0xFF7FE08A : 0xFFB0B0B0);
		graphics.text(this.font, Component.translatable("screen.scpmod.anchor.close"),
				x + 20, y + 124, 0xFF777777);

		// 先画面板文字，再让按钮等控件绘制在最上层。
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
