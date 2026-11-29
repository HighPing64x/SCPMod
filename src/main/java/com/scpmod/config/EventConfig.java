package com.scpmod.config;

/** 收容失效事件时序（config/scpmod-events.json）。 */
public final class EventConfig extends JsonConfig<EventConfig> {
	private static EventConfig instance = new EventConfig();

	/** 预警持续秒数。 */
	public int breachWarningSeconds = 30;
	/** 「已重新收容」横幅停留秒数。 */
	public int containedDisplaySeconds = 5;
	/** 事件链总开关。 */
	public boolean eventsEnabled = true;

	private EventConfig() {
	}

	public static EventConfig get() {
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
		return "scpmod-events.json";
	}

	@Override
	protected EventConfig self() {
		return instance;
	}

	@Override
	protected void replace(EventConfig loaded) {
		instance = loaded;
	}

	@Override
	protected void sanitize() {
		breachWarningSeconds = clamp(breachWarningSeconds, 1, 20 * 60, 30);
		containedDisplaySeconds = clamp(containedDisplaySeconds, 1, 300, 5);
	}
}
