package com.scpmod.config;

import com.scpmod.ScpMod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.UUID;

/**
 * JSON 配置基类：统一 load / save / sanitize / 备份 / 原子写。
 * 子类实例只在完整读取、迁移和校验成功后才替换；任何失败都保留原实例和原文件。
 */
public abstract class JsonConfig<T extends JsonConfig<T>> {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public abstract String fileName();

	/** 当前单例实例。 */
	protected abstract T self();

	/** 用成功读取的新实例替换当前实例。 */
	protected abstract void replace(T loaded);

	/** 子类原地校验刚读取的候选实例。 */
	protected void sanitize() {
	}

	/**
	 * 对尚未反序列化的 JSON 对象做版本迁移。
	 * 返回 true 表示 JSON 被修改，基类会先备份原文件再原子写入迁移后的内容。
	 */
	protected boolean migrate(JsonObject json) {
		return false;
	}

	/** 配置目录；测试配置可覆写到隔离临时目录。 */
	protected Path configDirectory() {
		return FabricLoader.getInstance().getConfigDir();
	}

	public final Path path() {
		return configDirectory().resolve(fileName());
	}

	/**
	 * 从磁盘读取并校验。文件不存在时原子写出默认值。
	 * @return 读取/创建成功；失败时实例与已有文件保持不变
	 */
	public final boolean loadFromDisk() {
		Path file = path();
		T previous = self();
		try {
			@SuppressWarnings("unchecked")
			Class<T> type = (Class<T>) previous.getClass();

			if (!Files.exists(file)) {
				T candidate = GSON.fromJson(GSON.toJson(previous), type);
				if (candidate == null) {
					return false;
				}
				replace(candidate);
				self().sanitize();
				if (!writeAtomically(file, GSON.toJson(self()))) {
					replace(previous);
					return false;
				}
				ScpMod.LOGGER.info("[scpmod] config created: {}", file);
				return true;
			}

			String originalText = Files.readString(file, StandardCharsets.UTF_8);
			JsonElement parsed = JsonParser.parseString(originalText);
			if (!parsed.isJsonObject()) {
				throw new IllegalStateException("configuration root must be a JSON object");
			}
			JsonObject json = parsed.getAsJsonObject();
			boolean migrated = migrate(json);
			T candidate = GSON.fromJson(json, type);
			if (candidate == null) {
				throw new IllegalStateException("configuration decoded to null");
			}

			// 校验候选对象，不先替换活动实例，避免解析/校验异常污染运行中的配置。
			replace(candidate);
			self().sanitize();

			if (migrated) {
				if (!createBackup(file)) {
					replace(previous);
					return false;
				}
				// 序列化 JsonObject 而不是配置 POJO，保留本版本不认识的其他 JSON 字段。
				if (!writeAtomically(file, GSON.toJson(json))) {
					replace(previous);
					return false;
				}
				ScpMod.LOGGER.info("[scpmod] config migrated with backup: {}", file);
			} else {
				ScpMod.LOGGER.info("[scpmod] config loaded: {}", file);
			}
			return true;
		} catch (Exception e) {
			try {
				replace(previous);
			} catch (Exception restoreFailure) {
				e.addSuppressed(restoreFailure);
			}
			ScpMod.LOGGER.error("[scpmod] failed to load config {}; existing instance/file preserved", fileName(), e);
			return false;
		}
	}

