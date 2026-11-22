package com.scpmod.config;

import com.scpmod.ScpMod;
import com.scpmod.hume.Hume;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** 休谟系统参数（config/scpmod-hume.json）。 */
public final class HumeConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static HumeConfig instance = new HumeConfig();

	/** 趋近基础速率（每 20 tick）。越大越快贴近环境。 */
	public double assimilateRate = 0.012D;
	/** 单次趋近上限，防止极端差值瞬移。 */
	public double maxRate = 0.35D;
	/** 低于此休谟开始削减血量上限。 */
	public double harmThreshold = 40.0D;
	/** 血量上限最低比例。 */
	public double minHealthRatio = 0.15D;
	/** 自身低于此值 + 环境高于 collapseAmbient → 崩断死亡。 */
	/** 崩断判定：环境/自身 休谟比值达到此值即死亡（默认 40：自身被稀释到环境的 1/40）。 */
	public double collapseRatio = 40.0D;
	/** 低于此环境休谟视为「低休谟区」，不削减血量上限。 */
	public double lowZoneThreshold = 50.0D;
	/** SCP-3001 的环境休谟。 */
	public double scp3001Hume = Hume.SCP_3001;
	/** 现实锚作用半径（格）。 */
	public double anchorRadius = 32.0D;
	/** 是否显示 HUD。 */
	public boolean showHud = true;

	private HumeConfig() {
	}

	public static HumeConfig get() {
		return instance;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("scpmod-hume.json");
	}

	public static void load() {
		try {
			Path path = path();
			if (Files.exists(path)) {
				HumeConfig loaded = GSON.fromJson(Files.readString(path), HumeConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} else {
				save();
			}
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] failed to load hume config", e);
		}
		instance.sanitize();
	}

	private void sanitize() {
		assimilateRate = clamp(assimilateRate, 0.0001D, 1.0D, 0.012D);
		maxRate = clamp(maxRate, 0.001D, 1.0D, 0.35D);
		harmThreshold = clamp(harmThreshold, 1.0D, 99.0D, 40.0D);
		minHealthRatio = clamp(minHealthRatio, 0.01D, 1.0D, 0.15D);
		collapseRatio = clamp(collapseRatio, 2.0D, 1000.0D, 40.0D);
		lowZoneThreshold = clamp(lowZoneThreshold, 0.0D, 99.0D, 50.0D);
		scp3001Hume = clamp(scp3001Hume, 0.0D, 100.0D, Hume.SCP_3001);
		anchorRadius = clamp(anchorRadius, 1.0D, 256.0D, 32.0D);
	}

	private static double clamp(double v, double min, double max, double fallback) {
		if (!Double.isFinite(v)) {
			return fallback;
		}
		return Math.max(min, Math.min(max, v));
	}

	public static void save() {
		try {
			Path path = path();
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(instance));
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] failed to save hume config", e);
		}
	}
}
