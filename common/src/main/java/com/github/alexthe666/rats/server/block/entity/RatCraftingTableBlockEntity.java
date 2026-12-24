package com.github.alexthe666.rats.server.block.entity;

import dev.vladeezyy.rats.platform.transfer.ItemHandler;
import net.minecraft.core.HolderLookup;
import com.github.alexthe666.rats.registry.RatsBlockEntityRegistry;
import com.github.alexthe666.rats.registry.RatsItemRegistry;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.github.alexthe666.rats.server.inventory.RatCraftingTableMenu;
import com.github.alexthe666.rats.server.inventory.container.CraftingContainerWrapper;
import com.github.alexthe666.rats.server.inventory.container.TableItemHandlers;
import com.github.alexthe666.rats.server.misc.RatUpgradeUtils;
import com.github.alexthe666.rats.server.misc.RatsLangConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import dev.vladeezyy.rats.platform.transfer.ModifiableItemHandler;
import dev.vladeezyy.rats.platform.transfer.ItemHandlers;
import dev.vladeezyy.rats.platform.transfer.CombinedInvWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;

@SuppressWarnings({"OptionalUsedAsFieldOrParameterType", "unchecked", "unused"})
public class RatCraftingTableBlockEntity extends BlockEntity implements MenuProvider, RecipeCraftingHolder, Clearable {

	private static final Component DEFAULT_NAME = Component.translatable(RatsLangConstants.RAT_CRAFTING_TABLE);
	private Component customName;
	public int prevCookTime;
	private boolean hasRat;
	public boolean hasValidRecipe;
	private int cookTime;
	protected final StackedContents itemHelper = new StackedContents();
	protected Optional<RecipeHolder<CraftingRecipe>> guideRecipe = Optional.empty();
	protected Optional<RecipeHolder<CraftingRecipe>> recipeUsed = Optional.empty();
	protected List<RecipeHolder<CraftingRecipe>> possibleRecipes = List.of();
	public int totalCookTime = 200;
	private int selectedRecipeIndex = 0;
	private final ContainerData dataAccess = new ContainerData() {
		public int get(int index) {
			return switch (index) {
				case 0 -> RatCraftingTableBlockEntity.this.cookTime;
				case 1 -> RatCraftingTableBlockEntity.this.totalCookTime;
				default -> 0;
			};
		}

		public void set(int index, int value) {
			switch (index) {
				case 0 -> RatCraftingTableBlockEntity.this.cookTime = value;
				case 1 -> RatCraftingTableBlockEntity.this.totalCookTime = value;
			}

		}

		public int getCount() {
			return 2;
		}
	};

	public final Optional<ModifiableItemHandler> bufferHandler = Optional.of(new TableItemHandlers.BufferHandler(this));
	public final Optional<ModifiableItemHandler> matrixHandler = Optional.of(new TableItemHandlers.MatrixHandler(this));
	public final Optional<ModifiableItemHandler> resultHandler = Optional.of(new TableItemHandlers.ResultHandler(this));

	protected final Optional<ModifiableItemHandler> combinedHandler = Optional.of(new CombinedInvWrapper(this.matrixHandler.get(), this.bufferHandler.get()));
	public final Optional<CraftingContainer> matrixWrapper = Optional.of(new CraftingContainerWrapper(this.matrixHandler.get()));

	public RatCraftingTableBlockEntity(BlockPos pos, BlockState state) {
		super(RatsBlockEntityRegistry.RAT_CRAFTING_TABLE.get(), pos, state);
	}

