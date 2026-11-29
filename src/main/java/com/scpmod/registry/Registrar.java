package com.scpmod.registry;

import com.scpmod.ScpMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

/**
 * 统一的注册入口：方块 / 方块物品 / 物品 / 声音。
 *
 * <p>MC 26.x 要求 {@code Properties.setId(...)} 在构造前设置（否则 effectiveDrops 会在运行期抛异常）。
 * 这里把「生成 id → setId → Registry.register」三步合并，避免每个 Mod* 类各写一遍。
 */
public final class Registrar {
	private Registrar() {
	}

	/** 注册方块（工厂式，Properties 由调用方给，id 在此自动注入）。 */
	public static Block block(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		Identifier id = ScpMod.id(name);
		Block block = factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, id)));
		return Registry.register(BuiltInRegistries.BLOCK, id, block);
	}

	/** 只为已有方块注册对应物品（BlockItem）。 */
	public static Item blockItem(String name, Block block) {
		Identifier id = ScpMod.id(name);
		Item item = new BlockItem(block,
				new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)));
		return Registry.register(BuiltInRegistries.ITEM, id, item);
	}

	/** 注册普通物品（工厂式）。 */
	public static Item item(String name, Function<Item.Properties, Item> factory) {
		Identifier id = ScpMod.id(name);
		Item item = factory.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)));
		return Registry.register(BuiltInRegistries.ITEM, id, item);
	}

	/** 注册声音事件。 */
	public static SoundEvent sound(String name) {
		Identifier id = ScpMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id,
				SoundEvent.createVariableRangeEvent(id));
	}
}
