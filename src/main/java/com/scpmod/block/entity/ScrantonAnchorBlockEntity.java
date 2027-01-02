package com.scpmod.block.entity;

import com.scpmod.content.ModBlockEntities;
import com.scpmod.event.AnchorManager;
import com.scpmod.hume.HumeField;
import com.scpmod.hume.PlayerHume;
import com.scpmod.net.AnchorPanelPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** 现实锚：激活状态随方块实体持久化，加载时注册、移除时注销。 */
public class ScrantonAnchorBlockEntity extends BlockEntity {
	private static final String KEY_ACTIVE = "active";

	private boolean active;

	public ScrantonAnchorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SCRANTON_ANCHOR, pos, state);
	}

	public boolean isActive() {
		return active;
	}

	/** @return 切换后的状态 */
	public boolean toggle() {
		setActive(!active);
		return active;
	}

	public void setActive(boolean value) {
		this.active = value;
		syncRegistration();
		setChanged();
	}

	/** 生成右键面板的数据快照：设备处的环境休谟、玩家自身休谟、激活状态（Q48）。 */
	public AnchorPanelPayload buildPanelPayload(ServerPlayer player, boolean open) {
		String dimension = level == null ? "minecraft:overworld" : level.dimension().identifier().toString();
		if (level instanceof ServerLevel serverLevel) {
			double ambient = HumeField.sample(serverLevel, worldPosition).ambient();
			return new AnchorPanelPayload(worldPosition, dimension, ambient, PlayerHume.get(player), active, open);
		}
		double own = PlayerHume.get(player);
		return new AnchorPanelPayload(worldPosition, dimension, own, own, active, open);
	}

	private void syncRegistration() {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (active) {
			AnchorManager.register(serverLevel, worldPosition);
		} else {
			AnchorManager.unregister(serverLevel, worldPosition);
		}
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		// 区块载入时重新登记，保证重启后仍然生效。
		syncRegistration();
	}

	@Override
	public void setRemoved() {
		if (level instanceof ServerLevel serverLevel) {
			AnchorManager.unregister(serverLevel, worldPosition);
		}
		super.setRemoved();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean(KEY_ACTIVE, active);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		active = input.getBooleanOr(KEY_ACTIVE, false);
	}
}
