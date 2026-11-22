package com.scpmod.content;

import com.scpmod.ScpMod;
import com.scpmod.block.BrokenEntryBlock;
import com.scpmod.block.ContainmentUnitBlock;
import com.scpmod.block.LssDeviceBlock;
import com.scpmod.block.LssPanelBlock;
import com.scpmod.block.ScrantonAnchorBlock;
import com.scpmod.block.Scp006LiquidBlock;
import com.scpmod.block.TerminalBlock;
import com.scpmod.block.WormholeBlock;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Function;

/**
 * Registers the framework blocks.
 *
 * <p>Note for MC 26.x: {@link BlockBehaviour.Properties} requires the block id ("setId") before a
 * Block is constructed, otherwise {@code effectiveDrops()} throws at runtime. Vanilla does this in
 * its own register helper; we mirror that here.
 */
public final class ModBlocks {
	private ModBlocks() {
	}

	private static int COUNT = 0;

	public static final Block CONTAINMENT_UNIT = register("containment_unit", ContainmentUnitBlock::new,
			BlockBehaviour.Properties.of().strength(6.0F, 1200.0F).sound(SoundType.METAL).noOcclusion());
	public static final Block TERMINAL = register("terminal", TerminalBlock::new,
			BlockBehaviour.Properties.of().strength(4.0F, 1200.0F).sound(SoundType.METAL).noOcclusion());
	public static final Block LSS_DEVICE = register("lss_device", LssDeviceBlock::new,
			BlockBehaviour.Properties.of().strength(4.0F, 1200.0F).sound(SoundType.METAL)
					.lightLevel(state -> 9));
	public static final Block WORMHOLE = register("wormhole", WormholeBlock::new,
			BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.GLASS)
					.noCollision().noOcclusion().lightLevel(state -> 15)
					.randomTicks());
	public static final Block BROKEN_ENTRY = register("broken_entry", BrokenEntryBlock::new,
			BlockBehaviour.Properties.of().strength(3.0F, 600.0F).sound(SoundType.GLASS)
					.noCollision().lightLevel(state -> 11).noOcclusion());
	public static final Block SCRANTON_ANCHOR = register("scranton_anchor", ScrantonAnchorBlock::new,
			BlockBehaviour.Properties.of().strength(5.0F, 1200.0F).sound(SoundType.METAL)
					.lightLevel(state -> 10));
	public static final Block LSS_PANEL = register("lss_panel", LssPanelBlock::new,
			BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.METAL).noOcclusion()
					.randomTicks()
					.lightLevel(state -> state.getValue(LssPanelBlock.PHASE) == 1 ? 7 : 3));
	public static final Block SCP_006 = register("scp_006",
			properties -> new Scp006LiquidBlock((net.minecraft.world.level.material.FlowingFluid) ModFluids.SCP_006,
					properties.noCollision().strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable()),
			BlockBehaviour.Properties.of());

	/** Forces class initialisation order (blocks must exist before items reference them). */
	public static void register() {
		ScpMod.LOGGER.debug("[scpmod] registered {} blocks", COUNT);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Identifier id = ScpMod.id(name);
		Block block = factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, id)));
		COUNT++;
		return Registry.register(BuiltInRegistries.BLOCK, id, block);
	}

	public static int count() {
		return COUNT;
	}
}
