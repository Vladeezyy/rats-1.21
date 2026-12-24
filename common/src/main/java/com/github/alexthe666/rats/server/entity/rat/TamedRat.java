package com.github.alexthe666.rats.server.entity.rat;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.Prediction;import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import com.github.alexthe666.rats.server.misc.Values;

import net.minecraft.world.item.Item;
import java.util.function.Function;
import java.util.HashMap;
import java.util.Map;
import dev.vladeezyy.rats.platform.Platform;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.server.level.ServerLevel;
import com.github.alexthe666.rats.server.misc.RatsCaps;
import net.minecraft.core.Holder;
import com.github.alexthe666.rats.server.capability.SelectedRats;
import com.github.alexthe666.rats.server.misc.StoredItems;
import com.github.alexthe666.rats.server.misc.ItemNbt;
import dev.vladeezyy.rampart.animation.Animation;
import com.github.alexthe666.rats.RatConfig;
import com.github.alexthe666.rats.RatsMod;
import com.github.alexthe666.rats.client.events.RatsClientEvents;
import com.github.alexthe666.rats.data.tags.RatsItemTags;
import com.github.alexthe666.rats.registry.*;
import com.github.alexthe666.rats.server.block.RatCageBlock;
import com.github.alexthe666.rats.server.block.RatTubeBlock;
import com.github.alexthe666.rats.server.entity.RatMount;
import com.github.alexthe666.rats.server.entity.ai.goal.*;
import com.github.alexthe666.rats.server.entity.ai.goal.harvest.RatHarvestCropsGoal;
import com.github.alexthe666.rats.server.entity.ai.navigation.control.*;
import com.github.alexthe666.rats.server.entity.ai.navigation.navigation.EtherealRatNavigation;
import com.github.alexthe666.rats.server.entity.ai.navigation.navigation.RatFlightNavigation;
import com.github.alexthe666.rats.server.entity.ai.navigation.navigation.RatNavigation;
import com.github.alexthe666.rats.server.entity.mount.RatBiplaneMount;
import com.github.alexthe666.rats.server.entity.mount.RatMountBase;
import com.github.alexthe666.rats.server.items.OreRatNuggetItem;
import com.github.alexthe666.rats.server.items.RatSackItem;
import com.github.alexthe666.rats.server.items.RatStaffItem;
import com.github.alexthe666.rats.server.items.upgrades.*;
import com.github.alexthe666.rats.server.items.upgrades.interfaces.*;
import com.github.alexthe666.rats.server.message.ManageRatStaffPacket;
import com.github.alexthe666.rats.server.message.RatsNetworkHandler;
import com.github.alexthe666.rats.server.message.SetDancingRatPacket;
import com.github.alexthe666.rats.server.misc.RatUpgradeUtils;
import com.github.alexthe666.rats.server.misc.RatUtils;
import com.github.alexthe666.rats.server.misc.RatVariant;
import com.github.alexthe666.rats.server.misc.RatsLangConstants;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import dev.vladeezyy.rats.platform.transfer.FluidStack;
import dev.vladeezyy.rats.platform.transfer.ItemHandler;
import dev.vladeezyy.rats.platform.transfer.ItemHandlers;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class TamedRat extends InventoryRat {

	private static final EntityDataAccessor<Boolean> TOGA = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> VISUAL_FLAG = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DYED = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Byte> DYE_COLOR = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DANCING = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DANCE_MOVES = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> HELD_RF = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> RESPAWN_COUNTDOWN = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Optional<GlobalPos>> PICKUP_POS = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.OPTIONAL_GLOBAL_POS);
	private static final EntityDataAccessor<Optional<GlobalPos>> DEPOSIT_POS = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.OPTIONAL_GLOBAL_POS);
	private static final EntityDataAccessor<Boolean> IS_IN_WHEEL = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<String> SPECIAL_DYE = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> MOUNT_RESPAWN_COOLDOWN = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(TamedRat.class, EntityDataSerializers.BOOLEAN);

	public Direction depositFacing = Direction.UP;
	public Direction pickupFacing = Direction.UP;
	public boolean crafting = false;
	public boolean climbingTube = false;
	public int cookingProgress = 0;
	public int coinCooldown = 0;
	public int breedCooldown = 0;
	public BlockPos jukeboxPos;
	public FluidStack transportingFluid = FluidStack.EMPTY;
	private Goal harvestGoal;
	private Goal pickupGoal;
	private Goal depositGoal;
	private Goal attackGoal;
	private Goal targetGoal;
	/*
	   0 = tamed navigator
	   1 = flight navigator
	   2 = tube navigator
	   3 = aquatic navigator
	   4 = ethereal navigator
	   5 = cage navigator
	 */
	protected int navigatorType;
	public int rangedAttackCooldown = 0;
	public int visualCooldown = 0;
	private int poopCooldown = 0;
	public int pickpocketCooldown = 0;
	public int randomEffectCooldown = 0;
	private int updateNavigationCooldown;
	public boolean isCurrentlyWorking;
	private final Multimap<Holder<Attribute>, AttributeModifier> attributeChanges = HashMultimap.create();

	public TamedRat(EntityType<? extends TamableAnimal> type, Level level) {
		super(type, level);
		// 26.x: drop chances per slot (above 1: always dropped, unharmed)
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			this.setDropChance(slot, 2.0F);
		}
		this.xpReward = 0;
		this.updateNavigationCooldown = 100;
	}

	@Override
	public float maxUpStep() {
		return 1.0F;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 8.0D)
				.add(Attributes.MOVEMENT_SPEED, 0.35D)
				.add(Attributes.FLYING_SPEED, 0.35D)
				.add(Attributes.ATTACK_DAMAGE, 1.0D)
				.add(Attributes.FOLLOW_RANGE, 12.0D);
	}

	@Override
	protected void registerGoals() {
		this.harvestGoal = new RatHarvestCropsGoal(this);
		this.pickupGoal = new RatPickupGoal(this, RatPickupGoal.PickupType.INVENTORY);
		this.depositGoal = new RatDepositGoal(this, RatDepositGoal.DepositType.INVENTORY);
		this.attackGoal = new RatMeleeAttackGoal(this, 1.3D, true);
		this.targetGoal = new RatHuntGoal(this, true, new ArrayList<>());
		this.goalSelector.addGoal(0, new RatFloatGoal(this));
		this.goalSelector.addGoal(1, this.attackGoal);
		this.goalSelector.addGoal(2, new RatFollowOwnerGoal(this, 1.25D, 10.0F, 3.0F));
		this.goalSelector.addGoal(2, new RatStayCloseToHomeGoal(this, 1.1D));
		this.goalSelector.addGoal(3, this.harvestGoal);
		this.goalSelector.addGoal(4, this.depositGoal);
		this.goalSelector.addGoal(5, this.pickupGoal);
		// #850 / #945: vanilla's SitWhenOrderedToGoal also "sits" a pet whose owner is offline (getOwner() == null): it
		// restarted every tick and stopped the rat's path each time, so working rats froze when the owner left.
		// Rats sit only when ordered to.
		this.goalSelector.addGoal(6, new SitWhenOrderedToGoal(this) {
			@Override
			public boolean canUse() {
				return TamedRat.this.isTame() && !TamedRat.this.isInWater() && (TamedRat.this.onGround() || TamedRat.this.noPhysics) && TamedRat.this.isOrderedToSit();
			}
		});
		this.goalSelector.addGoal(7, new RatWanderGoal(this, 1.25D));
		this.goalSelector.addGoal(7, new RatPatrolGoal(this));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, LivingEntity.class, 6.0F) {
			@Override
			public boolean canUse() {
				return ((TamedRat) this.mob).sleepProgress <= 0.0F && super.canUse();
			}
		});
		this.goalSelector.addGoal(9, new RandomLookAroundGoal(this) {
			@Override
			public boolean canUse() {
				return ((TamedRat) this.mob).sleepProgress <= 0.0F && super.canUse();
			}
		});
		this.targetSelector.addGoal(0, new RatTargetItemsGoal(this));
		this.targetSelector.addGoal(1, this.targetGoal);
		this.targetSelector.addGoal(2, new RatOwnerHurtByTargetGoal(this));
		this.targetSelector.addGoal(3, new RatOwnerHurtTargetGoal(this));
	}

	protected void setupDynamicAI() {
		AtomicReference<Goal> newHarvest = new AtomicReference<>(new RatHarvestCropsGoal(this));
		AtomicReference<Goal> newDeposit = new AtomicReference<>(new RatDepositGoal(this, RatDepositGoal.DepositType.INVENTORY));
		AtomicReference<Goal> newPickup = new AtomicReference<>(new RatPickupGoal(this, RatPickupGoal.PickupType.INVENTORY));
		AtomicReference<Goal> newAttack = new AtomicReference<>(new RatMeleeAttackGoal(this, 1.45D, true));

		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof ChangesAIUpgrade, (stack, slot) ->
				((ChangesAIUpgrade) stack.getItem()).addNewWorkGoals(this).forEach(goal -> {
					if (!(goal instanceof RatWorkGoal workGoal)) {
						throw new IllegalArgumentException("Rat Goals must implement the interface RatWorkGoal! Goal" + goal.getClass().getName() + "doesnt do this!");
					}
					switch (workGoal.getRatTaskType()) {
						case ATTACK -> newAttack.set(goal);
						case DEPOSIT -> newDeposit.set(goal);
						case PICKUP -> newPickup.set(goal);
						case HARVEST -> newHarvest.set(goal);
					}
				})
		);

		if (!this.level().isClientSide()) {
			this.goalSelector.removeGoal(this.harvestGoal);
			this.goalSelector.removeGoal(this.depositGoal);
			this.goalSelector.removeGoal(this.pickupGoal);
			this.goalSelector.removeGoal(this.attackGoal);

			this.attackGoal = newAttack.get();
			this.depositGoal = newDeposit.get();
			this.pickupGoal = newPickup.get();
			this.harvestGoal = newHarvest.get();

			this.goalSelector.addGoal(1, this.attackGoal);
			this.goalSelector.addGoal(3, this.depositGoal);
			this.goalSelector.addGoal(4, this.pickupGoal);
			this.goalSelector.addGoal(5, this.harvestGoal);

			this.targetSelector.removeGoal(this.targetGoal);
			ItemStack filterUpgrade = RatUpgradeUtils.getUpgrade(this, RatsItemRegistry.RAT_UPGRADE_MOB_FILTER.get());

			if (!filterUpgrade.isEmpty()) {
				this.targetGoal = new RatHuntGoal(this, MobFilterUpgradeItem.isWhitelist(filterUpgrade), MobFilterUpgradeItem.getSelectedMobs(filterUpgrade));
			} else {
				this.targetGoal = new RatHuntGoal(this, true, new ArrayList<>());
			}

			this.targetSelector.addGoal(1, this.targetGoal);

			this.switchNavigator(this.wantedNavigator());
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(TOGA, false);
		builder.define(DANCING, false);
		builder.define(DANCE_MOVES, 0);
		builder.define(HELD_RF, 0);
		builder.define(RESPAWN_COUNTDOWN, 0);
		builder.define(VISUAL_FLAG, false);
		builder.define(DYED, false);
		builder.define(FLYING, false);
		builder.define(DYE_COLOR, (byte) 0);
		builder.define(DEPOSIT_POS, Optional.empty());
		builder.define(PICKUP_POS, Optional.empty());
		builder.define(IS_IN_WHEEL, false);
		builder.define(SPECIAL_DYE, "rainbow");
		builder.define(MOUNT_RESPAWN_COOLDOWN, 20);
	}

	/** The navigator for where the rat is and its upgrades; an ethereal rat phases through cages and tubes too */
	private int wantedNavigator() {
		int upgrade = this.hasFlightUpgrade() ? 1
				: RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_AQUATIC.get()) ? 3
				: RatUpgradeUtils.hasUpgrade(this, RatlantisItemRegistry.RAT_UPGRADE_ETHEREAL.get()) ? 4 : 0;
		if (upgrade == 4) {
			return 4;
		}
		return this.isInCage() ? 5 : this.isInTube() ? 2 : upgrade;
	}

	// the rat's own navigation from the start (navigator 0); the original got it from the navigation check after 5 s
	// and walked with the vanilla one (no tubes, holes or cages) until then
	@Override
	protected PathNavigation createNavigation(Level level) {
		return new RatNavigation(this, level);
	}

	/** The walking navigation, kept with the path it follows when the rat goes into or out of a tube or a cage */
	private RatNavigation walkingNavigation() {
		return this.navigation instanceof RatNavigation walking ? walking : new RatNavigation(this, this.level());
	}

	public void switchNavigator(int type) {
		if (type == 0) { //tamed
			this.moveControl = new RatMoveControl(this);
			this.navigation = this.walkingNavigation();
			this.navigatorType = 0;
		} else if (type == 1) { //flying
			this.moveControl = new RatFlightMoveControl(this, 1.0F);
			this.navigation = new RatFlightNavigation(this, this.level());
			this.navigatorType = 1;
		} else if (type == 2) { //tube
			this.moveControl = new RatTubeMoveControl(this);
			this.navigation = this.walkingNavigation();
			this.navigatorType = 2;
		} else if (type == 3) { //aquatic
			this.moveControl = new SmoothSwimmingMoveControl(this, 360, 360, 10.0F, 1.0F, true);
			this.navigation = new AmphibiousPathNavigation(this, this.level());
			this.navigatorType = 3;
		} else if (type == 4) { //ethereal
			this.moveControl = new EtherealRatMoveControl(this);
			this.navigation = new EtherealRatNavigation(this, this.level());
			this.navigatorType = 4;
		} else if (type == 5) { //cage
			this.moveControl = new RatCageMoveControl(this);
			this.navigation = this.walkingNavigation();
			this.navigatorType = 5;
		}
	}

	private int lastFluidSoundTick = -100;

	/** #870: the bucket sounds of carrying fluids, at most once a second (a source filling every tick spammed them) */
	public void playFluidSound(net.minecraft.sounds.SoundEvent sound) {
		if (this.tickCount - this.lastFluidSoundTick >= 20) {
			this.lastFluidSoundTick = this.tickCount;
			this.playSound(sound, 1, 1);
		}
	}

	private int stuckFoodTicks;

	/**
	 * #838: a rat holding food it may not eat under its command (hunt, gather, harvest, transport) and with nowhere to
	 * deposit it kept it forever, and every work goal waits for an empty paw. It drops it after 5 seconds.
	 */
	private void dropUneatableFood() {
		if (this.level().isClientSide()) {
			return;
		}
		ItemStack held = this.getMainHandItem();
		if (!held.isEmpty() && !this.getCommand().allowsEating && this.getDepositPos().isEmpty() && RatUtils.isRatFood(held)
			&& !this.isCurrentlyWorking && !this.holdsItemInHandUpgrade()) {
			if (++this.stuckFoodTicks >= 100) {
				this.spawnAtLocation((net.minecraft.server.level.ServerLevel) this.level(), held);
				this.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				this.stuckFoodTicks = 0;
			}
		} else {
			this.stuckFoodTicks = 0;
		}
	}

	@Override
	public boolean isHoldingFood() {
		if (!this.getCommand().allowsEating && !RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_ORE_DOUBLING.get()))
			return false;
		return !this.getMainHandItem().isEmpty() && RatUpgradeUtils.forEachUpgradeBool(this, (stack) -> stack.isRatHoldingFood(this), RatUtils.isRatFood(this.getMainHandItem()));
	}

	@Override
	public boolean isVisuallySitting() {
		return super.isVisuallySitting() || this.isDancing();
	}

	@Override
	public boolean isHoldingItemInHands() {
		return (this.isHoldingFood() || (!this.getMainHandItem().isEmpty() && this.cookingProgress > 0) || this.holdsItemInHandUpgrade() || this.getMBTransferRate() > 0) && this.sleepProgress <= 0.0F;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity entity) {
		if (this.getVehicle() instanceof LivingEntity living && this.isRidingSpecialMount()) {
			return living.doHurtTarget((net.minecraft.server.level.ServerLevel) living.level(), entity);
		}
		boolean flag = entity.hurtOrSimulate(this.damageSources().mobAttack(this), (float) ((int) this.getAttributeValue(Attributes.ATTACK_DAMAGE)));
		if (flag) {
			if (this.level() instanceof ServerLevel serverLevel) {
				EnchantmentHelper.doPostAttackEffects(serverLevel, entity, this.damageSources().mobAttack(this));
			}
			this.getMainHandItem().hurtAndBreak(1, this, EquipmentSlot.MAINHAND);
			RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof PostAttackUpgrade, (stack, slot) -> ((PostAttackUpgrade) stack.getItem()).afterHit(this, (LivingEntity) entity));
		}
		return flag;
	}

	public boolean isInCage() {
		return this.level().getBlockState(this.blockPosition()).getBlock() instanceof RatCageBlock;
	}

	public boolean isInTube() {
		return this.level().getBlockState(this.blockPosition()).getBlock() instanceof RatTubeBlock;
	}

	@Override
	public boolean onClimbable() {
		return this.isInTube() ? this.climbingTube : super.onClimbable();
	}

	@Override
	public int getArmorValue() {
		return super.getArmorValue() * RatConfig.ratArmorMultiplier;
	}

	@Override
	public boolean removeWhenFarAway(double dist) {
		return false;
	}

	// tamed rats share the rats spawn category with wild ones; vanilla's spawner (and the garbage piles, which read
	// its counts) skips only persistent mobs, so without this many tamed rats stopped wild rats from spawning
	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	protected MovementEmission getMovementEmission() {
		return RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_SCULKED.get()) ? MovementEmission.SOUNDS : MovementEmission.ALL;
	}

	// the original's canDrownInFluidType (NeoForge only): with both water upgrades the rat keeps its air (both loaders)
	@Override
	protected int decreaseAirSupply(int air) {
		if (RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_AQUATIC.get()) && RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_UNDERWATER.get())) {
			return air;
		}
		return super.decreaseAirSupply(air);
	}

	@Override
	public void addAdditionalSaveData(ValueOutput tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("NavCooldown", this.updateNavigationCooldown);
		tag.putInt("CookingProgress", this.cookingProgress);
		tag.putInt("BreedCooldown", this.breedCooldown);
		tag.putInt("CoinCooldown", this.coinCooldown);
		tag.putInt("PickpocketCooldown", this.pickpocketCooldown);
		tag.putInt("MountCooldown", this.getMountCooldown());
		tag.putInt("TransportingRF", this.getHeldRF());
		tag.putInt("RespawnCountdown", this.getRespawnCountdown());
		tag.putInt("Command", this.getCommandInteger());
		tag.putBoolean("VisualFlag", this.getVisualFlag());
		tag.putBoolean("Dancing", this.isDancing());
		tag.putBoolean("Toga", this.hasToga());
		tag.putBoolean("Dyed", this.isDyed());
		tag.putByte("DyeColor", (byte) this.getDyeColor());
		tag.putString("SpecialDye", this.getSpecialDye());
		this.getDepositPos().flatMap(pos -> GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).resultOrPartial(RatsMod.LOGGER::error)).ifPresent(tag1 -> Values.put(tag, "DepositPos", tag1));
		this.getPickupPos().flatMap(pos -> GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).resultOrPartial(RatsMod.LOGGER::error)).ifPresent(tag1 -> Values.put(tag, "PickupPos", tag1));
		tag.putInt("DepositFacing", this.depositFacing.ordinal());
		tag.putInt("PickupFacing", this.pickupFacing.ordinal());
		tag.putInt("RandomEffectCooldown", this.randomEffectCooldown);
		if (this.transportingFluid != null) {
			CompoundTag fluidTag = new CompoundTag();
			fluidTag.merge((CompoundTag) this.transportingFluid.saveOptional(this.registryAccess()));
			Values.put(tag, "TransportingFluid", fluidTag);
		}
	}

	@Override
	public void readAdditionalSaveData(ValueInput tag) {
		super.readAdditionalSaveData(tag);
		this.updateNavigationCooldown = tag.getIntOr("NavCooldown", 0);
		this.cookingProgress = tag.getIntOr("CookingProgress", 0);
		this.breedCooldown = tag.getIntOr("BreedCooldown", 0);
		this.coinCooldown = tag.getIntOr("CoinCooldown", 0);
		this.pickpocketCooldown = tag.getIntOr("PickpocketCooldown", 0);
		this.setMountCooldown(tag.getIntOr("MountCooldown", 0));
		this.randomEffectCooldown = tag.getIntOr("RandomEffectCooldown", 0);
		this.setHeldRF(tag.getIntOr("TransportingRF", 0));
		this.setRespawnCountdown(tag.getIntOr("RespawnCountdown", 0));
		this.setCommandInteger(tag.getIntOr("Command", 0));
		this.setDancing(tag.getBooleanOr("Dancing", false));
		this.setVisualFlag(tag.getBooleanOr("VisualFlag", false));
		this.setToga(tag.getBooleanOr("Toga", false));
		this.setDyed(tag.getBooleanOr("Dyed", false));
		this.setDyeColor((tag.getByteOr("DyeColor", (byte) 0)));
		this.setSpecialDye(tag.getStringOr("SpecialDye", ""));
		if (Values.contains(tag, "DepositPos")) {
			this.setDepositPos(GlobalPos.CODEC.parse(NbtOps.INSTANCE, Values.get(tag, "DepositPos")).resultOrPartial(RatsMod.LOGGER::error).orElse(null));
		}
		if (Values.contains(tag, "PickupPos")) {
			this.setPickupPos(GlobalPos.CODEC.parse(NbtOps.INSTANCE, Values.get(tag, "PickupPos")).resultOrPartial(RatsMod.LOGGER::error).orElse(null));
		}
		if (Values.contains(tag, "DepositFacing")) {
			this.depositFacing = Direction.from3DDataValue(tag.getIntOr("DepositFacing", 0));
		}
		if (Values.contains(tag, "PickupFacing")) {
			this.pickupFacing = Direction.from3DDataValue(tag.getIntOr("PickupFacing", 0));
		}
		if (Values.contains(tag, "TransportingFluid")) {
			CompoundTag fluidTag = Values.compound(tag, "TransportingFluid");
			if (!fluidTag.isEmpty()) {
				this.transportingFluid = FluidStack.parseOptional(this.registryAccess(), fluidTag);
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.isBaby() && this.getCommand() != RatCommand.SIT) {
			this.setCommand(RatCommand.SIT);
		}
		this.dropUneatableFood();
		if (this.breedCooldown > 0) {
			this.breedCooldown--;
		}
		if (this.isOrderedToSit() && this.getTarget() != null) {
			this.setTarget(null);
		}

		if (this.getTarget() != null && this.getMountCooldown() > 0) {
			this.setTarget(null);
		}

		if (this.getRespawnCountdown() > 0) {
			if (this.level().isClientSide() && this.tickCount % 5 == 0) {
				double d0 = this.position().x();
				double d1 = this.position().y() + 0.25D;
				double d2 = this.position().z();
				double d3 = ((double) this.getRandom().nextFloat() - 0.5D) * 0.15D;
				double d4 = ((double) this.getRandom().nextFloat() - 0.5D) * 0.15D;
				double d5 = ((double) this.getRandom().nextFloat() - 0.5D) * 0.15D;
				this.level().addParticle(ParticleTypes.END_ROD, d0, d1, d2, d3, d4, d5);
			}
			this.setRespawnCountdown(this.getRespawnCountdown() - 1);
		}
		this.setNoAi(this.getRespawnCountdown() > 0);

		if (!this.level().isClientSide() && this.getMountEntityType() != null && !this.isPassenger() && this.getMountCooldown() == 0) {
			Entity entity = this.getMountEntityType().create(this.level(), EntitySpawnReason.MOB_SUMMONED);
			entity.copyPosition(this);
			if (entity instanceof Mob mob && this.level() instanceof ServerLevelAccessor accessor) {
				Platform.INSTANCE.finalizeMobSpawn(mob, accessor, ((net.minecraft.world.level.ServerLevelAccessor) this.level()).getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
			}
			this.level().addFreshEntity(entity);

			this.level().broadcastEntityEvent(this, (byte) 127);
			this.startRiding(entity, true, true);
		}

		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof TickRatUpgrade, (stack, slot) -> ((TickRatUpgrade) stack.getItem()).tick(this));

		if (RatConfig.upgradeRegenRate > 0) {
			RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof StatBoostingUpgrade, (stack, slot) -> {
				if (((StatBoostingUpgrade) stack.getItem()).regeneratesHealth() && this.getHealth() < this.getMaxHealth() && this.tickCount % RatConfig.upgradeRegenRate == 0) {
					this.heal(1.0F);
				}
			});
		}

		if (this.updateNavigationCooldown-- <= 0) {
			this.updateNavigationCooldown = 10;
			// only on a change: re-creating the navigation every 3 s dropped the rat's current path, and the cage or
			// tube navigator stayed after the rat left the cage or tube; checked twice a second, so a rat entering a
			// tube climbs in it right away (#907)
			int type = this.wantedNavigator();
			if (type != this.navigatorType) {
				this.switchNavigator(type);
			}
		}

		// #907: up tube shafts and slowly down them, as in 1.12 (1.19+ kept only onClimbable, which climbs only while the
		// rat pushes against a wall, so a rat in the middle of a shaft never went up)
		if (this.climbingTube || this.navigatorType == 2) {
			if (this.isInTube()) {
				Vec3 motion = this.getDeltaMovement();
				if (this.climbingTube) {
					this.setDeltaMovement(motion.x, Math.min(motion.y + 0.1D, 0.2D), motion.z);
				} else if (!this.onGround() && motion.y < 0.0D) {
					this.setDeltaMovement(motion.x, motion.y * 0.6D, motion.z);
				}
			} else {
				this.climbingTube = false;
			}
		}

		// #871: the ethereal rat phases through blocks and floats (1.15 had noClip; since 1.19 the gravity was put
		// back here every tick and nothing let it through walls)
		boolean ethereal = this.navigatorType == 4 && !this.isPassenger();
		if (!this.level().isClientSide()) {
			this.noPhysics = ethereal;
			if (ethereal) {
				this.setOnGround(false);
			}
		}
		this.setNoGravity(this.isFlying() || ethereal);
		if (this.isFlying()) {
			if (this.isOrderedToSit() || this.verticalCollisionBelow || this.onGround()) {
				this.setFlying(false);
			}
			if (Math.abs(this.getDeltaMovement().x()) < 0.01D && Math.abs(this.getDeltaMovement().z()) < 0.01D) {
				if (Math.abs(this.getDeltaMovement().y()) > 0.0D) {
					this.setDeltaMovement(this.getDeltaMovement().multiply(1.0D, 0.1D, 1.0D));
				}
			}
		}

		if (this.isInWheel() && !this.level().getBlockState(this.blockPosition()).is(RatsBlockRegistry.RAT_CAGE_WHEEL.get())) {
			this.setInWheel(false);
		}

		if (this.getMountCooldown() > 0) {
			this.setMountCooldown(this.getMountCooldown() - 1);
		}
		if (this.rangedAttackCooldown > 0) {
			this.rangedAttackCooldown--;
		}
		if (this.visualCooldown > 0) {
			this.visualCooldown--;
		}
		if (this.poopCooldown > 0) {
			this.poopCooldown--;
		}
		if (this.isDancing() && this.getAnimation() != this.getDanceAnimation()) {
			this.setAnimation(this.getDanceAnimation());
		}
		if (this.isDancing() && (this.jukeboxPos == null || this.jukeboxPos.distToCenterSqr(this.getX(), this.getY(), this.getZ()) > 256.0D || !this.level().getBlockState(this.jukeboxPos).is(Blocks.JUKEBOX))) {
			this.setDancing(false);
		}
		if (!this.level().isClientSide() && this.level().getBlockState(this.blockPosition()).is(RatsBlockRegistry.RAT_QUARRY_PLATFORM.get()) && this.level().isEmptyBlock(this.blockPosition().above())) {
			this.setPos(this.getX(), this.getY() + 1, this.getZ());
			this.getNavigation().stop();
		}

		if (this.jumping && !this.level().isClientSide() && this.level().getBlockState(this.blockPosition().above()).is(RatsBlockRegistry.RAT_QUARRY_PLATFORM.get()) && this.level().isEmptyBlock(this.blockPosition().above(2))) {
			this.setPos(this.getX(), this.getY() + 1, this.getZ());
			this.getNavigation().stop();
		}
	}

	@Override
	public boolean fireImmune() {
		return this.getRespawnCountdown() > 0 || super.fireImmune();
	}

	@Override
	public boolean isPushedByFluid() {
		return !RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_QUARRY.get()) && !RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_AQUATIC.get()) && super.isPushedByFluid();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (this.isBaby() || this.isInvulnerableTo(level, source) || (source.is(DamageTypes.IN_WALL) && this.isPassenger())) {
			return false;
		} else {
			Entity entity = source.getEntity();

			if (entity != null && !(entity instanceof Player) && !(entity instanceof AbstractArrow)) {
				amount = (amount + 1.0F) / 2.0F;
			}

			boolean flag = super.hurtServer(level, source, amount);

			if (flag && this.getVehicle() != null && this.isRidingSpecialMount()) {
				this.getVehicle().hurt(source, amount);
				this.setInvulnerableTime(20);
				return false;
			}

			return flag;
		}
	}

	@Override
	public ItemStack getPickResult() {
		return SpawnEggItem.byId(RatsEntityRegistry.RAT.get()).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	public void setFlying(boolean flying) {
		this.getEntityData().set(FLYING, flying);
	}

	public boolean isFlying() {
		return this.getEntityData().get(FLYING);
	}

	public void setToga(boolean toga) {
		this.getEntityData().set(TOGA, toga);
	}

	public boolean hasToga() {
		return this.getEntityData().get(TOGA);
	}

	public boolean getVisualFlag() {
		return this.getEntityData().get(VISUAL_FLAG);
	}

	public void setVisualFlag(boolean flag) {
		this.getEntityData().set(VISUAL_FLAG, flag);
	}

	public boolean isDancing() {
		return this.getEntityData().get(DANCING);
	}

	public void setDancing(boolean dancing) {
		this.getEntityData().set(DANCING, dancing);
	}

	public int getDanceMoves() {
		return this.getEntityData().get(DANCE_MOVES);
	}

	public void setDanceMoves(int moves) {
		this.getEntityData().set(DANCE_MOVES, moves);
	}

	public int getHeldRF() {
		return this.getEntityData().get(HELD_RF);
	}

	public void setHeldRF(int rf) {
		this.getEntityData().set(HELD_RF, rf);
	}

	public int getRespawnCountdown() {
		return this.getEntityData().get(RESPAWN_COUNTDOWN);
	}

	public void setRespawnCountdown(int respawn) {
		this.getEntityData().set(RESPAWN_COUNTDOWN, respawn);
	}

	public boolean isInWheel() {
		return this.getEntityData().get(IS_IN_WHEEL);
	}

	public void setInWheel(boolean wheel) {
		this.getEntityData().set(IS_IN_WHEEL, wheel);
	}

	public boolean isDyed() {
		return this.getEntityData().get(DYED);
	}

	public void setDyed(boolean dyed) {
		this.getEntityData().set(DYED, dyed);
	}

	public int getDyeColor() {
		return this.getEntityData().get(DYE_COLOR);
	}

	public void setDyeColor(int color) {
		this.getEntityData().set(DYE_COLOR, (byte) (color));
	}

	public String getSpecialDye() {
		return this.getEntityData().get(SPECIAL_DYE);
	}

	public void setSpecialDye(String keyword) {
		this.getEntityData().set(SPECIAL_DYE, keyword);
	}


	public Optional<GlobalPos> getPickupPos() {
		return this.getEntityData().get(PICKUP_POS);
	}

	public void setPickupPos(@Nullable GlobalPos pos) {
		this.getEntityData().set(PICKUP_POS, Optional.ofNullable(pos));
	}

	public Optional<GlobalPos> getDepositPos() {
		return this.getEntityData().get(DEPOSIT_POS);
	}

	public void setDepositPos(@Nullable GlobalPos pos) {
		this.getEntityData().set(DEPOSIT_POS, Optional.ofNullable(pos));
	}

	public int getMountCooldown() {
		return this.getEntityData().get(MOUNT_RESPAWN_COOLDOWN);
	}

	public void setMountCooldown(int cooldown) {
		this.getEntityData().set(MOUNT_RESPAWN_COOLDOWN, cooldown);
	}

	@Override
	public void onItemEaten() {
		ItemStack handCopy = this.getMainHandItem().copy();
		if (RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_ORE_DOUBLING.get()) && OreDoublingRatUpgradeItem.isProcessable(this.level(), handCopy)) {
			ItemStack attemptedSmelt = handCopy.copy();
			SingleRecipeInput input = new SingleRecipeInput(attemptedSmelt);
			SmeltingRecipe recipe = this.level() instanceof ServerLevel server ? server.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, server).map(RecipeHolder::value).orElse(null) : null;
			if (recipe != null && !recipe.assemble(input).isEmpty()) {
				attemptedSmelt = recipe.assemble(input);
			}

			if (!attemptedSmelt.is(handCopy.getItem())) {
				ItemStack nugget = OreRatNuggetItem.saveResourceToNugget(attemptedSmelt).copyWithCount(2);
				if (RatConfig.ratFartNoises) {
					this.playSound(RatsSoundRegistry.RAT_POOP.get(), 0.5F + this.getRandom().nextFloat() * 0.5F, 1.0F + this.getRandom().nextFloat() * 0.5F);
				}
				if (!this.level().isClientSide()) {
					this.spawnAtLocation((net.minecraft.server.level.ServerLevel) this.level(), nugget, 0.0F);
				}
				this.getMainHandItem().shrink(1);
			}
		} else if (this.getRandom().nextFloat() <= 0.05F) {
			ItemStack nugget = new ItemStack(RatsItemRegistry.RAT_NUGGET.get());
			if (RatConfig.ratFartNoises) {
				this.playSound(RatsSoundRegistry.RAT_POOP.get(), 0.5F + this.getRandom().nextFloat() * 0.5F, 1.0F + this.getRandom().nextFloat() * 0.5F);
			}
			if (!this.level().isClientSide()) {
				this.spawnAtLocation((net.minecraft.server.level.ServerLevel) this.level(), nugget, 0.0F);
			}
		} else {
			this.getMainHandItem().shrink(1);
		}
	}

	public void createBabiesFrom(TamedRat mother, TamedRat father) {
		TamedRat baby = new TamedRat(RatsEntityRegistry.TAMED_RAT.get(), this.level());
		baby.setMale(this.getRandom().nextBoolean());
		RatVariant babyColor;
		if ((father.getColorVariant().isBreedingExclusive() || mother.getColorVariant().isBreedingExclusive()) && this.getRandom().nextInt(6) == 0) {
			babyColor = RatVariant.getRandomBreedingExclusiveVariant(this.getRandom());
		} else {
			if (this.getRandom().nextInt(10) == 0) {
				babyColor = RatVariant.getRandomVariant(this.getRandom(), true);
			} else {
				babyColor = this.getRandom().nextBoolean() ? father.getColorVariant() : mother.getColorVariant();
			}
		}
		baby.setColorVariant(babyColor);
		baby.setPos(mother.getX() - 0.5F + mother.getRandom().nextFloat(), mother.getY(), mother.getZ() - 0.5F + mother.getRandom().nextFloat());
		baby.setAge(-24000);
		baby.setCommand(RatCommand.SIT);
		if (mother.isTame()) {
			baby.setTame(true, true);
			baby.setOwnerReference(mother.getOwnerReference());
		} else if (father.isTame()) {
			baby.setTame(true, true);
			baby.setOwnerReference(father.getOwnerReference());
		}
		this.level().addFreshEntity(baby);
	}

	@Override
	public boolean isPickable() {
		return !(this.getVehicle() instanceof Player);
	}

	private final Map<Item, HeldResult> heldResults = new HashMap<>(2);

	private record HeldResult(ItemStack input, ItemStack result, int until) {
	}

	/**
	 * What an upgrade makes of the stack, remembered for a second while the stack stays the same: the chef, archeologist
	 * and ore doubling upgrades ask every tick, and each answer is a pass over all recipes of a type
	 */
	public ItemStack heldResult(Item upgrade, ItemStack stack, Function<ItemStack, ItemStack> recipe) {
		HeldResult known = this.heldResults.get(upgrade);
		if (known == null || known.until() <= this.tickCount || !ItemStack.matches(known.input(), stack)) {
			known = new HeldResult(stack.copy(), recipe.apply(stack), this.tickCount + 20);
			this.heldResults.put(upgrade, known);
		}
		return known.result().copy();
	}

	/** The upgrades inside the rat's combined upgrades, see {@link com.github.alexthe666.rats.server.misc.RatUpgradeUtils} */
	public final com.github.alexthe666.rats.server.misc.RatUpgradeUtils.Contents[] combinedUpgrades = new com.github.alexthe666.rats.server.misc.RatUpgradeUtils.Contents[3];

	public <R extends SingleItemRecipe> ItemStack getResultForRecipe(RecipeType<R> recipe, ItemStack stack) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		Optional<R> optional = this.level() instanceof ServerLevel server ? server.recipeAccess().getRecipeFor(recipe, input, server).map(RecipeHolder::value) : Optional.empty();
		if (optional.isPresent()) {
			ItemStack itemstack = optional.get().assemble(input);
			if (!itemstack.isEmpty()) {
				ItemStack itemstack1 = itemstack.copy();
				itemstack1.setCount(stack.getCount() * itemstack.getCount());
				return itemstack1;
			}
		}
		return ItemStack.EMPTY;
	}

	public boolean tryDepositItemInContainers(ItemStack burntItem) {
		if (this.level().getBlockEntity(this.blockPosition()) != null) {
			BlockEntity te = this.level().getBlockEntity(this.blockPosition());
			if (te != null) {
				Optional<ItemHandler> handler = RatsCaps.items(te, Direction.UP);
				if (handler.isPresent()) {
					if (ItemHandlers.insertItem(handler.get(), burntItem, true).isEmpty()) {
						ItemHandlers.insertItem(handler.get(), burntItem, false);
						return true;
					}
				}
			}
		}
		return false;
	}

	@Override
	protected void doPush(Entity entity) {
		if (!this.crafting) {
			entity.push(this);
		}
	}

	public Animation getDanceAnimation() {
		if (this.getDanceMoves() == 0) {
			return ANIMATION_DANCE;
		}
		return NO_ANIMATION;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean playerKill) {
		if (this.hasToga()) {
			this.spawnAtLocation((net.minecraft.server.level.ServerLevel) this.level(), new ItemStack(RatlantisItemRegistry.RAT_TOGA.get()), 0.0F);
		}
		super.dropCustomDeathLoot(level, source, playerKill);
	}

	public void spawnAngelCopy() {
		TamedRat copy = RatsEntityRegistry.TAMED_RAT.get().create(this.level(), EntitySpawnReason.MOB_SUMMONED);
		CompoundTag tag = Values.save(this);
		tag.putShort("HurtTime", (short) 0);
		tag.putInt("HurtByTimestamp", 0);
		tag.putShort("DeathTime", (short) 0);
		// the copy is a new entity: not this one's id
		tag.remove("UUID");
		Values.load(copy, tag);
		// #910: the attributes are not in this tag, so the upgrades' health, armor and speed are applied again (the
		// angel came back with 8 health and kept it until an upgrade changed)
		copy.onUpgradeChanged();
		copy.setHealth(copy.getMaxHealth());
		copy.copyPosition(this);
		copy.setRespawnCountdown(1200);
		if (copy.isVisuallySitting()) {
			copy.sitProgress = 20.0F;
		}
		if (this.hasCustomName()) {
			copy.setCustomName(this.getCustomName());
		}
		copy.clearFire();
		this.level().addFreshEntity(copy);
	}

	/** 26.4: canBeAffected is final (immunity is by entity type tags), the upgrades refuse the effect here */
	public boolean resistsEffect(MobEffectInstance instance) {
		return instance.getEffect() == MobEffects.POISON && (RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_POISON.get()) || RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_DAMAGE_PROTECTION.get()));
	}

	@Override
	public boolean addEffect(MobEffectInstance instance, @Nullable Entity source) {
		return !this.resistsEffect(instance) && super.addEffect(instance, source);
	}

	@Override
	public void forceAddEffect(MobEffectInstance instance, @Nullable Entity source) {
		if (!this.resistsEffect(instance)) {
			super.forceAddEffect(instance, source);
		}
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack itemstack = player.getItemInHand(hand);
		if (this.getRespawnCountdown() > 0 || itemstack.is(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(RatsMod.MODID, "rat_spawn_egg")))) {
			return InteractionResult.PASS;
		}
		if (RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_CARRAT.get())) {
			if (player.getFoodData().needsFood()) {
				player.getFoodData().eat(1, 0.1F);
				player.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
				for (int i = 0; i < 8; i++) {
					double d0 = this.getRandom().nextGaussian() * 0.02D;
					double d1 = this.getRandom().nextGaussian() * 0.02D;
					double d2 = this.getRandom().nextGaussian() * 0.02D;
					this.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, Items.CARROT), this.getX() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), this.getY() + (double) (this.getRandom().nextFloat() * this.getBbHeight() * 2.0F) - (double) this.getBbHeight(), this.getZ() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), d0, d1, d2);
				}
				if (RatConfig.carratDamagePerBite > 0.0D) {
					this.hurt(this.damageSources().playerAttack(player), (float) RatConfig.carratDamagePerBite);
				}
				return InteractionResult.SUCCESS;
			}
		}
		if (this.isBaby()) {
			if (itemstack.is(RatsItemTags.CHEESE_ITEMS)) {
				if (!player.getAbilities().instabuild) {
					itemstack.shrink(1);
				}
				this.ageUp(getSpeedUpSecondsWhenFeeding(-this.getAge()), true);
				return InteractionResult.SUCCESS;
			}
			if (itemstack.is(RatsItemRegistry.CREATIVE_CHEESE.get())) {
				this.ageUp(-(this.getAge() / 20), true);
				return InteractionResult.SUCCESS;
			}
		}
		if (!this.isBaby() && this.isOwnedBy(player)) {
			if (player.isSecondaryUseActive() && !this.isPassenger()) {
				if (player.getPassengers().size() < 3) {
					this.startRiding(player, true, true);
					player.sendOverlayMessage(Component.translatable(RatsLangConstants.RAT_DISMOUNT));
				}
				return InteractionResult.SUCCESS;
			}
			if (itemstack.is(RatsItemRegistry.RAT_PAPERS.get())) {
				InteractionResult result = itemstack.interactLivingEntity(player, this, hand);
				if (result.consumesAction()) {
					return result;
				}
			} else if (itemstack.is(RatlantisItemRegistry.RAT_TOGA.get())) {
				if (!this.hasToga()) {
					if (!player.isCreative()) {
						itemstack.shrink(1);
					}
				} else {
					if (!this.level().isClientSide()) {
						this.spawnAtLocation((net.minecraft.server.level.ServerLevel) this.level(), new ItemStack(RatlantisItemRegistry.RAT_TOGA.get()), 0.0F);
					}
				}
				this.setToga(!this.hasToga());
				this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1F, 1.5F);
				return InteractionResult.SUCCESS;
			} else if (itemstack.is(RatsBlockRegistry.DYE_SPONGE.get().asItem()) && this.isDyed()) {
				this.setDyed(false);
				this.setDyeColor(0);
				this.setSpecialDye("");
				for (int i = 0; i < 8; i++) {
					double d0 = this.getRandom().nextGaussian() * 0.02D;
					double d1 = this.getRandom().nextGaussian() * 0.02D;
					double d2 = this.getRandom().nextGaussian() * 0.02D;
					this.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, RatsBlockRegistry.DYE_SPONGE.get().asItem()), this.getX() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), this.getY() + (double) (this.getRandom().nextFloat() * this.getBbHeight() * 2.0F) - (double) this.getBbHeight(), this.getZ() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), d0, d1, d2);
				}
				this.playSound(RatsSoundRegistry.DYE_SPONGE_USED.get(), this.getSoundVolume(), this.getVoicePitch());
				return InteractionResult.SUCCESS;
			} else if (itemstack.is(RatsItemRegistry.RATBOW_ESSENCE.get()) && this.applySpecialDyeIfPossible(itemstack)) {
				return InteractionResult.SUCCESS;
			} else if (this.applyNormalDyeIfPossible(itemstack)) {
				return InteractionResult.SUCCESS;
			} else if (itemstack.is(RatsItemRegistry.RAT_SACK.get())) {
				if (RatSackItem.getRatsInSack(itemstack) >= RatConfig.ratSackCapacity) {
					player.sendOverlayMessage(Component.translatable(RatsLangConstants.RAT_SACK_TOO_FULL).withStyle(ChatFormatting.RED));
					return InteractionResult.PASS;
				} else {
					RatSackItem.packRatIntoSack(itemstack, this, RatSackItem.getRatsInSack(itemstack) + 1);
					this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, 1);
					this.discard();
					player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
					return InteractionResult.SUCCESS;
				}
			} else if (itemstack.getItem() instanceof RatStaffItem) {
				SelectedRats.of(player).ifPresent(cap -> cap.setSelectedRat(this));
				player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
				if (!this.level().isClientSide() && player instanceof ServerPlayer sp) {
					RatsNetworkHandler.toPlayer(sp, new ManageRatStaffPacket(this.getId(), BlockPos.ZERO, Direction.NORTH.ordinal(), false, false));
				}
				player.sendOverlayMessage(Component.translatable(RatsLangConstants.RAT_STAFF_BIND, this.getName()));
				return InteractionResult.SUCCESS;
			} else if (itemstack.is(Items.ARROW)) {
				itemstack.shrink(1);
				ItemStack arrow = new ItemStack(RatsItemRegistry.RAT_ARROW.get());
				CompoundTag tag = new CompoundTag();
				// the rat's save data (its name included, as the original stored it)
				CompoundTag ratTag = Values.save(this);
				tag.put("Rat", ratTag);
				ItemNbt.setTag(arrow, tag);
				if (itemstack.isEmpty()) {
					player.setItemInHand(hand, arrow);
				} else if (!player.getInventory().add(arrow)) {
					player.drop(arrow, false, Prediction.SERVER_ONLY);
				}
				this.playSound(RatsSoundRegistry.RAT_HURT.get(), 1, 1);
				player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
				this.discard();
				return InteractionResult.SUCCESS;
			} else {
				return super.mobInteract(player, hand);
			}
		}
		return InteractionResult.PASS;
	}

	public boolean applyNormalDyeIfPossible(ItemStack stack) {
		if (stack.getItem() instanceof DyeItem && stack.get(DataComponents.DYE) != null && (!this.isDyed() || this.getDyeColor() != stack.get(DataComponents.DYE).getId())) {
			if (!this.isDyed()) {
				this.setDyed(true);
			}
			this.setDyeColor(stack.get(DataComponents.DYE).getId());
			for (int i = 0; i < 8; i++) {
				double d0 = this.getRandom().nextGaussian() * 0.02D;
				double d1 = this.getRandom().nextGaussian() * 0.02D;
				double d2 = this.getRandom().nextGaussian() * 0.02D;
				this.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, stack.getItem()), this.getX() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), this.getY() + (double) (this.getRandom().nextFloat() * this.getBbHeight() * 2.0F) - (double) this.getBbHeight(), this.getZ() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), d0, d1, d2);
			}
			this.playSound(RatsSoundRegistry.ESSENCE_APPLIED.get(), this.getSoundVolume(), this.getVoicePitch());
			stack.shrink(1);
			return true;
		}
		return false;
	}

	public boolean applySpecialDyeIfPossible(ItemStack stack) {
		String name = stack.getHoverName().getString();
		if (!this.getSpecialDye().equals(name) || !this.isDyed()) {
			if (!this.isDyed()) {
				this.setDyed(true);
			}
			this.setDyeColor(100);
			this.setSpecialDye(name);
			for (int i = 0; i < 8; i++) {
				double d0 = this.getRandom().nextGaussian() * 0.02D;
				double d1 = this.getRandom().nextGaussian() * 0.02D;
				double d2 = this.getRandom().nextGaussian() * 0.02D;
				this.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, RatsItemRegistry.RATBOW_ESSENCE.get()), this.getX() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), this.getY() + (double) (this.getRandom().nextFloat() * this.getBbHeight() * 2.0F) - (double) this.getBbHeight(), this.getZ() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), d0, d1, d2);
			}
			this.playSound(RatsSoundRegistry.ESSENCE_APPLIED.get(), this.getSoundVolume(), this.getVoicePitch());
			stack.shrink(1);
			return true;
		}
		return false;
	}

	@Override
	public void setTame(boolean tamed, boolean applyTamingSideEffects) {
		if (tamed) {
			// 26.x: drop chances per slot (above 1: always dropped, unharmed)
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				this.setDropChance(slot, 1.1F);
			}
		}
		super.setTame(tamed, true);
	}

	@Override
	public int getAmbientSoundInterval() {
		return RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_CHRISTMAS.get()) ? 1000 : 200;
	}

	@Override
	public boolean causeFallDamage(double dist, float mult, DamageSource source) {
		if (!(this.level() instanceof ServerLevel server && this.isInvulnerableTo(server, source)) && !this.isPassenger()) {
			return super.causeFallDamage(dist, mult, source);
		}
		return false;
	}

	@Override
	protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
		if (!this.hasFlightUpgrade()) {
			super.checkFallDamage(onGround, state, pos);
		} else {
			// 26.4 counts the distance before this: it would hurt all at once when the upgrade is taken out
			this.resetFallDistance();
		}
	}

	@Override
	public void rideTick() {
		super.rideTick();
		if (this.getVehicle() instanceof Player player) {
			this.updateRiding(player);
		}
	}

	public void updateRiding(Player riding) {
		int i = riding.getPassengers().indexOf(this);
		float radius = (i == 0 ? 0F : 0.4F) + (riding.isFallFlying() ? 1 : 0);
		float angle = (0.01745329251F * riding.yBodyRot + (i == 2 ? -92.5F : i == 1 ? 92.5F : 0));
		double extraX = radius * Mth.sin((float) (Math.PI + angle));
		double extraZ = radius * Mth.cos(angle);
		double extraY = (riding.isCrouching() ? 1.2D : riding.isFallFlying() ? 0.25D : 1.4D);
		this.setYRot(riding.yHeadRot);
		this.yHeadRot = riding.yHeadRot;
		this.yRotO = riding.yHeadRot;
		this.setPos(riding.getX() + extraX, riding.getY() + extraY, riding.getZ() + extraZ);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == 85) {
			this.crafting = true;
		} else if (id == 86) {
			this.crafting = false;
		} else if (id == 127) {
			for (int k = 0; k < 20; ++k) {
				double d2 = this.getRandom().nextGaussian() * 0.02D;
				double d0 = this.getRandom().nextGaussian() * 0.02D;
				double d1 = this.getRandom().nextGaussian() * 0.02D;
				this.level().addParticle(ParticleTypes.POOF, this.getX() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), this.getY() + (double) (this.getRandom().nextFloat() * this.getBbHeight()), this.getZ() + (double) (this.getRandom().nextFloat() * this.getBbWidth() * 2.0F) - (double) this.getBbWidth(), d2, d0, d1);
			}
		} else {
			super.handleEntityEvent(id);
		}
	}

	protected SoundEvent getAmbientSound() {
		if (RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_CHRISTMAS.get())) {
			return RatsSoundRegistry.RAT_SANTA.get();
		}
		if (RatsMod.ICEANDFIRE_LOADED && RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_DRAGON.get())) {
			SoundEvent possibleDragonSound = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.fromNamespaceAndPath("iceandfire", "firedragon_child_idle"));
			if (possibleDragonSound != null) {
				return possibleDragonSound;
			}
		}
		return super.getAmbientSound();
	}

	protected SoundEvent getDeathSound() {
		if (RatsMod.ICEANDFIRE_LOADED && RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_DRAGON.get())) {
			SoundEvent possibleDragonSound = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.fromNamespaceAndPath("iceandfire", "firedragon_child_death"));
			if (possibleDragonSound != null) {
				return possibleDragonSound;
			}
		}
		return super.getDeathSound();
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		if (RatsMod.ICEANDFIRE_LOADED && RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_DRAGON.get())) {
			SoundEvent possibleDragonSound = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.fromNamespaceAndPath("iceandfire", "firedragon_child_hurt"));
			if (possibleDragonSound != null) {
				return possibleDragonSound;
			}
		}
		return super.getHurtSound(source);
	}

	public boolean onHearFlute(Player player, RatCommand ratCommand) {
		if (this.isOwnedBy(player) && !this.isBaby() && !RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_NO_FLUTE.get())) {
			this.setCommand(ratCommand);
			return true;
		}
		return false;
	}

	public boolean canRatPickupItem(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		// the filter upgrades hold up to 27 items; compared by item (the original compared registry name strings
		// parsed from the upgrade's NBT for every item the rat looked at)
		ItemStack blacklist = RatUpgradeUtils.getUpgrade(this, RatsItemRegistry.RAT_UPGRADE_BLACKLIST.get());
		ItemStack filter = blacklist.isEmpty() ? RatUpgradeUtils.getUpgrade(this, RatsItemRegistry.RAT_UPGRADE_WHITELIST.get()) : blacklist;
		if (filter.isEmpty() || !StoredItems.has(filter)) {
			return true;
		}
		boolean listed = false;
		for (ItemStack entry : StoredItems.view(filter, 27)) {
			if (!entry.isEmpty() && entry.is(stack.getItem())) {
				listed = true;
				break;
			}
		}
		return blacklist.isEmpty() == listed;
	}

	// 1.21 has no mob types: the undead upgrade makes healing and harming potions work the other way round, as
	// MobType.UNDEAD did (the aquatic upgrade's MobType.WATER only changed Impaling, now an entity type tag)
	@Override
	public boolean isInvertedHealAndHarm() {
		return this.getInventory() != null && RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_UNDEAD.get());
	}

	@Override
	public boolean isPushable() {
		return !this.isBaby() && super.isPushable();
	}

	@Override
	public boolean isCurrentlyGlowing() {
		if (this.level().isClientSide() && RatsClientEvents.isRatSelectedOnStaff(this)) return true;
		return super.isCurrentlyGlowing();
	}

	public void attemptTeleport(double x, double y, double z) {
		double d0 = this.getX();
		double d1 = this.getY();
		double d2 = this.getZ();
		this.setPos(x, y, z);
		this.level().broadcastEntityEvent(this, (byte) 84);
		boolean flag = false;
		BlockPos blockpos = this.blockPosition();

		if (this.level().isLoaded(blockpos)) {
			boolean flag1 = false;

			while (!flag1 && blockpos.getY() > this.level().getMinY()) {
				BlockPos blockpos1 = blockpos.below();
				BlockState state = this.level().getBlockState(blockpos1);

				if (state.is(BlockTags.BLOCKS_MOTION)) {
					flag1 = true;
				} else {
					this.setPos(this.getX(), this.getY() - 1, this.getZ());
					blockpos = blockpos1;
				}
			}

			if (flag1) {
				this.teleportTo(this.getX(), this.getY(), this.getZ());

				if (this.level().noCollision(this) && !this.level().containsAnyLiquid(this.getBoundingBox())) {
					flag = true;
				}
			}
		}

		if (!flag) {
			this.teleportTo(d0, d1, d2);
		} else {
			this.playSound(RatsSoundRegistry.RAT_TELEPORT.get(), 1, 1);
		}
	}

	public boolean isDirectPathBetweenPoints(Vec3 target) {
		BlockHitResult result = this.level().clip(new ClipContext(this.position(), target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		BlockPos pos = result.getBlockPos();
		BlockPos sidePos = result.getBlockPos().relative(result.getDirection());
		if (!this.level().isEmptyBlock(pos) || !this.level().isEmptyBlock(sidePos)) {
			return true;
		} else {
			return result.getType() == HitResult.Type.MISS;
		}
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_UNDEAD.get()) && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isNoAi() {
		return super.isNoAi() || this.getRespawnCountdown() > 0;
	}

	public boolean holdsItemInHandUpgrade() {
		boolean bool = RatUpgradeUtils.forEachUpgradeBool(this, stack -> stack instanceof HoldsItemUpgrade upgrade && !upgrade.isFakeHandRender(), false);

		return !this.isInWheel() && bool;
	}

	@Override
	public boolean shouldPlayIdleAnimations() {
		boolean bool = RatUpgradeUtils.forEachUpgradeBool(this, (stack) -> stack.playIdleAnimation(this), true);
		return super.shouldPlayIdleAnimations() && !this.isInTube() && !this.isInWheel() && this.cookingProgress <= 0 && bool;
	}

	public boolean hasAnyUpgrades() {
		for (EquipmentSlot slot : RatUpgradeUtils.UPGRADE_SLOTS) {
			if (!this.getItemBySlot(slot).isEmpty()) {
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean canDigThroughBlocks() {
		return false;
	}

	public void onUpgradeChanged() {
		this.setupDynamicAI();

		Entity vehicle = this.getVehicle();
		if (!this.level().isClientSide() && vehicle instanceof RatMount mount) {
			if (!RatUpgradeUtils.hasUpgrade(this, mount.getUpgradeItem())) {
				this.level().broadcastEntityEvent(this, (byte) 127);
				this.stopRiding();
				vehicle.discard();
			}
		}

		if (!this.attributeChanges.isEmpty()) {
			this.getAttributes().removeAttributeModifiers(this.attributeChanges);
			this.attributeChanges.clear();
		}

		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof StatBoostingUpgrade, (stack, slot) ->
				((StatBoostingUpgrade) stack.getItem()).getAttributeBoosts().forEach((attribute, aDouble) -> this.tryIncreaseStat(stack.getHoverName().getString(), attribute, aDouble)));

		if (this.getHeldRF() > this.getRFTransferRate()) {
			this.setHeldRF(this.getRFTransferRate());
		}
		this.heal(this.getMaxHealth());
		this.setFlying(this.isFlying() && this.hasFlightUpgrade());
		this.setNoGravity(RatUpgradeUtils.hasUpgrade(this, RatlantisItemRegistry.RAT_UPGRADE_ETHEREAL.get()) || this.isFlying());
	}

	public void tryIncreaseStat(String itemName, Holder<Attribute> stat, double value) {
		// 1.21: modifiers have ids; one per boost of this rat (two equal upgrades in a combined upgrade both count)
		AttributeModifier modifier = new AttributeModifier(Identifier.fromNamespaceAndPath(RatsMod.MODID, "upgrade_boost_" + this.attributeChanges.size()), value, AttributeModifier.Operation.ADD_VALUE);
		Objects.requireNonNull(this.getAttribute(stat)).addTransientModifier(modifier);
		this.attributeChanges.put(stat, modifier);
	}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		if (this.getRespawnCountdown() > 0) {
			return true;
		}
		AtomicBoolean upgradePrevented = new AtomicBoolean(false);
		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof DamageImmunityUpgrade, (stack, slot) -> {
			if (((DamageImmunityUpgrade) stack.getItem()).isImmuneToDamageSource(this, source)) {
				upgradePrevented.set(true);
			}
		});

		if (RatUpgradeUtils.hasUpgrade(this, RatsItemRegistry.RAT_UPGRADE_CREATIVE.get())) {
			return source.getEntity() == null || source.getEntity() instanceof LivingEntity living && !this.isOwnedBy(living);
		}
		return upgradePrevented.get() || super.isInvulnerableTo(level, source);
	}

	@Override
	public boolean isInvulnerable() {
		return super.isInvulnerable() || this.getRespawnCountdown() > 0;
	}

	@Override
	public void setRecordPlayingNearby(BlockPos pos, boolean partying) {
		int moves = this.getRandom().nextInt(4);
		if (!this.isDancing() && partying) {
			this.setDanceMoves(moves);
		}
		this.setDancing(partying);
		this.jukeboxPos = pos;
		if (this.level().isClientSide()) {
			RatsNetworkHandler.toServer(new SetDancingRatPacket(this.getId(), partying, pos.asLong(), moves));
		}
	}

	public boolean shouldDepositItem(ItemStack item) {
		return RatUpgradeUtils.forEachUpgradeBool(this, (stack) -> stack.shouldDepositItem(this, item), true);
	}

	public boolean shouldCollectItem(ItemStack item) {
		return RatUpgradeUtils.forEachUpgradeBool(this, (stack) -> stack.shouldCollectItem(this, item), true);
	}

	public int getRFTransferRate() {
		AtomicInteger energy = new AtomicInteger();
		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof EnergyRatUpgradeItem, (stack, slot) ->
				energy.set(((EnergyRatUpgradeItem) stack.getItem()).getRFTransferRate()));

		return energy.get();
	}

	public int getMBTransferRate() {
		AtomicInteger fluid = new AtomicInteger();
		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof BucketRatUpgradeItem, (stack, slot) ->
				fluid.set(((BucketRatUpgradeItem) stack.getItem()).getMbTransferRate()));

		return fluid.get();
	}

	@Override
	protected boolean considersEntityAsAlly(Entity entity) {
		LivingEntity livingentity = this.getOwner();
		if (entity == livingentity) {
			return true;
		} else if (entity instanceof RatMountBase mount) {
			return mount.getRat() != null && this.isAlliedTo(mount.getRat());
		} else if (livingentity != null && entity instanceof TamableAnimal animal) {
			return animal.isOwnedBy(livingentity);
		} else {
			return livingentity != null ? livingentity.isAlliedTo(entity) : super.considersEntityAsAlly(entity);
		}
	}

	@Nullable
	public EntityType<?> getMountEntityType() {
		AtomicReference<EntityType<?>> type = new AtomicReference<>(null);
		RatUpgradeUtils.forEachUpgrade(this, item -> item instanceof MountRatUpgradeItem, (stack, slot) -> type.set(((MountRatUpgradeItem<?>) stack.getItem()).getEntityType()));
		return type.get();
	}

	public double getRatDistanceCenterSq(double x, double y, double z) {
		double d0 = this.getX() - x - 0.5D;
		double d1 = this.getY() - y - 0.5D;
		double d2 = this.getZ() - z - 0.5D;
		if (this.getVehicle() != null && getMountEntityType() != null && this.getVehicle().getType() == getMountEntityType()) {
			d0 = this.getVehicle().getX() - x - 0.5D;
			d1 = this.getVehicle().getY() - y - 0.5D;
			d2 = this.getVehicle().getZ() - z - 0.5D;
		}
		return d0 * d0 + d1 * d1 + d2 * d2;
	}

	public double getRatDistanceSq(double x, double y, double z) {
		double d0 = this.getX() - x;
		double d1 = this.getY() - y;
		double d2 = this.getZ() - z;
		if (this.getVehicle() != null && this.getMountEntityType() != null && this.getVehicle().getType() == this.getMountEntityType()) {
			d0 = this.getVehicle().getX() - x;
			d1 = this.getVehicle().getY() - y;
			d2 = this.getVehicle().getZ() - z;
		}
		return d0 * d0 + d1 * d1 + d2 * d2;
	}

	@Override
	public double distanceToSqr(Vec3 vec) {
		double d0 = this.getX() - vec.x();
		double d1 = this.getY() - vec.y();
		double d2 = this.getZ() - vec.z();
		if (this.getVehicle() != null && this.getMountEntityType() != null && this.getVehicle().getType() == this.getMountEntityType()) {
			d0 = this.getVehicle().getX() - vec.x();
			d1 = this.getVehicle().getY() - vec.y();
			d2 = this.getVehicle().getZ() - vec.z();
		}
		return d0 * d0 + d1 * d1 + d2 * d2;
	}


	public boolean isRidingSpecialMount() {
		boolean ret = false;
		if (this.getVehicle() != null && this.getMountEntityType() != null) {
			ret = this.getVehicle().getType().equals(this.getMountEntityType());
		}
		return ret;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return !this.isRidingSpecialMount() || !RatUtils.isRidingOrBeingRiddenBy(this, target);
	}

	public double getRatHarvestDistance(double expansion) {
		return (3.5F + expansion) * this.getRatDistanceModifier();
	}

	public double getRatDistanceModifier() {
		if (this.isRidingSpecialMount()) {
			Entity entity = this.getVehicle();
			if (entity != null) {
				if (entity instanceof RatBiplaneMount) {
					return 3.95D;
				}
				return 1.5D;
			}

		}
		return 1.0D;
	}

	public boolean hasFlightUpgrade() {
		return RatUpgradeUtils.forEachUpgradeBool(this, (stack) -> stack.canFly(this), false);
	}
}
