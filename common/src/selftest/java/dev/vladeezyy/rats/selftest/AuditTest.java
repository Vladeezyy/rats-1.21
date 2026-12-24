package dev.vladeezyy.rats.selftest;

import com.github.alexthe666.rats.RatConfig;
import com.github.alexthe666.rats.RatsMod;
import com.github.alexthe666.rats.registry.RatlantisItemRegistry;
import com.github.alexthe666.rats.registry.RatsBlockRegistry;
import com.github.alexthe666.rats.registry.RatsEffectRegistry;
import com.github.alexthe666.rats.registry.RatsEntityRegistry;
import com.github.alexthe666.rats.registry.RatsItemRegistry;
import com.github.alexthe666.rats.server.block.entity.RatCraftingTableBlockEntity;
import com.github.alexthe666.rats.server.block.entity.UpgradeCombinerBlockEntity;
import com.github.alexthe666.rats.server.entity.monster.PlagueBeast;
import com.github.alexthe666.rats.server.entity.monster.boss.BlackDeath;
import com.github.alexthe666.rats.server.entity.projectile.RatArrow;
import com.github.alexthe666.rats.server.entity.projectile.RatCaptureNet;
import com.github.alexthe666.rats.server.entity.projectile.ThrownBlock;
import com.github.alexthe666.rats.server.entity.rat.RatCommand;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.github.alexthe666.rats.server.inventory.RatMenu;
import com.github.alexthe666.rats.server.inventory.container.RatContainer;
import com.github.alexthe666.rats.server.items.upgrades.MobFilterUpgradeItem;
import com.github.alexthe666.rats.server.misc.StoredItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Problems found by reading the code (December 2026, "Code audit" in PORTLOG): each check failed before its fix */
final class AuditTest {
  private AuditTest() {}

  static void forceChunks(ServerLevel level, BlockPos pos) {
    for (int cx = -1; cx <= 1; cx++) {
      for (int cz = -1; cz <= 1; cz++) {
        level.setChunkForced((pos.getX() >> 4) + cx, (pos.getZ() >> 4) + cz, true);
      }
    }
  }

