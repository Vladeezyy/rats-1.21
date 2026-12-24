package com.github.alexthe666.rats.registry;

import com.github.alexthe666.rats.RatsMod;
import com.github.alexthe666.rats.server.block.RatTrapBlock;
import com.github.alexthe666.rats.server.block.RatlanteanAutomatonHeadBlock;
import com.github.alexthe666.rats.server.block.entity.RatTrapBlockEntity;
import com.github.alexthe666.rats.server.entity.misc.PlagueDoctor;
import com.github.alexthe666.rats.server.entity.monster.boss.BlackDeath;
import com.github.alexthe666.rats.server.entity.projectile.CheeseCannonball;
import com.github.alexthe666.rats.server.entity.projectile.PurifyingLiquid;
import com.github.alexthe666.rats.server.entity.projectile.RatCaptureNet;
import com.github.alexthe666.rats.server.entity.projectile.VialOfSentience;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.mojang.serialization.MapCodec;
import dev.vladeezyy.rats.platform.Platform;
import dev.vladeezyy.rats.platform.Registrar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * What dispensers do with the mod's items. 26.4: a list of behaviors is data ({@code data/rats/dispense_behavior}), tried
 * in order until one does something, and an item names its list in the {@code dispense_behavior} component
 * ({@link Item.Properties#dispensed}); the mod registers the kinds of behaviors it adds.
 */
public final class RatsDispenserRegistry {

	/** Worn or nothing (vanilla's equipment list drops it) */
	public static final ResourceKey<List<DispenseBehavior>> HAT = list("hat");
	public static final ResourceKey<List<DispenseBehavior>> RAT_HEAD = list("rat_head");
	public static final ResourceKey<List<DispenseBehavior>> RATBOW_ESSENCE = list("ratbow_essence");
	public static final ResourceKey<List<DispenseBehavior>> DYE = list("dye");
	public static final ResourceKey<List<DispenseBehavior>> CHEESE_CANNONBALL = list("cheese_cannonball");
	public static final ResourceKey<List<DispenseBehavior>> RAT_CAPTURE_NET = list("rat_capture_net");
	public static final ResourceKey<List<DispenseBehavior>> PURIFYING_LIQUID = list("purifying_liquid");
	public static final ResourceKey<List<DispenseBehavior>> CRIMSON_LIQUID = list("crimson_liquid");
	public static final ResourceKey<List<DispenseBehavior>> VIAL_OF_SENTIENCE = list("vial_of_sentience");
	public static final ResourceKey<List<DispenseBehavior>> PLAGUE_DOCTORATE = list("plague_doctorate");
	public static final ResourceKey<List<DispenseBehavior>> PLAGUE_TOME = list("plague_tome");
	public static final ResourceKey<List<DispenseBehavior>> CHEESE = list("cheese");

	public static final Registrar<MapCodec<? extends DispenseBehavior>> TYPES = Registrar.create(Registries.DISPENSE_BEHAVIOR_TYPE, RatsMod.MODID);

	static {
		type("build_rat_golem", null, RatsDispenserRegistry::buildRatGolem);
		type("special_dye_rat", RatsSoundRegistry.ESSENCE_APPLIED, (source, stack) -> dyeRat(source, rat -> rat.applySpecialDyeIfPossible(stack)));
		type("dye_rat", RatsSoundRegistry.ESSENCE_APPLIED, (source, stack) -> dyeRat(source, rat -> rat.applyNormalDyeIfPossible(stack)));
		projectile("cheese_cannonball", (level, position) -> new CheeseCannonball(RatlantisEntityRegistry.CHEESE_CANNONBALL.get(), level));
		projectile("rat_capture_net", (level, position) -> new RatCaptureNet(RatsEntityRegistry.RAT_CAPTURE_NET.get(), level));
		projectile("purifying_liquid", (level, position) -> new PurifyingLiquid(level, position.x(), position.y(), position.z(), false));
		projectile("crimson_liquid", (level, position) -> new PurifyingLiquid(level, position.x(), position.y(), position.z(), true));
		projectile("vial_of_sentience", (level, position) -> new VialOfSentience(RatlantisEntityRegistry.VIAL_OF_SENTIENCE.get(), level));
		type("make_plague_doctor", RatsSoundRegistry.PLAGUE_DOCTOR_SUMMON, RatsDispenserRegistry::makePlagueDoctor);
		type("summon_black_death", RatsSoundRegistry.BLACK_DEATH_SUMMON, RatsDispenserRegistry::summonBlackDeath);
		type("bait_rat_trap", null, RatsDispenserRegistry::baitTrap);
	}

	private RatsDispenserRegistry() {
	}

	private static ResourceKey<List<DispenseBehavior>> list(String name) {
		return ResourceKey.create(Registries.DISPENSE_BEHAVIOR, Identifier.fromNamespaceAndPath(RatsMod.MODID, name));
	}

	/** Dyes are vanilla's (and other mods') items: the loaders give them our list as a default component */
	public static boolean isDye(Item item) {
		return item instanceof DyeItem;
	}

	public static void addDyeBehavior(DataComponentMap.Builder components, HolderLookup.Provider context) {
		components.set(DataComponents.DISPENSE_BEHAVIOR, context.getOrThrow(DYE));
	}

	private static void type(String name, @Nullable Supplier<SoundEvent> sound, BiPredicate<BlockSource, ItemStack> action) {
		TYPES.register(name, () -> new Action(sound, action).codec());
	}

	/** Starts at the dispenser's front (in the original the cannonball, net and vial started at 0, 0, 0) */
	private static void projectile(String name, ProjectileFactory factory) {
		TYPES.register("shoot_" + name, () -> new Shoot(factory).codec());
	}

	private interface ProjectileFactory {
		Projectile create(Level level, Position position);
	}

	/** A behavior without settings; the action says whether it did something (it takes from the stack itself) */
	private static class Action implements DispenseBehavior {
		private final MapCodec<DispenseBehavior> codec = MapCodec.unit(this);
		@Nullable
		private final Supplier<SoundEvent> sound;
		private final BiPredicate<BlockSource, ItemStack> action;

		private Action(@Nullable Supplier<SoundEvent> sound, BiPredicate<BlockSource, ItemStack> action) {
			this.sound = sound;
			this.action = action;
		}

		@Override
		public DispenseResult execute(BlockSource source, ItemStack stack) {
			return this.action.test(source, stack) ? DispenseResult.success(stack) : DispenseResult.failure();
		}

		@Override
		public void playSuccessSound(BlockSource source) {
			if (this.sound != null) {
				source.level().playSound(null, source.pos(), this.sound.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
			} else {
				DispenseBehavior.super.playSuccessSound(source);
			}
		}

		@Override
		public MapCodec<DispenseBehavior> codec() {
			return this.codec;
		}
	}

	private static final class Shoot extends Action {
		private Shoot(ProjectileFactory factory) {
			super(null, (source, stack) -> {
				Position position = DispenserBlock.getDispensePosition(source);
				Direction direction = source.state().getValue(DispenserBlock.FACING);
				Projectile projectile = factory.create(source.level(), position);
				projectile.setPos(position.x(), position.y(), position.z());
				projectile.shoot(direction.getStepX(), direction.getStepY() + 0.1F, direction.getStepZ(), 1.1F, 6.0F);
				source.level().addFreshEntity(projectile);
				stack.shrink(1);
				return true;
			});
		}

		@Override
		public void playSuccessSound(BlockSource source) {
			source.level().levelEvent(1002, source.pos(), 0);
		}
	}

	private static BlockPos front(BlockSource source) {
		return source.pos().relative(source.state().getValue(DispenserBlock.FACING));
	}

	private static boolean buildRatGolem(BlockSource source, ItemStack stack) {
		Level level = source.level();
		Direction direction = source.state().getValue(DispenserBlock.FACING);
		BlockPos pos = front(source);
		if (!level.isEmptyBlock(pos) || !RatlanteanAutomatonHeadBlock.canSpawnGolem(level, pos)) {
			return false;
		}
		level.setBlock(pos, RatlantisBlockRegistry.MARBLED_CHEESE_RAT_HEAD.get().defaultBlockState().setValue(RatlanteanAutomatonHeadBlock.FACING, direction.getAxis() == Direction.Axis.Y ? Direction.NORTH : direction.getOpposite()), 3);
		level.gameEvent(null, GameEvent.BLOCK_PLACE, pos);
		RatlanteanAutomatonHeadBlock.trySpawnGolem(level, pos);
		stack.shrink(1);
		return true;
	}

	private static boolean dyeRat(BlockSource source, java.util.function.Predicate<TamedRat> dye) {
		for (TamedRat rat : source.level().getEntitiesOfClass(TamedRat.class, new AABB(front(source)), LivingEntity::isAlive)) {
			if (dye.test(rat)) {
				return true;
			}
		}
		return false;
	}

	private static boolean makePlagueDoctor(BlockSource source, ItemStack stack) {
		ServerLevel level = source.level();
		for (Villager villager : level.getEntitiesOfClass(Villager.class, new AABB(front(source)), villager -> villager.isAlive() && !villager.isBaby() && (villager.getVillagerData().profession().is(VillagerProfession.NITWIT) || villager.getVillagerData().profession().is(VillagerProfession.NONE)))) {
			PlagueDoctor doctor = new PlagueDoctor(RatsEntityRegistry.PLAGUE_DOCTOR.get(), level);
			doctor.copyPosition(villager);
			villager.discard();
			doctor.setWillDespawn(false);
			Platform.INSTANCE.finalizeMobSpawn(doctor, level, level.getCurrentDifficultyAt(source.pos()), EntitySpawnReason.CONVERSION, null);
			level.addFreshEntity(doctor);
			doctor.setNoAi(villager.isNoAi());
			if (villager.hasCustomName()) {
				doctor.setCustomName(villager.getCustomName());
			}
			stack.shrink(1);
			return true;
		}
		return false;
	}

	/** The tome is not used up: it drops, as in the original */
	private static boolean summonBlackDeath(BlockSource source, ItemStack stack) {
		ServerLevel level = source.level();
		AABB box = new AABB(front(source));
		boolean summoned = false;
		for (PlagueDoctor doctor : level.getEntitiesOfClass(PlagueDoctor.class, box, doctor -> doctor.isAlive() && !doctor.isBaby() && !doctor.willDespawn())) {
			BlackDeath death = new BlackDeath(RatsEntityRegistry.BLACK_DEATH.get(), level);
			death.copyPosition(doctor);
			doctor.discard();
			Platform.INSTANCE.finalizeMobSpawn(death, level, level.getCurrentDifficultyAt(source.pos()), EntitySpawnReason.CONVERSION, null);
			level.addFreshEntity(death);
			death.setNoAi(doctor.isNoAi());
			if (doctor.hasCustomName()) {
				death.setCustomName(doctor.getCustomName());
			}
			for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box.inflate(16.0F))) {
				RatsAdvancementsRegistry.BLACK_DEATH_SUMMONED.get().trigger(player);
			}
			summoned = true;
		}
		if (summoned) {
			net.minecraft.core.dispenser.DropItemDispenseBehavior.spawnItem(source, stack.split(1));
		}
		return summoned;
	}

	private static boolean baitTrap(BlockSource source, ItemStack stack) {
		Level level = source.level();
		BlockPos pos = front(source);
		if (!level.getBlockState(pos).is(RatsBlockRegistry.RAT_TRAP.get()) || level.getBlockState(pos).getValue(RatTrapBlock.SHUT)
			|| !(level.getBlockEntity(pos) instanceof RatTrapBlockEntity trap) || !trap.getBait().isEmpty()) {
			return false;
		}
		trap.setBaitStack(stack.split(1));
		level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 1);
		return true;
	}
}
