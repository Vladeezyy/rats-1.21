package com.github.alexthe666.rats.server.entity.projectile;

import dev.vladeezyy.rats.platform.Platform;
import net.minecraft.server.level.ServerLevel;
import com.github.alexthe666.rats.server.misc.ItemNbt;
import com.github.alexthe666.rats.registry.RatsEntityRegistry;
import com.github.alexthe666.rats.registry.RatsItemRegistry;
import com.github.alexthe666.rats.server.entity.rat.RatCommand;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.google.common.collect.Lists;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class RatArrow extends AbstractArrow {

	public RatArrow(EntityType<? extends AbstractArrow> type, Level level) {
		super(type, level);
	}

	// 1.21: the bow's Power, Punch and Piercing act through the weapon the arrow remembers
	public RatArrow(EntityType<? extends AbstractArrow> type, Level level, LivingEntity shooter, ItemStack stack, @Nullable ItemStack weapon) {
		super(type, shooter, level, stack.copyWithCount(1), weapon);
	}

	@Override
	protected ItemStack getPickupItem() {
		return new ItemStack(Items.ARROW);
	}

	private void spawnRat(@Nullable Entity entity, BlockPos pos) {
		if (this.pickup == Pickup.ALLOWED) {
			TamedRat rat = new TamedRat(RatsEntityRegistry.TAMED_RAT.get(), this.level());
			CompoundTag ratTag = new CompoundTag();
			// vanilla saves this stack with the arrow (the original's own field was not saved: an arrow in flight lost its rat)
			ItemStack stack = this.getPickupItemStackOrigin();
			if (ItemNbt.hasTag(stack) && !ItemNbt.view(stack).getCompound("Rat").isEmpty()) {
				ratTag = ItemNbt.view(stack).getCompound("Rat");
			}
			rat.readAdditionalSaveData(ratTag);
			if (!ratTag.getString("CustomName").isEmpty()) {
				rat.setCustomName(Component.Serializer.fromJson(ratTag.getString("CustomName"), this.registryAccess()));
			}
			if (ratTag.isEmpty()) {
				Platform.INSTANCE.finalizeMobSpawn(rat, (ServerLevelAccessor) this.level(), this.level().getCurrentDifficultyAt(rat.blockPosition()), MobSpawnType.EVENT, null);
				if (this.getOwner() instanceof Player player) {
					rat.tame(player);
				}
			}
			rat.setCommand(RatCommand.WANDER);
			rat.setPos(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
			if (!this.level().isClientSide()) {
				this.level().addFreshEntity(rat);
			}
			if (entity instanceof LivingEntity living && !rat.isAlliedTo(entity)) {
				rat.setTarget(living);
			}
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		Entity entity = result.getEntity();
		float f = (float) this.getDeltaMovement().length();
		double damage = this.getBaseDamage();
		// 1.21: Power is an enchantment effect of the bow, read from the weapon on hit (as vanilla arrows do)
		if (this.getWeaponItem() != null && this.level() instanceof ServerLevel serverLevel) {
			Entity owner = this.getOwner();
			damage = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), entity, this.damageSources().arrow(this, owner != null ? owner : this), (float) damage);
		}
		int i = Mth.ceil(Mth.clamp((double) f * damage, 0, Integer.MAX_VALUE));
		if (this.getPierceLevel() > 0) {
			if (this.piercingIgnoreEntityIds == null) {
				this.piercingIgnoreEntityIds = new IntOpenHashSet(5);
			}

			if (this.piercedAndKilledEntities == null) {
				this.piercedAndKilledEntities = Lists.newArrayListWithCapacity(5);
			}

			if (this.piercingIgnoreEntityIds.size() >= this.getPierceLevel() + 1) {
				this.discard();
				return;
			}

			this.piercingIgnoreEntityIds.add(entity.getId());
		}

		if (this.isCritArrow()) {
			long j = this.random.nextInt(i / 2 + 2);
			i = (int) Math.min(j + (long) i, 2147483647L);
		}

		Entity entity1 = this.getOwner();
		DamageSource damagesource;
		if (entity1 == null) {
			damagesource = this.damageSources().arrow(this, this);
		} else {
			damagesource = this.damageSources().arrow(this, entity1);
			if (entity1 instanceof LivingEntity) {
				((LivingEntity) entity1).setLastHurtMob(entity);
			}
		}

		boolean flag = entity.getType() == EntityType.ENDERMAN;
		int k = entity.getRemainingFireTicks();
		if (this.isOnFire() && !flag) {
			entity.igniteForSeconds(5);
		}

		if (entity.hurt(damagesource, (float) i)) {
			if (flag) {
				return;
			}

			if (!this.level().isClientSide()) {
				this.spawnRat(entity, entity.blockPosition());
			}

			if (entity instanceof LivingEntity livingentity) {
				if (!this.level().isClientSide() && this.getPierceLevel() <= 0) {
					livingentity.setArrowCount(livingentity.getArrowCount() + 1);
				}

				// 1.21: Punch is an enchantment effect of the bow that fired the arrow
				this.doKnockback(livingentity, damagesource);

				if (this.level() instanceof ServerLevel serverLevel) {
					EnchantmentHelper.doPostAttackEffects(serverLevel, livingentity, damagesource);
				}

				this.doPostHurtEffects(livingentity);
				if (livingentity != entity1 && livingentity instanceof Player && entity1 instanceof ServerPlayer player && !this.isSilent()) {
					player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.ARROW_HIT_PLAYER, 0.0F));
				}

				if (!entity.isAlive() && this.piercedAndKilledEntities != null) {
					this.piercedAndKilledEntities.add(livingentity);
				}

				if (!this.level().isClientSide && entity1 instanceof ServerPlayer serverplayer) {
					if (this.piercedAndKilledEntities != null && this.shotFromCrossbow()) {
						CriteriaTriggers.KILLED_BY_CROSSBOW.trigger(serverplayer, this.piercedAndKilledEntities);
					} else if (!entity.isAlive() && this.shotFromCrossbow()) {
						CriteriaTriggers.KILLED_BY_CROSSBOW.trigger(serverplayer, List.of(entity));
					}
				}
			}

			this.playSound(this.getHitGroundSoundEvent(), 1.0F, 1.2F / (this.random.nextFloat() * 0.2F + 0.9F));
			if (this.getPierceLevel() <= 0) {
				this.discard();
			}
		} else {
			entity.setRemainingFireTicks(k);
			this.setDeltaMovement(this.getDeltaMovement().scale(-0.1D));
			this.setYRot(this.getYRot() + 180.0F);
			this.yRotO += 180.0F;
			if (!this.level().isClientSide() && this.getDeltaMovement().lengthSqr() < 1.0E-7D) {
				if (this.pickup == AbstractArrow.Pickup.ALLOWED) {
					this.spawnAtLocation(this.getPickupItem(), 0.1F);
				}

				this.discard();
			}
		}

	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		if (this.inGround) {
			if (!this.level().isClientSide()) {
				this.spawnRat(null, result.getBlockPos().relative(result.getDirection()));
				this.spawnAtLocation(this.getPickupItem(), 0.0F);
			}
			this.discard();
		}
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}
}
