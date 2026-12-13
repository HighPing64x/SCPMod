package com.scpmod.config;

/** 异常行为调参（config/scpmod-anomalies.json）。 */
public final class AnomalyConfig extends JsonConfig<AnomalyConfig> {
	private static AnomalyConfig instance = new AnomalyConfig();

	/** 判定「在屏幕上」的垂直视场角（度）。 */
	public double observationFovDegrees = 100.0;
	/** 观察 / 追踪距离。 */
	public double viewDistance = 40.0;
	/** 该距离内，只要在正前方就视为被观察。 */
	public double closeRangeObserved = 3.0;
	/** 未被观察时每 tick 最大移动距离。 */
	public double maxStep = 12.0;
	/** 攻击距离。 */
	public double killRange = 2.5;
	/** 接触伤害（1000 = 断颈）。 */
	public float neckSnapDamage = 1000.0F;
	/** 从不锁定 / 追击创造模式玩家。 */
	public boolean ignoreCreativePlayers = true;
	/** 重生后保护秒数（防出生点击杀）。 */
	public int respawnProtectionSeconds = 5;
	/** 氛围提示距离。 */
	public double ambientWarningRange = 32.0;
	/** 氛围提示迟滞，防抖动。 */
	public double ambientWarningHysteresis = 4.0;
	/** 是否显示氛围提示。 */
	public boolean ambientMessagesEnabled = true;
	/** 两次攻击的最小间隔（tick）。 */
	public int attackCooldownTicks = 20;

	private AnomalyConfig() {
	}

	public static AnomalyConfig get() {
		return instance;
	}

	public static boolean load() {
		return instance.loadFromDisk();
	}

	public static boolean save() {
		return instance.saveToDisk();
	}

	@Override
	public String fileName() {
		return "scpmod-anomalies.json";
	}

	@Override
	protected AnomalyConfig self() {
		return instance;
	}

	@Override
	protected void replace(AnomalyConfig loaded) {
		instance = loaded;
	}

	@Override
	protected void sanitize() {
		observationFovDegrees = clamp(observationFovDegrees, 10.0, 170.0, 100.0);
		viewDistance = clamp(viewDistance, 4.0, 256.0, 40.0);
		closeRangeObserved = clamp(closeRangeObserved, 0.0, 16.0, 3.0);
		maxStep = clamp(maxStep, 0.05, 64.0, 12.0);
		killRange = clamp(killRange, 0.5, 16.0, 2.5);
		if (!Float.isFinite(neckSnapDamage) || neckSnapDamage <= 0.0F || neckSnapDamage > 100000.0F) {
			neckSnapDamage = 1000.0F;
		}
		respawnProtectionSeconds = clamp(respawnProtectionSeconds, 0, 300, 5);
		ambientWarningRange = clamp(ambientWarningRange, 0.0, 256.0, 32.0);
		ambientWarningHysteresis = clamp(ambientWarningHysteresis, 0.0, 64.0, 4.0);
		attackCooldownTicks = clamp(attackCooldownTicks, 1, 20 * 60, 20);
	}
}
