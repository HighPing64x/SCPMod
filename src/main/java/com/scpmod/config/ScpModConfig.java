package com.scpmod.config;

/** 框架总开关（config/scpmod.json）。 */
public final class ScpModConfig extends JsonConfig<ScpModConfig> {
	private static ScpModConfig instance = new ScpModConfig();

	/** 兼容旧配置保留。收容突破暂时禁用，此开关不生效。 */
	public boolean breachEventsEnabled = true;
	/** 兼容旧配置保留。突破禁用期间环境触发概率不生效。 */
	public double environmentalTriggerChance = 0.02;
	/** 开发用详细日志。 */
	public boolean debugLogging = false;

	private ScpModConfig() {
	}

	public static ScpModConfig get() {
		return instance;
	}

	public static boolean load() {
		return instance.loadFromDisk();
	}

	public static boolean reload() {
		return load();
	}

	public static boolean save() {
		return instance.saveToDisk();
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
