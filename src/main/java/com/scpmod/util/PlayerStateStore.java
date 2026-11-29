package com.scpmod.util;

import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 按玩家 UUID 存一份运行时状态（不落盘）。
 *
 * <p>**必须**通过 {@link PlayerStates#create()} 创建，这样玩家断线时
 * {@link PlayerStates#forget} 会自动清理，不会留下 UUID 泄漏。
 *
 * @param <V> 状态类型
 */
public final class PlayerStateStore<V> {
	private final Map<UUID, V> VALUES = new HashMap<>();

	PlayerStateStore() {
	}

	public V get(UUID id) {
		return VALUES.get(id);
	}

	public V get(ServerPlayer player) {
		return VALUES.get(player.getUUID());
	}

	public V getOrDefault(UUID id, V fallback) {
		V value = VALUES.get(id);
		return value == null ? fallback : value;
	}

	public void put(UUID id, V value) {
		VALUES.put(id, value);
	}

	public void put(ServerPlayer player, V value) {
		VALUES.put(player.getUUID(), value);
	}

	public V computeIfAbsent(UUID id, Supplier<V> supplier) {
		V value = VALUES.get(id);
		if (value == null) {
			value = supplier.get();
			VALUES.put(id, value);
		}
		return value;
	}

	/** 合并：不存在时取 value，存在时用 remapping 合并（语义同 Map.merge）。 */
	public V merge(UUID id, V value, java.util.function.BiFunction<V, V, V> remapping) {
		V current = VALUES.get(id);
		V next = current == null ? value : remapping.apply(current, value);
		VALUES.put(id, next);
		return next;
	}

	public V remove(UUID id) {
		return VALUES.remove(id);
	}

	public boolean contains(UUID id) {
		return VALUES.containsKey(id);
	}

	public int size() {
		return VALUES.size();
	}

	public void clear() {
		VALUES.clear();
	}

	/** 只读视图。 */
	public Map<UUID, V> view() {
		return Collections.unmodifiableMap(VALUES);
	}
}