	/** 先完整写入同目录临时文件，再原子替换目标文件；失败不覆盖原文件。 */
	public final boolean saveToDisk() {
		try {
			return writeAtomically(path(), GSON.toJson(self()));
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] failed to serialize config {}; existing file preserved", fileName(), e);
			return false;
		}
	}

	private static boolean createBackup(Path file) {
		Path backup = file.resolveSibling(file.getFileName().toString() + ".bak");
		Path temp = null;
		try {
			Path parent = file.toAbsolutePath().getParent();
			Files.createDirectories(parent);
			temp = parent.resolve(file.getFileName() + ".bak." + UUID.randomUUID() + ".tmp");
			Files.copy(file, temp);
			moveReplacing(temp, backup);
			return true;
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] failed to back up config {}; migration aborted", fileNameOf(file), e);
			return false;
		} finally {
			deleteIfExists(temp);
		}
	}

	private static boolean writeAtomically(Path file, String contents) {
		Path temp = null;
		try {
			Path parent = file.toAbsolutePath().getParent();
			Files.createDirectories(parent);
			temp = parent.resolve(file.getFileName() + "." + UUID.randomUUID() + ".tmp");
			Files.writeString(temp, contents, StandardCharsets.UTF_8);
			moveReplacing(temp, file);
			return true;
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] failed to atomically write config {}; existing file preserved", file, e);
			return false;
		} finally {
			deleteIfExists(temp);
		}
	}

	private static void moveReplacing(Path source, Path target) throws IOException {
		try {
			Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static void deleteIfExists(Path path) {
		if (path == null) return;
		try { Files.deleteIfExists(path); } catch (IOException ignored) { }
	}

	private static String fileNameOf(Path path) {
		return path.getFileName().toString();
	}

	/** 非有限值回退到默认值，再钳制到 [min,max]。 */
	protected static double clamp(double value, double min, double max, double fallback) {
		if (!Double.isFinite(value)) return fallback;
		return Math.max(min, Math.min(max, value));
	}

	protected static int clamp(int value, int min, int max, int fallback) {
		if (value < min || value > max) return Math.max(min, Math.min(max, value));
		return value;
	}

	/**
	 * 隔离自检：临时目录中验证坏 JSON 保留现有实例与原文件，以及旧版 3.2 迁移前备份、
	 * 迁移后值为 0.032 且其他/未知字段不变。不会访问或写入真实配置目录。
	 */
	public static boolean selfTest() {
		Path temp = null;
		try {
			temp = Files.createTempDirectory("scpmod-config-selftest-");
			SelfTestConfig.instance = new SelfTestConfig(temp);
			SelfTestConfig before = SelfTestConfig.instance;
			Path corrupt = temp.resolve("corrupt.json");
			String malformed = "{not-json";
			Files.writeString(corrupt, malformed, StandardCharsets.UTF_8);
			boolean malformedRejected = !before.loadFromDisk()
					&& SelfTestConfig.instance == before
					&& malformed.equals(Files.readString(corrupt, StandardCharsets.UTF_8));

			SelfTestConfig.instance = new SelfTestConfig(temp);
			Path legacy = temp.resolve("legacy.json");
			String old = "{\"scp3001Hume\":3.2,\"sentinel\":\"untouched\",\"otherNumber\":17}";
			Files.writeString(legacy, old, StandardCharsets.UTF_8);
			boolean migrated = SelfTestConfig.instance.loadFromDisk();
			JsonObject result = JsonParser.parseString(Files.readString(legacy, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject backup = JsonParser.parseString(Files.readString(temp.resolve("legacy.json.bak"), StandardCharsets.UTF_8)).getAsJsonObject();
			boolean migrationValid = migrated
					&& Math.abs(SelfTestConfig.instance.scp3001Hume - 0.032D) < 1.0E-12D
					&& Math.abs(result.get("scp3001Hume").getAsDouble() - 0.032D) < 1.0E-12D
					&& result.get("configVersion").getAsInt() == 1
					&& "untouched".equals(result.get("sentinel").getAsString())
					&& result.get("otherNumber").getAsInt() == 17
					&& Math.abs(backup.get("scp3001Hume").getAsDouble() - 3.2D) < 1.0E-12D
					&& old.equals(Files.readString(temp.resolve("legacy.json.bak"), StandardCharsets.UTF_8));
			return malformedRejected && migrationValid;
		} catch (Exception e) {
			ScpMod.LOGGER.error("[scpmod] isolated JsonConfig self-test failed", e);
			return false;
		} finally {
			if (temp != null) {
				try (var paths = Files.walk(temp)) {
					paths.sorted(Comparator.reverseOrder()).forEach(JsonConfig::deleteIfExists);
				} catch (IOException e) {
					ScpMod.LOGGER.warn("[scpmod] failed to clean self-test temp directory {}", temp, e);
				}
			}
		}
	}

	/** 仅供隔离自检使用：路径严格限定于临时目录。 */
	private static final class SelfTestConfig extends JsonConfig<SelfTestConfig> {
		private static SelfTestConfig instance;
		private final Path directory;
		private double scp3001Hume = 3.2D;
		private int configVersion = 1;
		private SelfTestConfig(Path directory) { this.directory = directory; }
		@Override public String fileName() { return "legacy.json"; }
		@Override protected Path configDirectory() { return directory; }
		@Override protected SelfTestConfig self() { return instance; }
		@Override protected void replace(SelfTestConfig loaded) { instance = loaded; }
		@Override protected boolean migrate(JsonObject json) {
			if (json.has("configVersion") || json.has("version") || json.has("schemaVersion")) return false;
			JsonElement value = json.get("scp3001Hume");
			if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
					|| value.getAsBigDecimal().compareTo(BigDecimal.valueOf(3.2D)) != 0) return false;
			json.addProperty("scp3001Hume", 0.032D);
			json.addProperty("configVersion", 1);
			return true;
		}
	}
}