	public static void tick(Level level, BlockPos pos, BlockState state, RatCraftingTableBlockEntity te) {
		te.hasRat = false;
		te.totalCookTime = 200;

		for (TamedRat rat : level.getEntitiesOfClass(TamedRat.class, new AABB(pos.getX(), (double) pos.getY() + 1, pos.getZ(), (double) pos.getX() + 1, (double) pos.getY() + 2, (double) pos.getZ() + 1))) {
			if (RatUpgradeUtils.hasUpgrade(rat, RatsItemRegistry.RAT_UPGRADE_CRAFTING.get())) {
				te.hasRat = true;
				if (RatUpgradeUtils.hasUpgrade(rat, RatsItemRegistry.RAT_UPGRADE_SPEED.get())) {
					te.totalCookTime = 100;
				}
			}
		}

		if (!level.isClientSide()) {
			te.prevCookTime = te.cookTime;

			if (te.getRecipeUsed() != null && te.hasRat && te.cookTime < te.totalCookTime) {
				te.cookTime++;
			} else {
				te.cookTime = Mth.clamp(te.cookTime - 2, 0, te.totalCookTime);
			}
			// only with a recipe and a rat: progress past the half with a faster rat and no ingredients wiped the result slot
			if (te.cookTime >= te.totalCookTime && te.getRecipeUsed() != null && te.hasRat) {
				te.cookTime = 0;
				ItemStack addStack = te.recipeUsed.map(r -> r.value().assemble(te.craftingInput(), level.registryAccess())).orElse(ItemStack.EMPTY);
				te.resultHandler.ifPresent(h -> h.setStackInSlot(0, addStack.copyWithCount(addStack.getCount() + h.getStackInSlot(0).getCount())));
				te.consumeIngredients(null);
				te.updateRecipe();
			}
		}
	}

	public boolean hasRat() {
		return this.hasRat;
	}

	public int getCookTime() {
		return this.cookTime;
	}

	public void updateHelper() {
		this.bufferHandler.ifPresent(handler -> ((TableItemHandlers.BufferHandler) handler).fillStackedContents(this.itemHelper));
		this.checkIfRecipeIsValid(this.recipeUsed, this.itemHelper);
	}

	private List<ItemStack> matchedGrid = List.of();
	private Object matchedWith;