  static void checks(ServerLevel level, ServerPlayer player, BlockPos pos) {
    SelfTest.check("audit: two wearers of Ratlantis armor hurt each other without endless thorns", () -> {
      LivingEntity one = armored(level, pos);
      LivingEntity two = armored(level, pos.east());
      one.hurt(level.damageSources().mobAttack(two), 2.0F);
      boolean thorns = two.getHealth() < two.getMaxHealth();
      one.discard();
      two.discard();
      return thorns;
    });
    SelfTest.check("audit: a dispenser puts one piece of cheese into a rat trap", () -> {
      level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
      place(level, pos, RatsBlockRegistry.RAT_TRAP.get());
      ItemStack left = dispense(level, pos, new ItemStack(RatsItemRegistry.CHEESE.get(), 3));
      ItemStack bait = ((com.github.alexthe666.rats.server.block.entity.RatTrapBlockEntity) level.getBlockEntity(pos)).getBait();
      RatsMod.LOGGER.info("[Rats selftest] cheese: {} in the trap, {} left", bait, left);
      boolean one = bait.is(RatsItemRegistry.CHEESE.get()) && bait.getCount() == 1 && left.getCount() == 2;
      level.removeBlock(pos, false);
      level.removeBlock(pos.below(), false);
      return one;
    });
    SelfTest.check("audit: the party hat goes on the head", () ->
      player.getEquipmentSlotForItem(new ItemStack(RatsItemRegistry.PARTY_HAT.get())) == EquipmentSlot.HEAD
        && player.getEquipmentSlotForItem(new ItemStack(RatsItemRegistry.TOP_HAT.get())) == EquipmentSlot.HEAD);
    SelfTest.check("audit: dispensers dye rats, shoot the mod's projectiles and drop what fits nowhere", () -> {
      TamedRat rat = rat(level, player, pos);
      rat.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
      rat.setNoAi(true);
      ItemStack dyes = dispense(level, pos, new ItemStack(Items.DYE.pick(net.minecraft.world.item.DyeColor.LIME), 2));
      boolean dyed = rat.isDyed() && rat.getDyeColor() == net.minecraft.world.item.DyeColor.LIME.getId() && dyes.getCount() == 1;
      ItemStack essence = dispense(level, pos, new ItemStack(RatsItemRegistry.RATBOW_ESSENCE.get(), 2));
      boolean special = rat.getDyeColor() == 100 && essence.getCount() == 1;
      rat.discard();
      AABB box = new AABB(pos).inflate(3);
      boolean dropped = dispense(level, pos, new ItemStack(Items.DYE.pick(net.minecraft.world.item.DyeColor.LIME), 2)).getCount() == 1
        && level.getEntitiesOfClass(ItemEntity.class, box, item -> item.getItem().is(Items.DYE.pick(net.minecraft.world.item.DyeColor.LIME))).size() == 1;
      int shot = 0;
      for (var item : List.of(RatlantisItemRegistry.CHEESE_CANNONBALL, RatsItemRegistry.RAT_CAPTURE_NET, RatsItemRegistry.PURIFYING_LIQUID, RatsItemRegistry.CRIMSON_FLUID, RatlantisItemRegistry.VIAL_OF_SENTIENCE)) {
        boolean used = dispense(level, pos, new ItemStack(item.get())).isEmpty();
        var projectiles = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, box);
        if (used && projectiles.size() == 1) shot++;
        projectiles.forEach(Entity::discard);
      }
      level.getEntitiesOfClass(ItemEntity.class, box).forEach(Entity::discard);
      RatsMod.LOGGER.info("[Rats selftest] dispenser: dyed {}, essence {}, dropped {}, shot {}/5", dyed, special, dropped, shot);
      return dyed && special && dropped && shot == 5;
    });
    SelfTest.check("audit: a rat's deposit and pickup sides are saved", () -> {
      TamedRat rat = rat(level, player, pos);
      rat.depositFacing = Direction.WEST;
      rat.pickupFacing = Direction.DOWN;
      TamedRat loaded = (TamedRat) load(level, rat.getType(), save(rat));
      rat.discard();
      return loaded.depositFacing == Direction.WEST && loaded.pickupFacing == Direction.DOWN;
    });
    SelfTest.check("audit: every mob is the same after saving and loading", () -> {
      List<String> changed = new ArrayList<>();
      for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(RatsMod.MODID)) continue;
        if (!(create(level, type) instanceof Mob mob)) continue;
        mob.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        finalizeSpawn(level, mob);
        CompoundTag saved = save(mob);
        CompoundTag again = save(load(level, type, saved));
        for (String key : keys(saved)) {
          if (!saved.get(key).equals(again.get(key))) changed.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath() + "." + key + " " + saved.get(key) + " -> " + again.get(key));
        }
      }
      RatsMod.LOGGER.info("[Rats selftest] changed by saving: {}", changed);
      return changed.isEmpty();
    });
    SelfTest.check("audit: a rat's screen closes when the rat is far away or gone (items could be doubled)", () -> {
      TamedRat rat = rat(level, player, BlockPos.containing(player.position()));
      RatMenu menu = new RatMenu(1, new RatContainer(rat, 6), player.getInventory());
      boolean near = menu.stillValid(player);
      rat.setPos(player.getX() + 40, player.getY(), player.getZ());
      boolean far = menu.stillValid(player);
      rat.setPos(player.position());
      rat.discard();
      return near && !far && !menu.stillValid(player);
    });
    SelfTest.check("audit: the upgrade combiner uses one upgrade of a stack and keeps an earlier result", () -> {
      UpgradeCombinerBlockEntity combiner = (UpgradeCombinerBlockEntity) place(level, pos, RatsBlockRegistry.UPGRADE_COMBINER.get());
      combiner.setItem(0, new ItemStack(RatsItemRegistry.RAT_UPGRADE_COMBINED.get()));
      combiner.setItem(2, new ItemStack(RatsItemRegistry.RAT_UPGRADE_SPEED.get(), 5));
      combiner.smeltItem();
      int inside = stored(combiner.getItem(3)).stream().mapToInt(ItemStack::getCount).sum();
      // a second one while the first result is still in the slot
      combiner.setItem(0, new ItemStack(RatsItemRegistry.RAT_UPGRADE_COMBINED.get()));
      combiner.setItem(2, new ItemStack(RatsItemRegistry.RAT_UPGRADE_ARMOR.get()));
      combiner.smeltItem();
      boolean waits = combiner.getItem(3).getCount() == 1 && !combiner.getItem(0).isEmpty() && !combiner.getItem(2).isEmpty();
      boolean hopper = !combiner.getItemHandler(Direction.DOWN).extractItem(0, 1, false).isEmpty();
      RatsMod.LOGGER.info("[Rats selftest] combiner: {} stored, waits {}, hopper {}", inside, waits, hopper);
      combiner.clearContent();
      level.removeBlock(pos, false);
      return inside == 1 && waits && hopper;
    });
    SelfTest.check("audit: the rat crafting table does not craft from items that were taken out", () -> {
      RatCraftingTableBlockEntity table = (RatCraftingTableBlockEntity) place(level, pos, RatsBlockRegistry.RAT_CRAFTING_TABLE.get());
      table.matrixHandler.get().setStackInSlot(0, new ItemStack(Items.OAK_LOG));
      table.bufferHandler.get().insertItem(0, new ItemStack(Items.OAK_LOG), false);
      boolean with = table.getRecipeUsed() != null;
      table.bufferHandler.get().extractItem(0, 1, false);
      boolean without = table.getRecipeUsed() != null;
      level.removeBlock(pos, false);
      return with && !without;
    });
    SelfTest.check("audit: a finished result stays in the rat crafting table, and drops when it is broken", () -> {
      RatCraftingTableBlockEntity table = (RatCraftingTableBlockEntity) place(level, pos, RatsBlockRegistry.RAT_CRAFTING_TABLE.get());
      table.resultHandler.get().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 4));
      // a rat with the speed upgrade halves the time while the progress is past the half and the ingredients are gone
      CompoundTag tag = saveBlock(level, table);
      tag.putInt("CookTime", 150);
      loadBlock(level, table, tag);
      TamedRat rat = rat(level, player, pos.above());
      rat.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RatsItemRegistry.RAT_UPGRADE_CRAFTING.get()));
      rat.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RatsItemRegistry.RAT_UPGRADE_SPEED.get()));
      rat.onUpgradeChanged();
      RatCraftingTableBlockEntity.tick(level, pos, level.getBlockState(pos), table);
      boolean kept = table.resultHandler.get().getStackInSlot(0).getCount() == 4;
      rat.discard();
      level.removeBlock(pos, false);
      int dropped = items(level, pos).stream().filter(i -> i.getItem().is(Items.OAK_PLANKS)).mapToInt(i -> i.getItem().getCount()).sum();
      items(level, pos).forEach(Entity::discard);
      RatsMod.LOGGER.info("[Rats selftest] crafting table: kept {}, dropped {}", kept, dropped);
      return kept && dropped == 4;
    });
    SelfTest.check("audit: an enchanter rat makes one enchanted book out of one book of a stack", () -> {
      TamedRat rat = rat(level, player, pos);
      rat.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOOK, 4));
      rat.cookingProgress = 999;
      ((com.github.alexthe666.rats.server.items.upgrades.interfaces.TickRatUpgrade) RatsItemRegistry.RAT_UPGRADE_ENCHANTER.get()).tick(rat);
      int books = items(level, pos).stream().mapToInt(i -> i.getItem().getCount()).sum();
      int left = rat.getMainHandItem().getCount();
      items(level, pos).forEach(Entity::discard);
      rat.discard();
      RatsMod.LOGGER.info("[Rats selftest] enchanter: {} made, {} left", books, left);
      return books == 1 && left == 3;
    });
    SelfTest.check("audit: a net thrown by a player who left gives one sack and is gone", () -> {
      RatCaptureNet net = (RatCaptureNet) create(level, RatsEntityRegistry.RAT_CAPTURE_NET.get());
      net.setPos(Vec3.atCenterOf(pos));
      level.addFreshEntity(net);
      hit(net, pos.below());
      boolean gone = net.isRemoved();
      net.discard();
      int sacks = items(level, pos).size();
      items(level, pos).forEach(Entity::discard);
      return gone && sacks == 1;
    });
    SelfTest.check("audit: a block thrown by the Neo-Ratlantean lands once: as a block or as an item, never over another block", () -> {
      level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
      level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
      throwBlock(level, pos.below());
      boolean placed = level.getBlockState(pos).is(Blocks.GOLD_BLOCK) && items(level, pos).isEmpty();
      items(level, pos).forEach(Entity::discard);
      level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
      throwBlock(level, pos.below());
      boolean chest = level.getBlockState(pos).is(Blocks.CHEST) && items(level, pos).size() == 1;
      items(level, pos).forEach(Entity::discard);
      level.removeBlock(pos, false);
      RatsMod.LOGGER.info("[Rats selftest] thrown block: placed {}, chest kept {}", placed, chest);
      return placed && chest;
    });
    SelfTest.check("audit: a rat arrow saved in flight keeps its rat", () -> {
      TamedRat rat = rat(level, player, pos);
      rat.setMale(true);
      rat.setDyeColor(5);
      rat.setDyed(true);
      ItemStack stack = new ItemStack(RatsItemRegistry.RAT_ARROW.get());
      CompoundTag ratTag = new CompoundTag();
      ratTag.put("Rat", save(rat));
      com.github.alexthe666.rats.server.misc.ItemNbt.setTag(stack, ratTag);
      rat.discard();
      RatArrow arrow = new RatArrow(RatsEntityRegistry.RAT_ARROW.get(), level, player, stack, new ItemStack(Items.BOW));
      arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.ALLOWED;
      RatArrow loaded = (RatArrow) load(level, arrow.getType(), save(arrow));
      loaded.setPos(Vec3.atCenterOf(pos));
      hit(loaded, pos.below());
      loaded.discard();
      List<TamedRat> out = level.getEntitiesOfClass(TamedRat.class, new AABB(pos).inflate(3));
      boolean same = out.size() == 1 && out.get(0).isDyed() && out.get(0).getDyeColor() == 5;
      out.forEach(Entity::discard);
      return same;
    });
    SelfTest.check("audit: a dead plague beast makes room for the next one", () -> {
      boolean option = RatConfig.bdConstantBeastSpawns;
      RatConfig.bdConstantBeastSpawns = true;
      try {
        BlackDeath death = (BlackDeath) create(level, RatsEntityRegistry.BLACK_DEATH.get());
        death.setPos(Vec3.atCenterOf(pos));
        level.addFreshEntity(death);
        PlagueBeast beast = (PlagueBeast) create(level, RatsEntityRegistry.PLAGUE_BEAST.get());
        beast.setPos(Vec3.atCenterOf(pos));
        beast.setOwnerId(death.getUUID());
        level.addFreshEntity(beast);
        death.setBeastsSummoned(1);
        beast.setHealth(0.0F);
        beast.remove(Entity.RemovalReason.KILLED);
        boolean freed = death.getBeastsSummoned() == 0;
        death.discard();
        return freed;
      } finally {
        RatConfig.bdConstantBeastSpawns = option;
      }
    });
    SelfTest.check("audit: synesthesia gives its 20 absorption (1.20.2+ caps it by an attribute) and takes it back", () -> {
      LivingEntity mob = (LivingEntity) create(level, net.minecraft.world.entity.EntityTypes.HUSK);
      mob.setPos(Vec3.atCenterOf(pos));
      mob.addEffect(new MobEffectInstance(RatsEffectRegistry.SYNESTHESIA.holder(), 200));
      float with = mob.getAbsorptionAmount();
      mob.removeEffect(RatsEffectRegistry.SYNESTHESIA.holder());
      RatsMod.LOGGER.info("[Rats selftest] synesthesia absorption: {} then {}", with, mob.getAbsorptionAmount());
      return with == 20.0F && mob.getAbsorptionAmount() == 0.0F;
    });
    SelfTest.check("audit: archeologist hats go to new husks only, never over a helmet or again on every load", () -> {
      int hats = 0;
      int again = 0;
      int lost = 0;
      for (int i = 0; i < 200; i++) {
        Husk husk = (Husk) create(level, net.minecraft.world.entity.EntityTypes.HUSK);
        husk.setPos(Vec3.atCenterOf(pos));
        if (i % 2 == 0) husk.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        level.addFreshEntity(husk);
        boolean hat = husk.getItemBySlot(EquipmentSlot.HEAD).is(RatsItemRegistry.ARCHEOLOGIST_HAT.get());
        if (hat) hats++;
        if (i % 2 == 0 && hat) lost++;
        CompoundTag saved = save(husk);
        husk.discard();
        if (hat) continue;
        Entity loaded = load(level, net.minecraft.world.entity.EntityTypes.HUSK, saved);
        loaded.setUUID(java.util.UUID.randomUUID());
        level.addFreshEntity(loaded);
        if (((Husk) loaded).getItemBySlot(EquipmentSlot.HEAD).is(RatsItemRegistry.ARCHEOLOGIST_HAT.get())) again++;
        loaded.discard();
      }
      RatsMod.LOGGER.info("[Rats selftest] husks: {} hats, {} over a helmet, {} on a later load", hats, lost, again);
      return hats > 0 && lost == 0 && again == 0;
    });
    SelfTest.check("audit: the drops of a rat hole can be asked for without its block entity", () -> {
      Block.getDrops(RatsBlockRegistry.RAT_HOLE.get().defaultBlockState(), level, pos, null, null, net.minecraft.world.item.ItemStack.EMPTY);
      return true;
    });
    SelfTest.check("audit: a mob filter with a broken id from a client is ignored, not an exception", () -> {
      ItemStack filter = new ItemStack(RatsItemRegistry.RAT_UPGRADE_MOB_FILTER.get());
      MobFilterUpgradeItem.setMobs(filter, List.of("Not An Id!", "minecraft:pig"));
      return MobFilterUpgradeItem.getSelectedMobs(filter).equals(List.of("minecraft:pig"));
    });
    SelfTest.check("audit: hats do not stack", () -> {
      List<String> stacking = new ArrayList<>();
      for (var item : BuiltInRegistries.ITEM) {
        if (item instanceof com.github.alexthe666.rats.server.items.HatItem && new ItemStack(item).getMaxStackSize() != 1) stacking.add(item.toString());
      }
      RatsMod.LOGGER.info("[Rats selftest] stacking hats: {}", stacking);
      return stacking.isEmpty();
    });
  }

  private static LivingEntity armored(ServerLevel level, BlockPos pos) {
    LivingEntity mob = (LivingEntity) create(level, net.minecraft.world.entity.EntityTypes.HUSK);
    mob.setPos(Vec3.atBottomCenterOf(pos));
    mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RatlantisItemRegistry.RATLANTIS_CHESTPLATE.get()));
    level.addFreshEntity(mob);
    return mob;
  }

  private static TamedRat rat(ServerLevel level, ServerPlayer player, BlockPos pos) {
    TamedRat rat = (TamedRat) create(level, RatsEntityRegistry.TAMED_RAT.get());
    rat.setPos(Vec3.atBottomCenterOf(pos));
    rat.tame(player);
    rat.setCommand(RatCommand.SIT);
    level.addFreshEntity(rat);
    return rat;
  }

  private static BlockEntity place(ServerLevel level, BlockPos pos, Block block) {
    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
    return level.getBlockEntity(pos);
  }

  private static NonNullList<ItemStack> stored(ItemStack stack) {
    return StoredItems.view(stack, 27);
  }

  private static List<ItemEntity> items(ServerLevel level, BlockPos pos) {
    return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
  }

  private static void throwBlock(ServerLevel level, BlockPos onto) {
    ThrownBlock thrown = new ThrownBlock(RatsEntityRegistry.THROWN_BLOCK.get(), level, Blocks.GOLD_BLOCK.defaultBlockState(), null);
    thrown.setPos(Vec3.atCenterOf(onto.above()));
    level.addFreshEntity(thrown);
    hit(thrown, onto);
    thrown.discard();
  }

  /** The projectile hits the top of the block (onHit is protected) */
  private static void hit(Entity projectile, BlockPos pos) {
    BlockHitResult result = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
    for (Class<?> type = projectile.getClass(); type != null; type = type.getSuperclass()) {
      try {
        var method = type.getDeclaredMethod("onHit", HitResult.class);
        method.setAccessible(true);
        method.invoke(projectile, result);
        return;
      } catch (NoSuchMethodException e) {
        // in a superclass
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException(e);
      }
    }
    throw new IllegalStateException("no onHit in " + projectile.getClass());
  }

  // --- what differs between the Minecraft versions ---

  private static Entity create(ServerLevel level, EntityType<?> type) {
    return type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
  }

  private static void finalizeSpawn(ServerLevel level, Mob mob) {
    mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), net.minecraft.world.entity.EntitySpawnReason.COMMAND, null);
  }

  private static CompoundTag save(Entity entity) {
    return com.github.alexthe666.rats.server.misc.Values.save(entity);
  }

  private static Entity load(ServerLevel level, EntityType<?> type, CompoundTag tag) {
    Entity entity = create(level, type);
    com.github.alexthe666.rats.server.misc.Values.load(entity, tag);
    return entity;
  }

  private static java.util.Set<String> keys(CompoundTag tag) {
    return tag.keySet();
  }

  private static CompoundTag saveBlock(ServerLevel level, BlockEntity be) {
    return be.saveWithoutMetadata(level.registryAccess());
  }

  private static void loadBlock(ServerLevel level, BlockEntity be, CompoundTag tag) {
    be.loadWithComponents(com.github.alexthe666.rats.server.misc.Values.input(level.registryAccess(), tag));
  }

  /** What a dispenser under the position, facing up, leaves of the stack after one shot */
  private static ItemStack dispense(ServerLevel level, BlockPos target, ItemStack stack) {
    BlockPos pos = target.below();
    net.minecraft.world.level.block.state.BlockState before = level.getBlockState(pos);
    net.minecraft.world.level.block.state.BlockState dispenser = Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.UP);
    level.setBlockAndUpdate(pos, dispenser);
    var be = (net.minecraft.world.level.block.entity.DispenserBlockEntity) level.getBlockEntity(pos);
    be.setItem(0, stack);
    dispenser.tick(level, pos, level.getRandom());
    ItemStack left = be.getItem(0).copy();
    be.clearContent();
    level.setBlockAndUpdate(pos, before);
    return left;
  }
}
