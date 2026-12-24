package com.github.alexthe666.rats.server.misc;

import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;
import java.util.List;
import com.github.alexthe666.rats.server.misc.StoredItems;
import com.github.alexthe666.rats.server.misc.ItemNbt;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.github.alexthe666.rats.server.items.upgrades.BaseRatUpgradeItem;
import com.github.alexthe666.rats.server.items.upgrades.interfaces.CombinedUpgrade;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

public class RatUpgradeUtils {

	public static final EquipmentSlot[] UPGRADE_SLOTS = new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** The upgrades inside one combined upgrade: valid while the stack has the same (immutable) contents */
	public record Contents(ItemContainerContents source, NonNullList<ItemStack> upgrades) {
	}

	/**
	 * The upgrades inside the combined upgrade a rat wears. A rat asks for its upgrades dozens of times a tick, and each
	 * time all 27 stored stacks were copied: they are kept until the item's contents change
	 */
	private static List<ItemStack> contents(TamedRat rat, EquipmentSlot slot, ItemStack stack, CombinedUpgrade combined) {
		ItemContainerContents source = stack.get(DataComponents.CONTAINER);
		int index = slot.getIndex() - EquipmentSlot.FEET.getIndex();
		Contents known = rat.combinedUpgrades[index];
		if (source == null || known == null || known.source() != source) {
			NonNullList<ItemStack> upgrades = NonNullList.create();
			if (StoredItems.has(stack)) {
				for (ItemStack upgrade : StoredItems.view(stack, combined.getUpgradeSlots())) {
					if (!upgrade.isEmpty()) {
						upgrades.add(upgrade);
					}
				}
			}
			known = new Contents(stack.get(DataComponents.CONTAINER), upgrades);
			rat.combinedUpgrades[index] = known;
		}
		return known.upgrades();
	}

	public static ItemStack getUpgrade(TamedRat rat, Item item) {

		for (EquipmentSlot slot : UPGRADE_SLOTS) {
			ItemStack stack = rat.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				if (stack.getItem() == item) {
					return stack;
				}
				if (stack.getItem() instanceof CombinedUpgrade combined) {
					for (ItemStack selectedUpgrade : contents(rat, slot, stack, combined)) {
						if (selectedUpgrade.getItem() == item) {
							return selectedUpgrade;
						}
					}
				}
			}
		}
		return ItemStack.EMPTY;
	}

	public static boolean hasUpgrade(TamedRat rat, Item item) {
		if (rat.hasAnyUpgrades()) {
			return getUpgrade(rat, item) != ItemStack.EMPTY;
		} else {
			return false;
		}
	}

	public static void forEachUpgrade(TamedRat rat, Predicate<Item> upgrade, BiConsumer<ItemStack, EquipmentSlot> function) {
		for (EquipmentSlot slot : UPGRADE_SLOTS) {
			ItemStack stack = rat.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				if (upgrade.test(stack.getItem())) {
					function.accept(stack, slot);
				}
				if (stack.getItem() instanceof CombinedUpgrade combined) {
					for (ItemStack selectedUpgrade : contents(rat, slot, stack, combined)) {
						if (upgrade.test(selectedUpgrade.getItem())) {
							function.accept(selectedUpgrade, slot);
						}
					}
				}
			}
		}
	}

	public static boolean forEachUpgradeBool(TamedRat rat, Function<BaseRatUpgradeItem, Boolean> function, boolean def) {
		for (EquipmentSlot slot : UPGRADE_SLOTS) {
			ItemStack stack = rat.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				if (stack.getItem() instanceof CombinedUpgrade combined) {
					for (ItemStack selectedUpgrade : contents(rat, slot, stack, combined)) {
						if (selectedUpgrade.getItem() instanceof BaseRatUpgradeItem upgrade && function.apply(upgrade) != def) {
							return function.apply(upgrade);
						}
					}
				} else if (stack.getItem() instanceof BaseRatUpgradeItem upgrade && function.apply(upgrade) != def) {
					return function.apply(upgrade);
				}
			}
		}
		return def;
	}
}
