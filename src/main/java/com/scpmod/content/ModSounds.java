package com.scpmod.content;

import com.scpmod.registry.Registrar;

import net.minecraft.sounds.SoundEvent;

/** 自定义声音事件（字幕显示：SCP173：刮石）。 */
public final class ModSounds {
	/** SCP-173 的石头刮擦声。 */
	public static final SoundEvent SCRAPE = Registrar.sound("scrape");
	/** SCP-131 眼豆的尖锐吱呀声（交流/亲近）。 */
	public static final SoundEvent SCP131_CHIRP = Registrar.sound("scp131_chirp");
	/** SCP-131 发现危险异常时的恐慌尖叫。 */
	public static final SoundEvent SCP131_ALARM = Registrar.sound("scp131_alarm");

	private ModSounds() {
	}

	public static void register() {
		// 声音在字段初始化时已通过 Registrar 注册，这里只做触发。
	}
}
