package com.scpmod.config;

/** 框架总开关（config/scpmod.json）。 */
public final class ScpModConfig extends JsonConfig<ScpModConfig> {
	private static ScpModConfig instance = new ScpModConfig();

	/** 收容失效事件总开关。 */
	public boolean breachEventsEnabled = true;
	/** 每玩家每分钟的环境触发概率（0 = 关闭）。 */
	public double environmentalTriggerChance = 0.02;
	/** 开发用详细日志。 */
	public boolean debugLogging = false;

	private ScpModConfig() {
	}

	public static ScpModConfig get() {
		return instance;
	}

	public static void load() {
		instance.loadFromDisk();
	}

	public static void reload() {
		instance.loadFromDisk();
	}

	public static void save() {
		instance.saveToDisk();
	}

	@Override
	public String fileName() {
		return "scpmod.json";
	}

	@Override
	protected ScpModConfig self() {
		return instance;
	}

	@Override
	protected void replace(ScpModConfig loaded) {
		instance = loaded;
	}

	@Override
	protected void sanitize() {
		environmentalTriggerChance = clamp(environmentalTriggerChance, 0.0D, 1.0D, 0.02D);
	}
}
