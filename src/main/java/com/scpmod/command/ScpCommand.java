package com.scpmod.command;

import com.scpmod.config.AnomalyConfig;
import com.scpmod.content.ModBlocks;
import com.scpmod.content.ModItems;
import com.scpmod.item.ScpDocumentItem;
import com.scpmod.config.EventConfig;
import com.scpmod.config.ScpModConfig;
import com.scpmod.event.AnomalyController;
import com.scpmod.event.BreachEventManager;
import com.scpmod.event.ScpModStats;
import com.scpmod.hume.HumeRegion;
import com.scpmod.hume.HumeRegions;
import com.scpmod.scp.ScpRegistry;
import com.scpmod.block.entity.ContainmentUnitBlockEntity;
import com.scpmod.block.entity.TerminalBlockEntity;
import com.scpmod.structure.StationBlueprint;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

/** /scp debug and status commands (D20). */
public final class ScpCommand {
	private ScpCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static BlockPos lookedAtBlock(ServerPlayer player) {
		HitResult hit = player.pick(6.0D, 0.0F, false);
		return hit instanceof BlockHitResult blockHit ? blockHit.getBlockPos() : null;
	}

	// ---- 自定义休谟异常区域（管理员 / 持久化 / 禁止重叠） ----

	private static int addRegion(CommandContext<CommandSourceStack> context, BlockPos explicitPos) {
		ServerLevel level = context.getSource().getLevel();
		double target = DoubleArgumentType.getDouble(context, "target");
		double minRadius = DoubleArgumentType.getDouble(context, "minRadius");
		double maxRadius = DoubleArgumentType.getDouble(context, "maxRadius");
		if (!Double.isFinite(target) || !Double.isFinite(minRadius) || !Double.isFinite(maxRadius)
				|| maxRadius <= 0.0D || minRadius > maxRadius) {
			context.getSource().sendFailure(Component.translatable("command.scpmod.region.invalid_radius"));
			return 0;
		}
		BlockPos center;
		if (explicitPos != null) {
			center = explicitPos;
		} else {
			try {
				center = context.getSource().getPlayerOrException().blockPosition();
			} catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
				context.getSource().sendFailure(Component.translatable("command.scpmod.region.need_player"));
				return 0;
			}
		}
		HumeRegions regions = HumeRegions.get(context.getSource().getServer());
		HumeRegion region = new HumeRegion(HumeRegion.dimensionId(level.dimension()), center, target, minRadius, maxRadius);
		int result = regions.add(region);
		if (result < 0) {
			int overlapIndex = -result - 1;
			context.getSource().sendFailure(Component.translatable("command.scpmod.region.overlap", overlapIndex + 1));
			return 0;
		}
		int number = result + 1;
		context.getSource().sendSuccess(() -> Component.translatable("command.scpmod.region.added",
				number, region.describe()), true);
		return 1;
	}

	private static int removeRegion(CommandContext<CommandSourceStack> context) {
		int number = IntegerArgumentType.getInteger(context, "index");
		HumeRegions regions = HumeRegions.get(context.getSource().getServer());
		if (!regions.remove(number - 1)) {
			context.getSource().sendFailure(Component.translatable("command.scpmod.region.not_found", number));
			return 0;
		}
		context.getSource().sendSuccess(() -> Component.translatable("command.scpmod.region.removed", number), true);
		return 1;
	}

	private static int listRegions(CommandContext<CommandSourceStack> context) {
		HumeRegions regions = HumeRegions.get(context.getSource().getServer());
		if (regions.size() == 0) {
			context.getSource().sendSuccess(() -> Component.translatable("command.scpmod.region.empty"), false);
			return 0;
		}
		context.getSource().sendSuccess(() -> Component.translatable("command.scpmod.region.header", regions.size()), false);
		var list = regions.regions();
		for (int i = 0; i < list.size(); i++) {
			final int number = i + 1;
			final HumeRegion region = list.get(i);
			context.getSource().sendSuccess(() -> Component.literal("  #" + number + " " + region.describe()), false);
		}
		return 1;
	}

	private static int clearRegions(CommandContext<CommandSourceStack> context, boolean allDimensions) {
		ServerLevel level = context.getSource().getLevel();
		HumeRegions regions = HumeRegions.get(context.getSource().getServer());
		String dimensionId = allDimensions ? null : HumeRegion.dimensionId(level.dimension());
		int removed = regions.clear(dimensionId);
		context.getSource().sendSuccess(() -> Component.translatable(
				allDimensions ? "command.scpmod.region.cleared_all" : "command.scpmod.region.cleared", removed), true);
		return removed > 0 ? 1 : 0;
	}

	/** 定位最近的 SCP-006 不老泉（只搜索已加载区块内的液体方块）。 */
	private static int giveItem(CommandContext<CommandSourceStack> context, ItemStack stack) {
		try {
			ServerPlayer player = context.getSource().getPlayerOrException();
			player.getInventory().placeItemBackInInventory(stack);
			context.getSource().sendSuccess(() -> Component.translatable("command.scpmod.give",
					stack.getCount(), stack.getHoverName()), true);
			return 1;
		} catch (Exception exception) {
			context.getSource().sendFailure(Component.translatable("command.scpmod.give.no_player"));
			return 0;
		}
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("scp")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("status").executes(context -> {
					CommandSourceStack source = context.getSource();
					source.sendSuccess(() -> Component.translatable("command.scpmod.status",
							BreachEventManager.phase().name(),
							BreachEventManager.ticksRemaining(),
							ScpRegistry.size(),
							"disabled"), false);
					return 1;
				}))
				.then(Commands.literal("reload").executes(context -> {
					boolean ok = ScpModConfig.reload()
							& EventConfig.load()
							& AnomalyConfig.load()
							& com.scpmod.config.HumeConfig.load();
					context.getSource().sendSuccess(() -> Component.translatable(
							ok ? "command.scpmod.reloaded" : "command.scpmod.reload.failed"), true);
					return ok ? 1 : 0;
				}))
				.then(Commands.literal("document")
						.executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							ScpDocumentItem.recordAll(player);
							return 1;
						}))
				.then(Commands.literal("give")
						.then(Commands.literal("scp_500")
								.executes(context -> giveItem(context, new ItemStack(ModItems.SCP_500, 1)))
								.then(Commands.argument("count", IntegerArgumentType.integer(1, 59))
										.executes(context -> giveItem(context, new ItemStack(ModItems.SCP_500,
												IntegerArgumentType.getInteger(context, "count"))))))
						.then(Commands.literal("scp_005")
								.executes(context -> giveItem(context, new ItemStack(ModItems.SCP_005, 1))))
						.then(Commands.literal("scp_006_bucket")
								.executes(context -> giveItem(context, new ItemStack(ModItems.SCP_006_BUCKET, 1))))
						.then(Commands.literal("scp_006_bottle")
								.executes(context -> giveItem(context, new ItemStack(ModItems.SCP_006_BOTTLE, 1))))
						.then(Commands.literal("scp_document")
								.executes(context -> giveItem(context, new ItemStack(ModItems.SCP_DOCUMENT, 1))))
						.then(Commands.literal("kant_counter")
								.executes(context -> giveItem(context, new ItemStack(ModItems.KANT_COUNTER, 1))))
						.then(Commands.literal("lss_panel")
								.executes(context -> giveItem(context, new ItemStack(ModItems.LSS_PANEL, 1))))
						.then(Commands.literal("scranton_anchor")
								.executes(context -> giveItem(context, new ItemStack(ModItems.SCRANTON_ANCHOR, 1))))
						.then(Commands.literal("broken_entry")
								.executes(context -> giveItem(context, new ItemStack(ModItems.BROKEN_ENTRY, 1))))
						.then(Commands.literal("lss_device")
								.executes(context -> giveItem(context, new ItemStack(ModItems.LSS_DEVICE, 1))))
						.then(Commands.literal("wormhole")
								.executes(context -> giveItem(context, new ItemStack(ModItems.WORMHOLE, 1))))
						.then(Commands.literal("beryllium_bronze")
								.executes(context -> giveItem(context, new ItemStack(ModItems.BERYLLIUM_BRONZE, 1))))
						.then(Commands.literal("hume_detector")
								.executes(context -> giveItem(context, new ItemStack(ModItems.HUME_DETECTOR, 1)))))
				.then(Commands.literal("look").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					HitResult hit = player.pick(6.0D, 0.0F, false);
					if (hit instanceof BlockHitResult blockHit) {
						CommandSourceStack source = context.getSource();
						source.sendSuccess(() -> Component.translatable("command.scpmod.look",
								blockHit.getBlockPos().toShortString()), false);
						return 1;
					}
					context.getSource().sendFailure(Component.translatable("command.scpmod.look.none"));
					return 0;
				}))
				.then(Commands.literal("station")
						.then(Commands.literal("build").executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							ServerLevel level = context.getSource().getLevel();
							BlockPos origin = player.blockPosition().below();
							// 边界保护：站点高度可能超出当前维度范围，避免 setBlock 抛出异常。
							if (origin.getY() + StationBlueprint.HEIGHT >= level.getMaxY()
									|| origin.getY() - 1 <= level.getMinY()) {
								context.getSource().sendFailure(Component.translatable("command.scpmod.station.out_of_bounds"));
								return 0;
							}
							StationBlueprint.Site site = StationBlueprint.generate(level.getRandom());
							for (StationBlueprint.Op op : site.ops()) {
								level.setBlock(origin.offset(op.x(), op.y(), op.z()), op.state(), 3);
							}
							for (StationBlueprint.Unit unit : site.units()) {
								BlockPos pos = origin.offset(unit.x(), unit.y(), unit.z());
								level.setBlock(pos, StationBlueprint.containmentUnit(), 3);
								if (level.getBlockEntity(pos) instanceof ContainmentUnitBlockEntity be) {
									be.setContainedScp(unit.scpId());
								}
							}
							for (StationBlueprint.Terminal terminal : site.terminals()) {
								BlockPos pos = origin.offset(terminal.x(), terminal.y(), terminal.z());
								level.setBlock(pos, StationBlueprint.terminal(), 3);
								if (level.getBlockEntity(pos) instanceof TerminalBlockEntity be) {
									be.toggleArmed();
								}
							}
							context.getSource().sendSuccess(() -> Component.translatable("command.scpmod.station.built", origin.toShortString()), true);
							return 1;
						})))
				.then(Commands.literal("unit")
						.then(Commands.literal("set")
								.then(Commands.argument("scpId", com.mojang.brigadier.arguments.StringArgumentType.word())
										.executes(context -> {
											ServerPlayer player = context.getSource().getPlayerOrException();
											String scpId = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "scpId");
											BlockPos pos = lookedAtBlock(player);
											if (pos == null) {
												context.getSource().sendFailure(Component.translatable("command.scpmod.look.none"));
												return 0;
											}
											if (context.getSource().getLevel().getBlockEntity(pos) instanceof com.scpmod.block.entity.ContainmentUnitBlockEntity unit) {
												unit.setContainedScp(scpId.contains(":") ? scpId : "scpmod:" + scpId);
												context.getSource().sendSuccess(() -> Component.literal("unit " + pos.toShortString() + " now holds " + unit.containedScp()), true);
												return 1;
											}
											context.getSource().sendFailure(Component.literal("not a containment unit"));
											return 0;
										})))
						.then(Commands.literal("empty").executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							BlockPos pos = lookedAtBlock(player);
							if (pos == null) {
								context.getSource().sendFailure(Component.translatable("command.scpmod.look.none"));
								return 0;
							}
							if (context.getSource().getLevel().getBlockEntity(pos) instanceof com.scpmod.block.entity.ContainmentUnitBlockEntity unit) {
								unit.setContainedScp("");
								context.getSource().sendSuccess(() -> Component.literal("unit " + pos.toShortString() + " emptied"), true);
								return 1;
							}
							context.getSource().sendFailure(Component.literal("not a containment unit"));
							return 0;
						})))
				.then(Commands.literal("anomaly")
						.then(Commands.literal("clear").executes(context -> {
							boolean removed = AnomalyController.despawn(context.getSource().getLevel());
							context.getSource().sendSuccess(() -> Component.translatable(
									removed ? "command.scpmod.anomaly.cleared" : "command.scpmod.anomaly.none"), true);
							return removed ? 1 : 0;
						})))
				.then(Commands.literal("event")
						.then(Commands.literal("start").executes(context -> {
							ServerLevel level = context.getSource().getLevel();
							ServerPlayer player = context.getSource().getPlayerOrException();
							String scpId = ScpRegistry.all().stream().findFirst().map(d -> d.id().toString()).orElse("");
							boolean started = BreachEventManager.start(level, player.blockPosition(), scpId);
							context.getSource().sendSuccess(() -> Component.translatable(
									started ? "command.scpmod.event.started" : "message.scpmod.containment.disabled"), true);
							return started ? 1 : 0;
						}))
						.then(Commands.literal("stop").executes(context -> {
							boolean stopped = BreachEventManager.stop();
							context.getSource().sendSuccess(() -> Component.translatable(stopped ? "command.scpmod.event.stopped" : "command.scpmod.event.idle"), true);
							return stopped ? 1 : 0;
						})))
				.then(Commands.literal("hume")
						.executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							double ambient = player.level() instanceof ServerLevel serverLevel
									? com.scpmod.hume.HumeField.sample(serverLevel, player.blockPosition()).ambient()
									: com.scpmod.hume.HumeField.get(player.level());
							double own = com.scpmod.hume.PlayerHume.get(player);
							context.getSource().sendSuccess(() -> Component.literal(
									"环境休谟 " + com.scpmod.hume.Hume.format(ambient)
											+ " | 自身休谟 " + com.scpmod.hume.Hume.format(own)), false);
							return 1;
						})
						.then(Commands.literal("set")
								.then(Commands.argument("value", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0D, 2000.0D))
										.executes(context -> {
											ServerPlayer player = context.getSource().getPlayerOrException();
											double value = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(context, "value");
											com.scpmod.hume.PlayerHume.set(player, value);
											context.getSource().sendSuccess(() -> Component.literal(
													"自身休谟已设为 " + com.scpmod.hume.Hume.format(value)), true);
											return 1;
										})))
						.then(Commands.literal("reset").executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							com.scpmod.hume.PlayerHume.set(player, com.scpmod.hume.Hume.BASELINE);
							context.getSource().sendSuccess(() -> Component.literal("自身休谟已重置为 100.0"), true);
							return 1;
						}))
						.then(Commands.literal("health")
								.then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
										.then(Commands.argument("base", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1.0D, 1024.0D))
												.executes(context -> {
													ServerPlayer target = net.minecraft.commands.arguments.EntityArgument.getPlayer(context, "player");
													double base = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(context, "base");
													boolean ok = com.scpmod.event.HumeHandler.repairHealthCap(target, base);
													context.getSource().sendSuccess(() -> Component.translatable(
															ok ? "message.scpmod.hume.repaired" : "message.scpmod.hume.repair.invalid",
															com.scpmod.hume.Hume.format(base)), true);
													return ok ? 1 : 0;
												}))))
						.then(Commands.literal("ambient")
								.then(Commands.literal("reset").executes(context -> {
									com.scpmod.hume.HumeField.override(context.getSource().getLevel().dimension(), null);
									context.getSource().sendSuccess(() -> Component.translatable(
											"command.scpmod.hume.ambient.reset"), true);
									return 1;
								}))
								.then(Commands.argument("value", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0D, 2000.0D))
										.executes(context -> {
											double value = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(context, "value");
											com.scpmod.hume.HumeField.override(context.getSource().getLevel().dimension(), value);
											context.getSource().sendSuccess(() -> Component.literal(
													"本维度环境休谟已精确覆盖为 " + com.scpmod.hume.Hume.format(value) + "（/scp hume ambient reset 恢复自然值）"), true);
											return 1;
										}))))
				.then(Commands.literal("humes_region")
						.then(Commands.literal("add")
								.then(Commands.argument("target", DoubleArgumentType.doubleArg(0.0D, 2000.0D))
										.then(Commands.argument("minRadius", DoubleArgumentType.doubleArg(0.0D, 4096.0D))
												.then(Commands.argument("maxRadius", DoubleArgumentType.doubleArg(0.0D, 4096.0D))
														.executes(context -> addRegion(context, null))
														.then(Commands.argument("pos", BlockPosArgument.blockPos())
																.executes(context -> addRegion(context,
																		BlockPosArgument.getBlockPos(context, "pos"))))))))
						.then(Commands.literal("remove")
								.then(Commands.argument("index", IntegerArgumentType.integer(1))
										.executes(ScpCommand::removeRegion)))
						.then(Commands.literal("list").executes(ScpCommand::listRegions))
						.then(Commands.literal("clear")
								.executes(context -> clearRegions(context, false))
								.then(Commands.literal("all").executes(context -> clearRegions(context, true)))))
				.then(Commands.literal("leave3001").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					return com.scpmod.event.Scp3001Handler.leave(player) ? 1 : 0;
				}))
				.then(Commands.literal("enter3001").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					return com.scpmod.event.Scp3001Handler.enter(player) ? 1 : 0;
				}))
				.then(Commands.literal("stats").executes(context -> {
					context.getSource().sendSuccess(() -> Component.literal("[scpmod] " + ScpModStats.summary()), false);
					return 1;
				}))
				.then(Commands.literal("scps").executes(context -> {
					String list = ScpRegistry.all().stream().map(d -> d.id().toString()).reduce((a, b) -> a + ", " + b).orElse("-");
					context.getSource().sendSuccess(() -> Component.literal("registered: " + list), false);
					return 1;
				})));
	}
}
