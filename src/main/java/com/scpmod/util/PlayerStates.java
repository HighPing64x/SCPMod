package com.scpmod.util;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 所有 {@link PlayerStateStore} 的登记处，负责玩家断线时统一清理。
 *
 * <p>过去 {@code HumeHandler.forget} / {@code AnomalyController.forget} / {@code LssLog.forget}
 * 各写一份、还容易漏；现在只需要在 ScpMod 里调一次 {@link #forget(UUID)}。
 */
public final class PlayerStates {
	private static final List<PlayerStateStore<?>> ALL = new ArrayList<>();

	private PlayerStates() {
	}

	/** 创建一个受管的玩家状态表。 */
	public static <V> PlayerStateStore<V> create() {
		PlayerStateStore<V> store = new PlayerStateStore<>();
		ALL.add(store);
		return store;
	}

	/** 清理某个玩家的全部运行时状态。 */
	public static void forget(UUID id) {
		for (PlayerStateStore<?> store : ALL) {
			store.remove(id);
		}
	}

	/** 清空所有玩家的状态（服务器停止时用）。 */
	public static void clearAll() {
		for (PlayerStateStore<?> store : ALL) {
			store.clear();
		}
	}

	public static int storeCount() {
		return ALL.size();
	}
}
