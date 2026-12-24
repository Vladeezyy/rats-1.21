package com.github.alexthe666.rats.registry;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;

import com.github.alexthe666.rats.RatsMod;
import com.github.alexthe666.rats.data.ratlantis.tags.RatlantisBlockTags;
import com.github.alexthe666.rats.server.block.*;
import com.github.alexthe666.rats.server.block.entity.PiratHangingSignBlockEntity;
import com.github.alexthe666.rats.server.block.entity.PiratSignBlockEntity;
import com.github.alexthe666.rats.server.items.RatsBlockItem;
import com.github.alexthe666.rats.server.world.PiratTreeGrower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import dev.vladeezyy.rats.platform.Registrar;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.vladeezyy.rats.platform.RegistryEntry;

import java.util.function.Supplier;

@SuppressWarnings("deprecation")
public class RatlantisBlockRegistry {

	public static final Registrar<Block> BLOCKS = Registrar.create(BuiltInRegistries.BLOCK, RatsMod.MODID);

	public static final RegistryEntry<Block, Block> RATLANTIS_REACTOR = register("ratlantis_reactor", () -> new RatlantisReactorBlock(Registrar.blockProps().requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).strength(100.0F).lightLevel(value -> 15)));
	public static final RegistryEntry<Block, Block> RATGLOVE_FLOWER = register("ratglove_flower", () -> new FlowerBlock(RatsEffectRegistry.SYNESTHESIA.holder(), 6, Registrar.blockProps().pushReaction(PushReaction.POPPED).mapColor(MapColor.PLANT).noCollision().randomTicks().sound(BlockSoundSets.CROP).offsetType(BlockBehaviour.OffsetType.XZ)) {
		@Override
		public VoxelShape getShape(BlockState state, BlockGetter getter, BlockPos pos, CollisionContext context) {
			Vec3 vec3 = state.getOffset(pos);
			return Block.box(5.0D, 0.0D, 5.0D, 11.0D, 13.0D, 11.0D).move(vec3.x(), vec3.y(), vec3.z());
		}
	});
	public static final RegistryEntry<Block, Block> POTTED_RATGLOVE_FLOWER = BLOCKS.register("potted_ratglove_flower", () -> new FlowerPotBlock(RATGLOVE_FLOWER.get(), Registrar.blockCopy(Blocks.FLOWER_POT)));
	public static final RegistryEntry<Block, Block> CHUNKY_CHEESE_TOKEN = register("chunky_cheese_token", () -> new ChunkyCheeseTokenBlock(Registrar.blockProps().sound(BlockSoundSets.METAL).noOcclusion().strength(2.0F, 1000.0F)));
	public static final RegistryEntry<Block, Block> CHEESE_ORE = register("cheese_ore", () -> new Block(Registrar.blockProps().sound(BlockSoundSets.STONE).requiresCorrectToolForDrops().strength(2.0F, 3.0F)));
	public static final RegistryEntry<Block, Block> RATLANTEAN_GEM_ORE = register("ratlantean_gem_ore", () -> new Block(Registrar.blockProps().requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).strength(10.0F, 100.0F)));
	public static final RegistryEntry<Block, Block> ORATCHALCUM_ORE = register("oratchalcum_ore", () -> new Block(Registrar.blockProps().requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).strength(12.0F, 100.0F)));
	public static final RegistryEntry<Block, Block> ORATCHALCUM_BLOCK = register("oratchalcum_block", () -> new Block(Registrar.blockProps().requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).strength(10.0F, 100.0F)));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE = register("marbled_cheese", () -> new Block(Registrar.blockProps().mapColor(MapColor.TERRACOTTA_WHITE).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).strength(2.0F, 10.0F)));
	public static final RegistryEntry<Block, Block> BLACK_MARBLED_CHEESE = register("black_marbled_cheese", () -> new Block(Registrar.blockProps().mapColor(MapColor.TERRACOTTA_BLACK).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).strength(2.0F, 10.0F)));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_SLAB = register("marbled_cheese_slab", () -> new SlabBlock(Registrar.blockCopy(MARBLED_CHEESE.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_STAIRS = register("marbled_cheese_stairs", () -> new StairBlock(MARBLED_CHEESE.get().defaultBlockState(), Registrar.blockCopy(MARBLED_CHEESE.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_TILE = register("marbled_cheese_tile", () -> new Block(Registrar.blockCopy(MARBLED_CHEESE.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_CHISELED = register("marbled_cheese_chiseled", () -> new Block(Registrar.blockCopy(MARBLED_CHEESE.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_PILLAR = register("marbled_cheese_pillar", () -> new RotatedPillarBlock(Registrar.blockCopy(MARBLED_CHEESE.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK = register("marbled_cheese_brick", () -> new Block(Registrar.blockCopy(MARBLED_CHEESE.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_SLAB = register("marbled_cheese_brick_slab", () -> new SlabBlock(Registrar.blockCopy(MARBLED_CHEESE_BRICK.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_STAIRS = register("marbled_cheese_brick_stairs", () -> new StairBlock(MARBLED_CHEESE_BRICK.get().defaultBlockState(), Registrar.blockCopy(MARBLED_CHEESE_BRICK.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_CHISELED = register("marbled_cheese_brick_chiseled", () -> new Block(Registrar.blockCopy(MARBLED_CHEESE_BRICK.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_CRACKED = register("marbled_cheese_brick_cracked", () -> new Block(Registrar.blockCopy(MARBLED_CHEESE_BRICK.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_CRACKED_SLAB = register("marbled_cheese_brick_cracked_slab", () -> new SlabBlock(Registrar.blockCopy(MARBLED_CHEESE_BRICK_CRACKED.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_CRACKED_STAIRS = register("marbled_cheese_brick_cracked_stairs", () -> new StairBlock(MARBLED_CHEESE_BRICK_CRACKED.get().defaultBlockState(), Registrar.blockCopy(MARBLED_CHEESE_BRICK_CRACKED.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_MOSSY = register("marbled_cheese_brick_mossy", () -> new Block(Registrar.blockCopy(MARBLED_CHEESE_BRICK.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_MOSSY_SLAB = register("marbled_cheese_brick_mossy_slab", () -> new SlabBlock(Registrar.blockCopy(MARBLED_CHEESE_BRICK_MOSSY.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_BRICK_MOSSY_STAIRS = register("marbled_cheese_brick_mossy_stairs", () -> new StairBlock(MARBLED_CHEESE_BRICK_MOSSY.get().defaultBlockState(), Registrar.blockCopy(MARBLED_CHEESE_BRICK_MOSSY.get())));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_DIRT = register("marbled_cheese_dirt", () -> new Block(Registrar.blockProps().mapColor(MapColor.DIRT).strength(0.5F, 0.0F).sound(BlockSoundSets.GRAVEL)));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_GRASS = register("marbled_cheese_grass", () -> new MarbledCheeseGrassBlock(Registrar.blockProps().mapColor(MapColor.GRASS).strength(0.6F, 0.0F).sound(BlockSoundSets.GRASS)));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_RAT_HEAD = register("marbled_cheese_rat_head", () -> new RatlanteanAutomatonHeadBlock(Registrar.blockProps().mapColor(MapColor.WOOL).sound(BlockSoundSets.STONE).lightLevel(value -> 5).noCollision().dynamicShape().strength(1.0F, 0)));
	public static final RegistryEntry<Block, Block> MARBLED_CHEESE_GOLEM_CORE = register("marbled_cheese_golem_core", () -> new Block(Registrar.blockProps().mapColor(MapColor.WOOL).requiresCorrectToolForDrops().strength(5.0F, 30.0F).sound(BlockSoundSets.STONE).lightLevel(value -> 6)));
	public static final RegistryEntry<Block, Block> RATLANTIS_PORTAL = register("ratlantis_portal", () -> new RatlantisPortalBlock(Registrar.blockProps().pushReaction(PushReaction.IMMOVEABLE).sound(BlockSoundSets.BONE_BLOCK).strength(-1.0F).lightLevel(value -> 15).noCollision()));
	public static final RegistryEntry<Block, Block> COMPRESSED_RAT = register("compressed_rat", () -> new CompressedRatBlock(Registrar.blockProps().mapColor(MapColor.WOOL).sound(BlockSoundSets.WOOL).strength(0.6F, 0.0F)));
	public static final RegistryEntry<Block, Block> BRAIN_BLOCK = register("brain_block", () -> new SetupHorizontalBlock(Registrar.blockProps().mapColor(MapColor.WOOL).sound(BlockSoundSets.SLIME_BLOCK).strength(0.6F, 0.0F)));
	public static final RegistryEntry<Block, Block> PIRAT_SAPLING = register("pirat_sapling", () -> new SaplingBlock(PiratTreeGrower.PIRAT, Registrar.blockProps().pushReaction(PushReaction.POPPED).ignitedByLava().mapColor(MapColor.TERRACOTTA_GREEN).randomTicks().instabreak().lightLevel(value -> 3).noCollision().noOcclusion().sound(BlockSoundSets.GRASS)));
	public static final RegistryEntry<Block, Block> POTTED_PIRAT_SAPLING = BLOCKS.register("potted_pirat_sapling", () -> new FlowerPotBlock(PIRAT_SAPLING.get(), Registrar.blockCopy(Blocks.FLOWER_POT).lightLevel(value -> 3)));
	public static final RegistryEntry<Block, Block> PIRAT_LEAVES = register("pirat_leaves", () -> new UntintedParticleLeavesBlock(0.01F, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF4C522A), java.util.Optional.empty(), Registrar.blockCopy(Blocks.OAK_LEAVES).mapColor(MapColor.TERRACOTTA_GREEN).lightLevel(value -> 3).sound(BlockSoundSets.AZALEA_LEAVES)));
	public static final RegistryEntry<Block, Block> PIRAT_LOG = register("pirat_log", () -> new RotatedPillarBlock(Registrar.blockProps().ignitedByLava().mapColor(MapColor.COLOR_BROWN).lightLevel(value -> 3).noOcclusion().strength(2.0F).sound(BlockSoundSets.WOOD)) {
		public boolean skipRendering(BlockState state, BlockState sideState, Direction direction) {
			return sideState.is(RatlantisBlockTags.PIRAT_LOGS) || super.skipRendering(state, sideState, direction);
		}
	});
	public static final RegistryEntry<Block, Block> STRIPPED_PIRAT_LOG = register("stripped_pirat_log", () -> new RotatedPillarBlock(Registrar.blockProps().ignitedByLava().mapColor(MapColor.COLOR_GREEN).lightLevel(value -> 3).noOcclusion().strength(2.0F).sound(BlockSoundSets.WOOD)) {
		public boolean skipRendering(BlockState state, BlockState sideState, Direction direction) {
			return sideState.is(RatlantisBlockTags.PIRAT_LOGS) || super.skipRendering(state, sideState, direction);
		}
	});
	public static final RegistryEntry<Block, Block> PIRAT_WOOD = register("pirat_wood", () -> new RotatedPillarBlock(Registrar.blockProps().ignitedByLava().mapColor(MapColor.COLOR_GREEN).lightLevel(value -> 3).noOcclusion().strength(2.0F).sound(BlockSoundSets.WOOD)) {
		public boolean skipRendering(BlockState state, BlockState sideState, Direction direction) {
			return sideState.is(RatlantisBlockTags.PIRAT_LOGS) || super.skipRendering(state, sideState, direction);
		}
	});
	public static final RegistryEntry<Block, Block> STRIPPED_PIRAT_WOOD = register("stripped_pirat_wood", () -> new RotatedPillarBlock(Registrar.blockProps().ignitedByLava().mapColor(MapColor.COLOR_GREEN).lightLevel(value -> 3).noOcclusion().strength(2.0F).sound(BlockSoundSets.WOOD)) {
		public boolean skipRendering(BlockState state, BlockState sideState, Direction direction) {
			return sideState.is(RatlantisBlockTags.PIRAT_LOGS) || super.skipRendering(state, sideState, direction);
		}
	});
	public static final RegistryEntry<Block, Block> PIRAT_PLANKS = register("pirat_planks", () -> new HalfTransparentBlock(Registrar.blockProps().ignitedByLava().mapColor(MapColor.COLOR_GREEN).lightLevel(value -> 3).noOcclusion().strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD)));
	public static final RegistryEntry<Block, Block> PIRAT_PRESSURE_PLATE = register("pirat_pressure_plate", () -> new PressurePlateBlock(RatsMod.PIRAT_WOOD_SET, Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_TRAPDOOR = register("pirat_trapdoor", () -> new TrapDoorBlock(RatsMod.PIRAT_WOOD_SET, Registrar.blockCopy(PIRAT_PLANKS.get())));
	public static final RegistryEntry<Block, Block> PIRAT_STAIRS = register("pirat_stairs", () -> new StairBlock(PIRAT_PLANKS.get().defaultBlockState(), Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_BUTTON = register("pirat_button", () -> new ButtonBlock(RatsMod.PIRAT_WOOD_SET, 30, Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_SLAB = register("pirat_slab", () -> new SlabBlock(Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_FENCE_GATE = register("pirat_fence_gate", () -> new FenceGateBlock(RatsMod.PIRAT_WOOD_TYPE, Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_FENCE = register("pirat_fence", () -> new FenceBlock(Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_DOOR = register("pirat_door", () -> new DoorBlock(RatsMod.PIRAT_WOOD_SET, Registrar.blockCopy(PIRAT_PLANKS.get()).noOcclusion()));
	public static final RegistryEntry<Block, Block> PIRAT_SIGN = BLOCKS.register("pirat_sign", () -> new StandingSignBlock(RatsMod.PIRAT_WOOD_TYPE, Registrar.blockCopy(PIRAT_PLANKS.get()).noCollision().noOcclusion().strength(1.0F)) {
		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new PiratSignBlockEntity(pos, state);
		}
	});

	public static final RegistryEntry<Block, Block> PIRAT_WALL_SIGN = BLOCKS.register("pirat_wall_sign", () -> new WallSignBlock(RatsMod.PIRAT_WOOD_TYPE, Registrar.blockCopy(PIRAT_PLANKS.get()).overrideLootTable(PIRAT_SIGN.get().getLootTable()).noCollision().noOcclusion().strength(1.0F)) {
		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new PiratSignBlockEntity(pos, state);
		}
	});

	public static final RegistryEntry<Block, Block> PIRAT_HANGING_SIGN = BLOCKS.register("pirat_hanging_sign", () -> new CeilingHangingSignBlock(RatsMod.PIRAT_WOOD_TYPE, Registrar.blockCopy(PIRAT_PLANKS.get()).noCollision().noOcclusion().strength(1.0F)) {
		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new PiratHangingSignBlockEntity(pos, state);
		}
	});

	public static final RegistryEntry<Block, Block> PIRAT_WALL_HANGING_SIGN = BLOCKS.register("pirat_wall_hanging_sign", () -> new WallHangingSignBlock(RatsMod.PIRAT_WOOD_TYPE, Registrar.blockCopy(PIRAT_PLANKS.get()).overrideLootTable(PIRAT_HANGING_SIGN.get().getLootTable()).noCollision().noOcclusion().strength(1.0F)) {
		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new PiratHangingSignBlockEntity(pos, state);
		}
	});


	public static final RegistryEntry<Block, Block> DUTCHRAT_BELL = register("dutchrat_bell", () -> new DutchratBellBlock(Registrar.blockProps().mapColor(MapColor.GOLD).strength(5.0F).requiresCorrectToolForDrops().sound(BlockSoundSets.ANVIL)));
	public static final RegistryEntry<Block, Block> AIR_RAID_SIREN = register("air_raid_siren", () -> new AirRaidSirenBlock(Registrar.blockProps().mapColor(MapColor.WOOD).sound(BlockSoundSets.METAL).strength(5.0F, 1000.0F)));
	public static final RegistryEntry<Block, Block> RATLANTIS_UPGRADE_BLOCK = register("ratlantis_upgrade_block", () -> new RatUpgradeBlock(Registrar.blockProps().mapColor(MapColor.TERRACOTTA_YELLOW).sound(BlockSoundSets.SLIME_BLOCK).strength(0.6F, 0.0F)));

	private static final java.util.Map<String, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider>> COMPOSTABLE = java.util.Map.of(
		"pirat_sapling", net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_LOW, "pirat_leaves", net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_LOW,
		"ratglove_flower", net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders.COMPOSTABLE_MEDIUM);

	// 26.3: furnace fuel is an item component (26.2: the vanilla wood tags), the burn times of vanilla's oak items
	private static final java.util.Map<String, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider>> FUEL = java.util.Map.ofEntries(
		java.util.Map.entry("pirat_log", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS), java.util.Map.entry("stripped_pirat_log", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
		java.util.Map.entry("pirat_wood", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS), java.util.Map.entry("stripped_pirat_wood", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
		java.util.Map.entry("pirat_planks", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS), java.util.Map.entry("pirat_stairs", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
		java.util.Map.entry("pirat_slab", ContextIntProviders.COOKING_TIME_WOOD_SLABS), java.util.Map.entry("pirat_fence", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
		java.util.Map.entry("pirat_fence_gate", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS), java.util.Map.entry("pirat_trapdoor", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS),
		java.util.Map.entry("pirat_pressure_plate", ContextIntProviders.COOKING_TIME_WOOD_BLOCKS), java.util.Map.entry("pirat_door", ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE),
		java.util.Map.entry("pirat_button", ContextIntProviders.COOKING_TIME_WOOD_ITEMS_EXTRA_SMALL), java.util.Map.entry("pirat_sapling", ContextIntProviders.COOKING_TIME_DRY_PLANTS));

	public static RegistryEntry<Block, Block> register(String name, Supplier<Block> blockSupplier) {
		RegistryEntry<Block, Block> ret = BLOCKS.register(name, blockSupplier);
		RatlantisItemRegistry.ITEMS.register(name, () -> {
			net.minecraft.world.item.Item.Properties properties = Registrar.itemProps().useBlockDescriptionPrefix();
			// 26.3: composting is an item component (1.21.1: ComposterBlock.add in setup)
			var compostable = COMPOSTABLE.get(name);
			if (compostable != null) {
				properties.compostable(compostable);
			}
			var fuel = FUEL.get(name);
			if (fuel != null) {
				properties.cookingFuel(fuel);
			}
			return new RatsBlockItem(ret.get(), properties);
		});
		return ret;
	}
}
