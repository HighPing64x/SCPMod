package com.scpmod.config;

import com.scpmod.ScpMod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * JSON 配置基类：统一 load / save / sanitize 的样板代码。
 *
 * <p>过去每个配置类（scpmod / events / anomalies / hume）都各写一份
 * Gson + load + save + sanitize，共约 60 行重复逻辑。
 *
 * <p>用法：
 * <pre>{@code
 * public final class MyConfig extends JsonConfig<MyConfig> {
 *     private static MyConfig instance = new MyConfig();
 *
 *     public int someField = 10;
 *
 *     private MyConfig() {}
 *
 *     public static MyConfig get() { return instance; }
 *     public static void load()   { instance.loadFromDisk(); }
 *     public static void reload() { instance.loadFromDisk(); }
 *     public static void save()   { instance.saveToDisk(); }
 *
 *     @Override public String fileName() { return "scpmod-mine.json"; }
 *     @Override protected MyConfig self() { return instance; }
 *     @Override protected void replace(MyConfig loaded) { instance = loaded; }
 *     @Override protected void sanitize() { someField = Math.max(0, someField); }
 * }
 * }</pre>
 *
 * @param <T> 自身类型（自类型惯用法）
 */
public abstract class JsonConfig<T extends JsonConfig<T>> {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** 配置文件名（位于 config/ 下），如 {@code "scpmod.json"}。 */
	public abstract String fileName();

	/** 当前单例实例。 */
	protected abstract T self();

	/** 用刚读取的对象替换单例。 */
	protected abstract void replace(T loaded);

	/** 数值钳制 / 修正非法值。子类覆写。 */
	protected void sanitize() {
	}

	public final Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(fileName());
	}

	/** 从磁盘读取；不存在则写出默认值。 */
	public final void loadFromDisk() {
		Path path = path();
		try {
			if (Files.exists(path)) {
				@SuppressWarnings("unchecked")
				Class<T> type = (Class<T>) self().getClass();
				T loaded = GSON.fromJson(Files.readString(path), type);
				if (loaded != null) {
					replace(loaded);
				}
			} else {
				saveToDisk();
			}
			// 注意：replace() 之后 this 已不是当前单例，必须对 self() 做钳制。
			self().sanitize();
			ScpMod.LOGGER.info("[scpmod] config loaded: {}", path);
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] failed to load config {}", fileName(), e);
		}
	}

	/** 写回磁盘。 */
	public final void saveToDisk() {
		try {
			Path path = path();
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(self()));
		} catch (IOException e) {
			ScpMod.LOGGER.error("[scpmod] failed to save config {}", fileName(), e);
		}
	}

	/** 常用钳制工具：非有限值回退到 fallback，并夹到 [min, max]。 */
	protected static double clamp(double value, double min, double max, double fallback) {
		if (!Double.isFinite(value)) {
			return fallback;
		}
		return Math.max(min, Math.min(max, value));
	}

	protected static int clamp(int value, int min, int max, int fallback) {
		if (value < min || value > max) {
			return Math.max(min, Math.min(max, value == Integer.MIN_VALUE ? fallback : value));
		}
		return value;
	}
}
