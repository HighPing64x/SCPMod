package com.scpmod.scp;

import com.scpmod.ScpMod;

import net.minecraft.resources.Identifier;

/**
 * 全部 SCP 的 id 常量（不含命名空间）。
 *
 * <p>**用途**：杜绝在代码里手写 {@code "scp_173"} 这类字符串导致拼错、改名时漏改。
 * 新增 SCP 时在这里加一行常量，然后在 {@link ScpModule} 里引用。
 */
public final class ScpIds {
	public static final String SCP_005 = "scp_005";
	public static final String SCP_006 = "scp_006";
	public static final String SCP_131 = "scp_131";
	public static final String SCP_173 = "scp_173";
	public static final String SCP_500 = "scp_500";
	public static final String SCP_3001 = "scp_3001";

	private ScpIds() {
	}

	/** 带命名空间的 Identifier，例如 scpmod:scp_173。 */
	public static Identifier id(String path) {
		return ScpMod.id(path);
	}
}