	/**
	 * The recipes of the grid. The buffer and the result change many times per craft, the grid does not: all crafting
	 * recipes are only tried again for another grid (or after a reload; always on the client, which keeps its manager)
	 */
	private List<RecipeHolder<CraftingRecipe>> matchingRecipes(Level level) {
		List<ItemStack> grid = new java.util.ArrayList<>(9);
		for (int i = 0; i < 9; i++) {
			grid.add(this.matrixHandler.get().getStackInSlot(i));
		}
		boolean known = !level.isClientSide() && this.matchedWith == level.getRecipeManager();
		for (int i = 0; known && i < 9; i++) {
			known = ItemStack.matches(grid.get(i), this.matchedGrid.get(i));
		}
		if (known) {
			return this.possibleRecipes;
		}
		this.matchedGrid = grid.stream().map(ItemStack::copy).toList();
		this.matchedWith = level.getRecipeManager();
		return grid.stream().allMatch(ItemStack::isEmpty) ? List.of() : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, this.craftingInput(), level);
	}

	public void updateRecipe() {
		AtomicBoolean flag = new AtomicBoolean(true);
		if (this.getLevel() != null) {
			this.matrixWrapper.ifPresent(w -> {
				this.possibleRecipes = this.matchingRecipes(this.getLevel());
				if (this.possibleRecipes.isEmpty()) {
					flag.set(false);
				} else {
					this.selectedRecipeIndex = Mth.clamp(this.selectedRecipeIndex, 0, this.possibleRecipes.size() - 1);
					this.guideRecipe = Optional.of(this.possibleRecipes.get(this.selectedRecipeIndex));
					if (!this.checkIfResultFits(this.getLevel(), this.guideRecipe)) {
						flag.set(false);
					}
					this.recipeUsed = Optional.of(this.possibleRecipes.get(this.selectedRecipeIndex))
							.filter(r -> this.setRecipeUsed(this.getLevel(), null, r)); // Set new recipe or null if missing/can't craft
				}
			});
			if (flag.get()) {
				this.checkIfRecipeIsValid(this.recipeUsed, this.itemHelper);
				if (!this.hasValidRecipe)
					this.setRecipeUsed(null);
			} else {
				this.guideRecipe = Optional.empty();
				this.setRecipeUsed(null);
			}
		}
	}

	private boolean checkIfResultFits(Level level, Optional<RecipeHolder<CraftingRecipe>> recipe) {
		if (recipe.isPresent() && this.resultHandler.isPresent()) {
			ItemStack checkStack = this.resultHandler.get().getStackInSlot(0);
			ItemStack resultStack = recipe.get().value().getResultItem(level.registryAccess());
			return (ItemStack.isSameItemSameComponents(checkStack, resultStack) && checkStack.getCount() + resultStack.getCount() <= checkStack.getMaxStackSize()) || checkStack.isEmpty();
		}
		return false;
	}

	private void checkIfRecipeIsValid(Optional<RecipeHolder<CraftingRecipe>> recipe, StackedContents helper) {
		this.hasValidRecipe = recipe.isPresent() && helper.getBiggestCraftableStack(recipe.get(), null) > 0;
	}

	@Override
	public void clearContent() {
		this.combinedHandler.ifPresent(h -> {
			for (int i = 0; i < h.getSlots(); i++) {
				h.setStackInSlot(i, ItemStack.EMPTY);
			}
		});
		this.updateRecipe();
	}

	public void incrementSelectedRecipe(boolean negative) {
		if (negative) {
			this.selectedRecipeIndex--;
		} else {
			this.selectedRecipeIndex++;
		}
		this.updateRecipe();
	}

	@Override
	@SuppressWarnings("unchecked")
	public void setRecipeUsed(@Nullable RecipeHolder<?> recipe) {
		this.recipeUsed = Optional.ofNullable((RecipeHolder<CraftingRecipe>) recipe);
	}

	@Override
	public boolean setRecipeUsed(Level level, @Nullable ServerPlayer player, RecipeHolder<?> recipe) {
		return !level.getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING) || recipe.value().isSpecial();
	}

	@Nullable
	@Override
	public RecipeHolder<?> getRecipeUsed() {
		return this.recipeUsed.orElse(null);
	}

	/** The 3x3 grid as a 1.21 recipe input */
	public CraftingInput craftingInput() {
		ModifiableItemHandler matrix = this.matrixHandler.get();
		java.util.List<ItemStack> items = new java.util.ArrayList<>(9);
		for (int i = 0; i < 9; i++) {
			items.add(matrix.getStackInSlot(i));
		}
		return CraftingInput.of(3, 3, items);
	}

	public Optional<RecipeHolder<CraftingRecipe>> getGuideRecipe() {
		return this.guideRecipe;
	}

	public List<RecipeHolder<CraftingRecipe>> getPossibleRecipes() {
		return this.possibleRecipes;
	}

	// NeoForge's onLoad: once the table is in a level (vanilla calls setLevel then, on both loaders)
	@Override
	public void setLevel(net.minecraft.world.level.Level level) {
		super.setLevel(level);
		this.updateRecipe();
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.@NotNull Provider registries) {
		super.loadAdditional(tag, registries);
		this.bufferHandler.ifPresent(handler -> ((dev.vladeezyy.rats.platform.transfer.ItemStackHandler) handler).deserializeNBT(registries, tag.getCompound("Buffer")));
		this.matrixHandler.ifPresent(handler -> ((dev.vladeezyy.rats.platform.transfer.ItemStackHandler) handler).deserializeNBT(registries, tag.getCompound("Matrix")));
		this.resultHandler.ifPresent(handler -> ((dev.vladeezyy.rats.platform.transfer.ItemStackHandler) handler).deserializeNBT(registries, tag.getCompound("Result")));
		if (tag.contains("CustomName", 8)) {
			this.customName = Component.Serializer.fromJson(tag.getString("CustomName"), registries);
		}
		this.cookTime = tag.getInt("CookTime");
		this.selectedRecipeIndex = tag.getInt("SelectedRecipe");
	}

	@Override
	public void saveAdditional(CompoundTag tag, HolderLookup.@NotNull Provider registries) {
		super.saveAdditional(tag, registries);
		this.bufferHandler.ifPresent(h -> tag.put("Buffer", ((dev.vladeezyy.rats.platform.transfer.ItemStackHandler) h).serializeNBT(registries)));
		this.matrixHandler.ifPresent(h -> tag.put("Matrix", ((dev.vladeezyy.rats.platform.transfer.ItemStackHandler) h).serializeNBT(registries)));
		this.resultHandler.ifPresent(h -> tag.put("Result", ((dev.vladeezyy.rats.platform.transfer.ItemStackHandler) h).serializeNBT(registries)));
		if (this.hasCustomName()) {
			tag.putString("CustomName", Component.Serializer.toJson(this.customName, registries));
		}
		tag.putInt("CookTime", this.cookTime);
		tag.putInt("SelectedRecipe", this.selectedRecipeIndex);
	}

	@Nonnull
	@Override
	public Component getDisplayName() {
		return this.hasCustomName() ? this.customName : DEFAULT_NAME;
	}

	public boolean hasCustomName() {
		return this.customName != null;
	}

	public void setCustomName(@Nullable Component name) {
		this.customName = name;
	}

	@Nullable
	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new RatCraftingTableMenu(id, inventory, this, this.dataAccess);
	}


	/**
	 * Hoppers: the result below, the buffer on the other sides (registered as the block's item handler capability).
	 * #855: below, also the buffer's items that no ingredient of the recipe takes (the buckets of a cake go back into the
	 * buffer, and nothing could take them out)
	 */
	public ItemHandler getItemHandler(@Nullable Direction side) {
		return side == Direction.DOWN ? this.outputHandler : this.bufferHandler.get();
	}

	private boolean isIngredient(ItemStack stack) {
		return this.recipeUsed.map(r -> r.value().getIngredients().stream().anyMatch(i -> !i.isEmpty() && i.test(stack))).orElse(false);
	}

	private final ItemHandler outputHandler = new ItemHandler() {
		@Override
		public int getSlots() {
			return 10;
		}

		@Override
		public ItemStack getStackInSlot(int slot) {
			return slot == 0 ? RatCraftingTableBlockEntity.this.resultHandler.get().getStackInSlot(0) : RatCraftingTableBlockEntity.this.bufferHandler.get().getStackInSlot(slot - 1);
		}

		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
			return stack;
		}

		@Override
		public ItemStack extractItem(int slot, int amount, boolean simulate) {
			if (slot == 0) return RatCraftingTableBlockEntity.this.resultHandler.get().extractItem(0, amount, simulate);
			ItemStack stack = RatCraftingTableBlockEntity.this.bufferHandler.get().getStackInSlot(slot - 1);
			if (stack.isEmpty() || RatCraftingTableBlockEntity.this.isIngredient(stack)) return ItemStack.EMPTY;
			return RatCraftingTableBlockEntity.this.bufferHandler.get().extractItem(slot - 1, amount, simulate);
		}

		@Override
		public int getSlotLimit(int slot) {
			return 64;
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return false;
		}
	};

	public void consumeIngredients(@Nullable Player player) {
		this.recipeUsed.ifPresent(recipe -> {
			NonNullList<ItemStack> remainingStacks = recipe.value().getRemainingItems(this.craftingInput());

			if (this.hasValidRecipe) {
				this.bufferHandler.ifPresent(h ->
						recipe.value().getIngredients().forEach(i -> {
							for (int j = 0; j < h.getSlots(); j++) {
								if (i.test(h.getStackInSlot(j))) {
									h.extractItem(j, 1, false);
									break;
								}
							}
						}));
			}

			// Handle container items
			IntStream.range(0, remainingStacks.size())
					.mapToObj(i -> {
						ItemStack stack = remainingStacks.get(i);
						return this.hasValidRecipe ? stack : this.matrixHandler.map(h -> h.insertItem(i, stack, false)).orElse(stack);
					}) // Insert back the corresponding matrix slot if crafted from there
					.filter(stack -> !stack.isEmpty())
					.map(stack -> this.bufferHandler.map(h ->
							ItemHandlers.insertItemStacked(h, stack, false)).orElse(stack))
					.filter(stack -> !stack.isEmpty())
					.forEach(stack -> {
						if (player != null) {
							ItemHandlers.giveItemToPlayer(player, stack);
						} else {
							this.outputStack(stack);
						}
					});
		});
	}

	private void outputStack(ItemStack stack) {
		ItemStack newStack = this.bufferHandler
				.map(h -> ItemHandlers.insertItemStacked(h, stack, false))
				.orElse(stack);

		if (!newStack.isEmpty() && this.getLevel() != null) {
			ItemEntity item = new ItemEntity(this.getLevel(), this.getBlockPos().getX() + 0.5F, this.getBlockPos().getY() + 1.0D, this.getBlockPos().getZ() + 0.5F, newStack);
			item.setDeltaMovement(Vec3.ZERO);
			item.setNoPickUpDelay();
			item.setExtendedLifetime();
			this.getLevel().addFreshEntity(item);
		}
	}
}
