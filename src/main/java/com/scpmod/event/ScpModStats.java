package com.scpmod.event;

import com.scpmod.config.JsonConfig;

/** 收容失效结算统计（config/scpmod_stats.json，跨世界累计）。 */
public final class ScpModStats extends JsonConfig<ScpModStats> {
	private static ScpModStats instance = new ScpModStats();

	public int eventsTriggered;
	public int eventsRecontained;
	public int eventsEndedByForce;
	public int totalBreachedSeconds;

	private ScpModStats() {
	}

	public static ScpModStats get() {
		return instance;
	}

	/** 仅当统计文件不存在时创建它，绝不因读取错误回写默认值。 */
	public static boolean load() {
		return instance.loadFromDisk();
	}

	public static boolean save() {
		return instance.saveToDisk();
	}

	@Override
	public String fileName() {
		return "scpmod_stats.json";
	}

	@Override
	protected ScpModStats self() {
		return instance;
	}

	@Override
	protected void replace(ScpModStats loaded) {
		instance = loaded;
	}

	@Override
	protected void sanitize() {
		eventsTriggered = Math.max(0, eventsTriggered);
		eventsRecontained = Math.max(0, eventsRecontained);
		eventsEndedByForce = Math.max(0, eventsEndedByForce);
		totalBreachedSeconds = Math.max(0, totalBreachedSeconds);
	}

	public static String summary() {
		return "triggered=" + instance.eventsTriggered + ", recontained=" + instance.eventsRecontained
				+ ", forced=" + instance.eventsEndedByForce + ", breachedSeconds=" + instance.totalBreachedSeconds;
	}
}
