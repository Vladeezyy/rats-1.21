package com.github.alexthe666.rats.server.items.upgrades;

import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import com.github.alexthe666.rats.registry.RatsRecipeRegistry;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.github.alexthe666.rats.server.items.upgrades.interfaces.TickRatUpgrade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;

import java.util.Optional;

public class ChefRatUpgradeItem extends BaseRatUpgradeItem implements TickRatUpgrade {
	public ChefRatUpgradeItem(Properties properties) {
		super(properties, 2, 2);
	}

	@Override
	public boolean isRatHoldingFood(TamedRat rat) {
		return false;
	}

	@Override
	public boolean shouldDepositItem(TamedRat rat, ItemStack stack) {
		return rat.heldResult(this, stack.copyWithCount(1), one -> this.getCookingResultFor(rat, one)).isEmpty();
	}

	@Override
	public void tick(TamedRat rat) {
		if (!rat.getMainHandItem().isEmpty()) {
			this.tryCooking(rat);
			this.createFinishedParticles(rat, ParticleTypes.SMOKE, 3, ParticleTypes.FLAME, 0.125F);
		}
	}

	private void tryCooking(TamedRat rat) {
		ItemStack heldItem = rat.getMainHandItem();
		ItemStack burntItem = rat.heldResult(this, heldItem.copyWithCount(1), one -> this.getCookingResultFor(rat, one));
		if (burntItem.isEmpty()) {
			rat.cookingProgress = 0;
		} else {
			rat.cookingProgress++;
			if (rat.cookingProgress == 100) {
				// the result only on the server: the client used to run this too and showed its own result in the
				// rat's paws while the server still had the input (its progress only drives the particles)
				if (!rat.level().isClientSide()) {
					heldItem.shrink(1);
					if (heldItem.isEmpty()) {
						rat.setItemInHand(InteractionHand.MAIN_HAND, burntItem);
					} else {
						if (!rat.tryDepositItemInContainers(burntItem)) {
							if (!rat.level().isClientSide()) {
								rat.spawnAtLocation((net.minecraft.server.level.ServerLevel) rat.level(), burntItem, 0.25F);
							}
						}
					}
				}
				rat.cookingProgress = 0;
			}
		}
	}

	private ItemStack getCookingResultFor(TamedRat rat, ItemStack stack) {
		ItemStack specialChefRecipe = rat.getResultForRecipe(RatsRecipeRegistry.CHEF.get(), stack);
		if (!specialChefRecipe.isEmpty()) {
			return specialChefRecipe.copy();
		}

		SingleRecipeInput input = new SingleRecipeInput(stack);
		Optional<SmeltingRecipe> optional = rat.level() instanceof net.minecraft.server.level.ServerLevel server ? server.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, server).map(RecipeHolder::value) : Optional.empty();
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
}
