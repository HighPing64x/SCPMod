package com.scpmod.config;

import com.scpmod.hume.Hume;

/** 休谟系统参数（config/scpmod-hume.json）。 */
public final class HumeConfig extends JsonConfig<HumeConfig> {
	private static HumeConfig instance = new HumeConfig();

	/** 趋近基础速率。 */
	public double assimilateRate = 0.012D;
	/** 单次趋近上限，防瞬移。 */
	public double maxRate = 0.35D;
	/** 低于此休谟开始削减血量上限。 */
	public double harmThreshold = 40.0D;
	/** 血量上限最低比例。 */
	public double minHealthRatio = 0.15D;
	/** 崩断判定：环境/自身 比值达到此值即死亡。 */
	public double collapseRatio = 40.0D;
	/** 低于此环境休谟视为低休谟区（不削血量上限）。 */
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

	public static void load() {
		instance.loadFromDisk();
	}

	public static void save() {
		instance.saveToDisk();
	}

	@Override
	public String fileName() {
		return "scpmod-hume.json";
	}

	@Override
	protected HumeConfig self() {
		return instance;
	}

	@Override
	protected void replace(HumeConfig loaded) {
		instance = loaded;
	}

	@Override
	protected void sanitize() {
		assimilateRate = clamp(assimilateRate, 0.0001D, 1.0D, 0.012D);
		maxRate = clamp(maxRate, 0.001D, 1.0D, 0.35D);
		harmThreshold = clamp(harmThreshold, 1.0D, 99.0D, 40.0D);
		minHealthRatio = clamp(minHealthRatio, 0.01D, 1.0D, 0.15D);
		collapseRatio = clamp(collapseRatio, 2.0D, 1000.0D, 40.0D);
		lowZoneThreshold = clamp(lowZoneThreshold, 0.0D, 99.0D, 50.0D);
		scp3001Hume = clamp(scp3001Hume, 0.0D, 100.0D, Hume.SCP_3001);
		anchorRadius = clamp(anchorRadius, 1.0D, 256.0D, 32.0D);
	}
}
