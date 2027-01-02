package com.scpmod.client.screen;

import com.scpmod.hume.Hume;
import com.scpmod.net.DetectorRequestPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * 固定式休谟探测器的读数面板（Q33）：当前环境休谟、红石输出强度、
 * 近 60 秒记录曲线与最低/最高/平均值。面板打开期间每秒向服务端请求一次刷新。
 *
 * <p>曲线按固定时间窗绘制：每个采样占窗口中的一格（从左到右为旧 → 新），
 * 记录不足 60 条时右侧留空，不做横向拉伸/平均插值；相邻采样用直线段连成曲线。
 */
public class HumeDetectorScreen extends Screen {
	private static final int PANEL_W = 320;
	private static final int PANEL_H = 200;
	private static final int REFRESH_TICKS = 20;
	/** 与 HumeDetectorBlockEntity.HISTORY_SIZE 一致（每秒 1 条，共 60 秒窗口）。 */
	private static final int HISTORY_WINDOW = 60;

	private final BlockPos pos;
	private double ambient;
	private int signal;
	private double[] history;
	private int refreshTimer;

	public HumeDetectorScreen(BlockPos pos, double ambient, int signal, double[] history) {
		super(Component.translatable("screen.scpmod.detector.title"));
		this.pos = pos;
		this.ambient = ambient;
		this.signal = signal;
		this.history = history == null ? new double[0] : history;
	}

	public BlockPos pos() {
		return pos;
	}

	public void update(double ambient, int signal, double[] history) {
		this.ambient = ambient;
		this.signal = signal;
		this.history = history == null ? new double[0] : history;
		this.refreshTimer = 0;
	}

	private int panelX() {
		return (this.width - PANEL_W) / 2;
	}

	private int panelY() {
		return (this.height - PANEL_H) / 2;
	}

	@Override
	public void tick() {
		super.tick();
		if (++this.refreshTimer >= REFRESH_TICKS) {
			this.refreshTimer = 0;
			if (this.minecraft != null && this.minecraft.player != null) {
				ClientPlayNetworking.send(new DetectorRequestPayload(this.pos));
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int x = panelX();
		int y = panelY();
		graphics.fill(0, 0, this.width, this.height, 0x8C0C0E12);
		graphics.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF01C1E23);
		graphics.fill(x, y, x + PANEL_W, y + 1, 0xFF5E8C9A);
		graphics.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, 0xFF2F4A52);
		graphics.fill(x, y, x + 1, y + PANEL_H, 0xFF456E78);
		graphics.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, 0xFF2F4A52);

		graphics.centeredText(this.font, Component.translatable("screen.scpmod.detector.title"),
				this.width / 2, y + 8, 0xFF9FE8F0);
		graphics.fill(x + 12, y + 22, x + PANEL_W - 12, y + 23, 0xFF2F4A52);

		graphics.text(this.font,
				Component.translatable("screen.scpmod.detector.current", Hume.format(this.ambient)),
				x + 18, y + 30, 0xFFE0E0D8);
		graphics.text(this.font,
				Component.translatable("screen.scpmod.detector.signal", this.signal),
				x + 18, y + 44, 0xFFE0A75E);
		// 15 格信号条
		int barX = x + 150;
		int barY = y + 46;
		for (int i = 0; i < 15; i++) {
			boolean lit = i < this.signal;
			graphics.fill(barX + i * 8, barY, barX + i * 8 + 6, barY + 6, lit ? 0xFFFFC15E : 0xFF333333);
		}

		// 曲线区
		int chartX = x + 18;
		int chartY = y + 64;
		int chartW = PANEL_W - 36;
		int chartH = 78;
		graphics.fill(chartX, chartY, chartX + chartW, chartY + chartH, 0xFF11181B);
		graphics.fill(chartX, chartY, chartX + chartW, chartY + 1, 0xFF2A3A40);
		graphics.fill(chartX, chartY + chartH - 1, chartX + chartW, chartY + chartH, 0xFF2A3A40);

		int count = this.history.length;
		if (count == 0) {
			graphics.text(this.font, Component.translatable("screen.scpmod.detector.waiting"),
					chartX + 8, chartY + chartH / 2 - 4, 0xFF777777);
		} else {
			double min = Double.MAX_VALUE;
			double max = -Double.MAX_VALUE;
			double sum = 0.0D;
			for (double value : this.history) {
				min = Math.min(min, value);
				max = Math.max(max, value);
				sum += value;
			}
			double mid = (min + max) / 2.0D;
			double span = Math.max(max - min, 8.0D);
			double low = mid - span / 2.0D;
			double high = mid + span / 2.0D;

			int plotLeft = chartX + 4;
			int plotRight = chartX + chartW - 5;
			int plotTop = chartY + 5;
			int plotBottom = chartY + chartH - 5;
			int plotW = plotRight - plotLeft;
			int plotH = plotBottom - plotTop;

			// 基准线 100（若在范围内）
			if (Hume.BASELINE >= low && Hume.BASELINE <= high) {
				int baseY = plotBottom - (int) Math.round((Hume.BASELINE - low) / (high - low) * plotH);
				for (int px = chartX + 4; px < chartX + chartW - 4; px += 6) {
					graphics.fill(px, baseY, px + 3, baseY + 1, 0xFF4A5A5F);
				}
			}

			// 固定窗口槽位：每个采样对应 60 秒窗口中的一格（最旧在左、最新在右），
			// 不足 60 条时右边留空；不做横向拉伸/平均插值。
			int[] xs = new int[count];
			int[] ys = new int[count];
			for (int i = 0; i < count; i++) {
				xs[i] = plotLeft + (int) Math.round(i * (double) plotW / (HISTORY_WINDOW - 1));
				ys[i] = plotBottom - (int) Math.round((this.history[i] - low) / (high - low) * plotH);
			}
			// 相邻采样用直线段连成曲线
			for (int i = 1; i < count; i++) {
				drawLine(graphics, xs[i - 1], ys[i - 1], xs[i], ys[i], 0xFF6FD8E0);
			}
			if (count == 1) {
				graphics.fill(xs[0] - 1, ys[0] - 1, xs[0] + 2, ys[0] + 2, 0xFF6FD8E0);
			}
			// 最新一条记录高亮（琥珀色）
			graphics.fill(xs[count - 1] - 1, ys[count - 1] - 1, xs[count - 1] + 2, ys[count - 1] + 2, 0xFFFFE08A);

			double avg = sum / count;
			graphics.text(this.font, Component.translatable("screen.scpmod.detector.history", count),
					x + 18, y + 148, 0xFF9FB4C8);
			graphics.text(this.font,
					Component.translatable("screen.scpmod.detector.stats",
							format(min), format(max), format(avg)),
					x + 18, y + 162, 0xFF9FB4C8);
		}
		graphics.text(this.font, Component.translatable("screen.scpmod.detector.footer"),
				x + 18, y + 182, 0xFF777777);

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	/** 2px 粗的直线段（DDA），仅用于面板内的曲线。 */
	private static void drawLine(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
		int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		if (steps == 0) {
			graphics.fill(x0, y0, x0 + 2, y0 + 2, color);
			return;
		}
		for (int s = 0; s <= steps; s++) {
			int px = x0 + (int) Math.round((x1 - x0) * (double) s / steps);
			int py = y0 + (int) Math.round((y1 - y0) * (double) s / steps);
			graphics.fill(px, py, px + 2, py + 2, color);
		}
	}

	private static String format(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
