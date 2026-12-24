package dev.vladeezyy.rats.selftest;

import com.github.alexthe666.rats.RatsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Functional checks on a dev server ({@code tools/selftest.sh}), only with -Drats.selftest=true (the source set is
 * not in the jar). Prints "[Rats selftest] PASS n/n" or the failed checks, then stops the server.
 * Add the mod's checks to {@link #checks} (right after start) and {@link #laterChecks} (after a few ticks).
 */
public final class SelfTest {
  private static final String PREFIX = "[Rats selftest] ";
  private static final boolean ENABLED = Boolean.getBoolean("rats.selftest");
  private static final List<String> failures = new ArrayList<>();
  private static int checks;
  private static int tick = -1;
  private static BlockPos origin;
  private static ServerPlayer player;

  static void check(String name, BooleanSupplier test) {
    // also called by GameplayTest
    boolean result;
    try {
      result = test.getAsBoolean();
    } catch (RuntimeException | StackOverflowError e) {
      RatsMod.LOGGER.error(PREFIX + "exception in {}", name, e);
      result = false;
    }
    checks++;
    if (result) {
      RatsMod.LOGGER.info(PREFIX + "ok   {}", name);
    } else {
      failures.add(name);
      RatsMod.LOGGER.error(PREFIX + "FAIL {}", name);
    }
  }

  private static BlockPos at(int x, int y, int z) {
    return origin.offset(x, y, z);
  }

  /** Server started (wired by the loader's test hooks) */
  public static void serverStarted(MinecraftServer server) {
    if (!ENABLED) {
      return;
    }
    ServerLevel level = server.overworld();
    BlockPos spawn = level.getRespawnData().pos();
    origin = new BlockPos(spawn.getX() + 200, 120, spawn.getZ());
    for (int cx = -1; cx <= 1; cx++) {
      for (int cz = -1; cz <= 1; cz++) {
        level.setChunkForced((origin.getX() >> 4) + cx, (origin.getZ() >> 4) + cz, true);
      }
    }
    for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, -1, -8), origin.offset(8, 4, 8))) {
      level.setBlock(pos, pos.getY() == origin.getY() - 1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
    AuditTest.forceChunks(level, at(8, 0, -54));
    player = TestHooks.fakePlayer.apply(level, TestHooks.TESTER);
    player.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() - 2.5);
    if (StressTest.enabled()) {
      // -Drats.stress=<rats>: the load measurement instead of the checks
      StressTest.start(level, player, origin.offset(16, 0, 16));
      tick = 0;
      return;
    }
    GameplayTest.start(level, player, origin);
    try {
      checks(server, level);
    } catch (RuntimeException e) {
      RatsMod.LOGGER.error(PREFIX + "checks crashed", e);
      failures.add("checks crashed");
    }
    tick = 0;
  }

  /** After every server tick (wired by the loader's test hooks) */
  public static void serverTick(MinecraftServer server) {
    if (tick < 0) {
      return;
    }
    tick++;
    if (StressTest.enabled()) {
      if (StressTest.tick(server)) {
        // the end line tools/selftest.sh waits for
        RatsMod.LOGGER.info(PREFIX + "PASS stress run");
        tick = -1;
        server.halt(false);
      }
      return;
    }
    GameplayTest.tick(server.overworld());
    if (tick == 10) {
      try {
        laterChecks(server.overworld());
      } catch (RuntimeException e) {
        RatsMod.LOGGER.error(PREFIX + "later checks crashed", e);
        failures.add("later checks crashed");
      }
    }
    if (tick >= 20 && (GameplayTest.finished() || tick > Math.max(4000, GameplayTest.deadline()))) {
      GameplayTest.failUnfinished();
      int passed = checks - failures.size();
      if (failures.isEmpty()) {
        RatsMod.LOGGER.info(PREFIX + "PASS {}/{}", passed, checks);
      } else {
        RatsMod.LOGGER.error(PREFIX + "FAILED {}/{}: {}", passed, checks, failures);
      }
      tick = -1;
      server.halt(false);
    }
  }

  private static net.minecraft.world.entity.Entity spawned;
  private static com.github.alexthe666.rats.server.entity.rat.TamedRat tamed;

  private static void checks(MinecraftServer server, ServerLevel level) {
    check("items, blocks and entities registered", () ->
      BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "cheese"))
        && BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "rat_crafting_table"))
        && BuiltInRegistries.ENTITY_TYPE.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "tamed_rat"))
        && BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "ratlantis_helmet")));
    check("enum extensions: rat spawn category and Ratlantis rarity", () ->
      RatsMod.RATS.getName().equals("rats:rats") && RatsMod.RATLANTIS_SPECIAL != null);
    check("rat variants registry has the 13 variants", () ->
      com.github.alexthe666.rats.registry.RatVariantRegistry.RAT_VARIANT_REGISTRY.size() == 13);
    check("recipes loaded (crafting, chef, archeologist)", () -> {
      var manager = server.getRecipeManager();
      long rats = manager.getRecipes().stream().filter(r -> r.id().identifier().getNamespace().equals(RatsMod.MODID)).count();
      RatsMod.LOGGER.info(PREFIX + "{} rats recipes", rats);
      return rats > 100 && manager.getRecipes().stream().anyMatch(r -> r.value().getType() == com.github.alexthe666.rats.registry.RatsRecipeRegistry.CHEF.get());
    });
    check("#864: plastic recipes by default, the glass ones only with plastic off", () -> {
      var manager = server.getRecipeManager();
      return manager.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "tubes/rat_tube_plastic"))).isPresent() == com.github.alexthe666.rats.RatConfig.plasticRecipes
        && manager.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "tubes/rat_tube_glass"))).isPresent() != com.github.alexthe666.rats.RatConfig.plasticRecipes;
    });
    check("rat loot table exists", () -> server.reloadableRegistries().getLootTable(
      net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.Identifier.fromNamespaceAndPath(RatsMod.MODID, "entities/rat"))) != net.minecraft.world.level.storage.loot.LootTable.EMPTY);
    check("banner patterns registered", () -> server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN)
      .containsKey(com.github.alexthe666.rats.registry.RatsBannerPatternRegistry.RAT_PATTERN));
    // 1.21 enchantments go by item tags (1.20.1 by EnchantmentCategory): every armor piece, hat and weapon of the mod
    // takes the enchantments its 1.20.1 category allowed
    check("armor, hats, swords and the bow take their enchantments (1.21 item tags)", () -> {
      var enchantments = server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
      java.util.function.BiPredicate<net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment>, net.minecraft.world.item.Item> supports =
        (key, item) -> enchantments.getOrThrow(key).value().isSupportedItem(new net.minecraft.world.item.ItemStack(item));
      boolean overworld = supports.test(net.minecraft.world.item.enchantment.Enchantments.PROTECTION, com.github.alexthe666.rats.registry.RatsItemRegistry.TOP_HAT.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.RESPIRATION, com.github.alexthe666.rats.registry.RatsItemRegistry.PLAGUE_DOCTOR_MASK.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, com.github.alexthe666.rats.registry.RatsItemRegistry.PLAGUE_SCYTHE.get());
      if (!com.github.alexthe666.rats.RatsMod.RATLANTIS_DATAPACK_ENABLED) return overworld;
      return overworld
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.PROTECTION, com.github.alexthe666.rats.registry.RatlantisItemRegistry.RATLANTIS_CHESTPLATE.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.SWIFT_SNEAK, com.github.alexthe666.rats.registry.RatlantisItemRegistry.RATLANTIS_LEGGINGS.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.FEATHER_FALLING, com.github.alexthe666.rats.registry.RatlantisItemRegistry.RATLANTIS_BOOTS.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.AQUA_AFFINITY, com.github.alexthe666.rats.registry.RatlantisItemRegistry.MILITARY_HAT.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, com.github.alexthe666.rats.registry.RatlantisItemRegistry.PIRAT_CUTLASS.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.LOOTING, com.github.alexthe666.rats.registry.RatlantisItemRegistry.FERAL_BAGH_NAKHS.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.POWER, com.github.alexthe666.rats.registry.RatlantisItemRegistry.RATLANTIS_BOW.get())
        && supports.test(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, com.github.alexthe666.rats.registry.RatlantisItemRegistry.RATLANTIS_BOW.get());
    });
    EnchantTest.checks(server, level, player, at(0, 0, -54));
    check("Ratlantis pack is available", () -> server.getPackRepository().getAvailableIds().stream().anyMatch(id -> id.equals("ratlantis") || id.endsWith(":ratlantis") || id.endsWith("/ratlantis")));
    check("Ratlantis pack on means Ratlantis on (1.20.1 pack id)", () -> com.github.alexthe666.rats.server.events.RatlantisPack.isEnabled(server) == com.github.alexthe666.rats.RatsMod.RATLANTIS_DATAPACK_ENABLED);
    // the option makes the pack required: on in every world, existing ones too. The loaders build the pack once
    // (Fabric in onInitialize, NeoForge in AddPackFindersEvent), so config/rats-common.toml must be read by then
    net.minecraft.server.packs.repository.Pack ratlantisPack = server.getPackRepository().getAvailablePacks().stream()
      .filter(pack -> pack.getId().equals("ratlantis") || pack.getId().endsWith(":ratlantis")).findFirst().orElse(null);
    boolean ratlantisOption = com.github.alexthe666.rats.RatConfig.ratlantisAlwaysOn;
    boolean ratlantisOn = com.github.alexthe666.rats.server.events.RatlantisPack.isEnabled(server);
    boolean ratlantisDimension = server.getLevel(com.github.alexthe666.rats.registry.worldgen.RatlantisDimensionRegistry.DIMENSION_KEY) != null;
    RatsMod.LOGGER.info(PREFIX + "Ratlantis: option {}, pack {} required {}, on {} (enabled packs {}), flag {}, dimension {}", ratlantisOption,
      ratlantisPack == null ? null : ratlantisPack.getId(), ratlantisPack != null && ratlantisPack.isRequired(), ratlantisOn,
      server.getWorldData().getDataConfiguration().dataPacks().getEnabled(), RatsMod.RATLANTIS_DATAPACK_ENABLED, ratlantisDimension);
    check("Ratlantis pack is required exactly when the option is on (the config is read before the pack is built)", () -> ratlantisPack != null && ratlantisPack.isRequired() == ratlantisOption);
    check("Ratlantis option on means the pack is on in this world", () -> !ratlantisOption || ratlantisOn);
    check("Ratlantis pack on means the Ratlantis dimension exists", () -> !ratlantisOn || ratlantisDimension);
    check("wild rat spawns", () -> {
      spawned = com.github.alexthe666.rats.registry.RatsEntityRegistry.RAT.get().spawn(level, at(1, 0, 1), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      return spawned != null && spawned.isAlive();
    });
    check("tamed rat with a combined upgrade holding a speed upgrade", () -> {
      tamed = com.github.alexthe666.rats.registry.RatsEntityRegistry.TAMED_RAT.get().spawn(level, at(-1, 0, 1), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      if (tamed == null) {
        return false;
      }
      tamed.tame(player);
      ItemStack combined = new ItemStack(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_COMBINED.get());
      net.minecraft.core.NonNullList<ItemStack> inside = net.minecraft.core.NonNullList.withSize(27, ItemStack.EMPTY);
      inside.set(0, new ItemStack(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_SPEED.get()));
      com.github.alexthe666.rats.server.misc.StoredItems.set(combined, inside);
      tamed.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, combined);
      return tamed.isTame() && com.github.alexthe666.rats.server.misc.RatUpgradeUtils.hasUpgrade(tamed, com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_SPEED.get());
    });
    check("piglins see a mob carrying a rat with the idol upgrade as wearing gold (common mixin)", () -> {
      net.minecraft.world.entity.monster.zombie.Zombie carrier = net.minecraft.world.entity.EntityType.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      com.github.alexthe666.rats.server.entity.rat.TamedRat rider = com.github.alexthe666.rats.registry.RatsEntityRegistry.TAMED_RAT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      carrier.setPos(at(-3, 0, 3).getCenter());
      rider.setPos(at(-3, 0, 3).getCenter());
      level.addFreshEntity(carrier);
      level.addFreshEntity(rider);
      boolean before = net.minecraft.world.entity.monster.piglin.PiglinAi.isWearingSafeArmor(carrier);
      rider.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_IDOL.get()));
      rider.startRiding(carrier, true, false);
      boolean after = net.minecraft.world.entity.monster.piglin.PiglinAi.isWearingSafeArmor(carrier);
      rider.discard();
      carrier.discard();
      return !before && after;
    });
    check("wardens ignore rats with the sculked upgrade (common mixin)", () -> {
      net.minecraft.world.entity.monster.warden.Warden warden = net.minecraft.world.entity.EntityType.WARDEN.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      com.github.alexthe666.rats.server.entity.rat.TamedRat rat = com.github.alexthe666.rats.registry.RatsEntityRegistry.TAMED_RAT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      warden.setPos(at(-5, 0, 3).getCenter());
      rat.setPos(at(-6, 0, 3).getCenter());
      level.addFreshEntity(warden);
      level.addFreshEntity(rat);
      boolean before = warden.canTargetEntity(rat);
      rat.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_SCULKED.get()));
      boolean after = warden.canTargetEntity(rat);
      rat.discard();
      warden.discard();
      return before && !after;
    });
    check("pick block: a milk cauldron gives a cauldron, a decorated rat cage the cage (vanilla getCloneItemStack)", () -> {
      net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.ZERO;
      return com.github.alexthe666.rats.registry.RatsBlockRegistry.MILK_CAULDRON.get().defaultBlockState().getCloneItemStack(level, pos, false).is(net.minecraft.world.item.Items.CAULDRON)
        && com.github.alexthe666.rats.registry.RatsBlockRegistry.RAT_CAGE_DECORATED.get().defaultBlockState().getCloneItemStack(level, pos, false)
          .is(com.github.alexthe666.rats.registry.RatsBlockRegistry.RAT_CAGE.get().asItem());
    });
    check("thrown blocks are solid for other entities", () ->
      new com.github.alexthe666.rats.server.entity.projectile.ThrownBlock(com.github.alexthe666.rats.registry.RatsEntityRegistry.THROWN_BLOCK.get(), level).canBeCollidedWith(null));
    check("1.20.1 combined upgrade data (Items list in custom data) is read", () -> {
      ItemStack old = new ItemStack(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_COMBINED.get());
      com.github.alexthe666.rats.server.misc.RegistryAccessHolder.setServer(server);
      net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
      net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
      net.minecraft.nbt.CompoundTag entry = new net.minecraft.nbt.CompoundTag();
      entry.putByte("Slot", (byte) 3);
      entry.putString("id", "rats:rat_upgrade_health");
      entry.putByte("Count", (byte) 1);
      list.add(entry);
      tag.put("Items", list);
      com.github.alexthe666.rats.server.misc.ItemNbt.setTag(old, tag);
      return com.github.alexthe666.rats.server.misc.StoredItems.view(old, 27).get(3).is(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_HEALTH.get());
    });
    // 26.x goals read attributes (TemptGoal: minecraft:tempt_range); a mob without one crashes the server on its first
    // tick, so every mob of the mod runs its AI a few times here. It also takes a hit: hurtServer calling
    // super.hurtOrSimulate comes back to itself (StackOverflowError, the golem mount)
    check("every mob of the mod runs its AI and takes a hit (attributes its goals read, no hurt recursion)", () -> {
      List<String> broken = new ArrayList<>();
      for (var type : BuiltInRegistries.ENTITY_TYPE) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(RatsMod.MODID)) continue;
        if (!(type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND) instanceof net.minecraft.world.entity.Mob mob)) continue;
        mob.snapTo(Vec3.atBottomCenterOf(at(0, 0, -40)));
        level.addFreshEntity(mob);
        try {
          for (int i = 0; i < 5; i++) mob.aiStep();
          mob.hurtServer(level, level.damageSources().generic(), 1.0F);
        } catch (RuntimeException | StackOverflowError e) {
          RatsMod.LOGGER.error(PREFIX + "{} AI", type, e);
          broken.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
        }
        mob.discard();
      }
      RatsMod.LOGGER.info(PREFIX + "mobs with a broken AI: {}", broken);
      return broken.isEmpty();
    });
    // every upgrade on a tamed rat: its goals are made and run, its tick runs (200+ upgrades, most never had a test)
    check("every upgrade works on a rat for a few ticks without an error", () -> {
      List<String> broken = new ArrayList<>();
      int n = 0;
      for (var item : BuiltInRegistries.ITEM) {
        if (!(item instanceof com.github.alexthe666.rats.server.items.upgrades.BaseRatUpgradeItem)) continue;
        n++;
        var rat = com.github.alexthe666.rats.registry.RatsEntityRegistry.TAMED_RAT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        rat.snapTo(Vec3.atBottomCenterOf(at(0, 0, -44)));
        level.addFreshEntity(rat);
        if (player != null) rat.tame(player);
        try {
          rat.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(item));
          rat.onUpgradeChanged();
          for (var command : com.github.alexthe666.rats.server.entity.rat.RatCommand.values()) {
            rat.setCommand(command);
            for (int i = 0; i < 3; i++) rat.aiStep();
          }
          rat.hurtServer(level, level.damageSources().generic(), 1.0F);
        } catch (RuntimeException | StackOverflowError e) {
          RatsMod.LOGGER.error(PREFIX + "{} upgrade", item, e);
          broken.add(BuiltInRegistries.ITEM.getKey(item).getPath());
        }
        rat.discard();
      }
      RatsMod.LOGGER.info(PREFIX + "{} upgrades, broken: {}", n, broken);
      return n > 70 && broken.isEmpty();
    });
    // every block of the mod: placed, its block entity ticks, broken with drops (the 1.21 port changed most of them)
    check("every block can be placed, ticks and is broken without an error", () -> {
      List<String> broken = new ArrayList<>();
      BlockPos pos = at(0, 0, -48);
      int n = 0;
      for (Block block : BuiltInRegistries.BLOCK) {
        if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(RatsMod.MODID)) continue;
        n++;
        try {
          var state = block.defaultBlockState();
          level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
          level.setBlock(pos, state, Block.UPDATE_ALL);
          var be = level.getBlockEntity(pos);
          if (be != null) {
            @SuppressWarnings("unchecked")
            var ticker = (net.minecraft.world.level.block.entity.BlockEntityTicker<net.minecraft.world.level.block.entity.BlockEntity>) level.getBlockState(pos).getTicker(level, be.getType());
            if (ticker != null) for (int i = 0; i < 20; i++) ticker.tick(level, pos, level.getBlockState(pos), be);
            be.saveWithFullMetadata(level.registryAccess());
          }
          level.getBlockState(pos).randomTick(level, pos, level.getRandom());
          level.destroyBlock(pos, true);
        } catch (RuntimeException | StackOverflowError e) {
          RatsMod.LOGGER.error(PREFIX + "{} block", block, e);
          broken.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
          level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
      }
      level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
      RatsMod.LOGGER.info(PREFIX + "{} blocks, broken: {}", n, broken);
      return n > 80 && broken.isEmpty();
    });
    check("#855: a hopper below the rat crafting table takes leftovers (empty buckets) out of its buffer", () -> {
      BlockPos pos = at(2, 0, -48);
      level.setBlock(pos, com.github.alexthe666.rats.registry.RatsBlockRegistry.RAT_CRAFTING_TABLE.get().defaultBlockState(), Block.UPDATE_ALL);
      var table = (com.github.alexthe666.rats.server.block.entity.RatCraftingTableBlockEntity) level.getBlockEntity(pos);
      table.bufferHandler.get().insertItem(0, new ItemStack(Items.BUCKET, 3), false);
      var below = table.getItemHandler(net.minecraft.core.Direction.DOWN);
      ItemStack out = ItemStack.EMPTY;
      for (int i = 0; i < below.getSlots() && out.isEmpty(); i++) out = below.extractItem(i, 64, false);
      level.removeBlock(pos, false);
      return out.is(Items.BUCKET) && out.getCount() == 3;
    });
    check("#944: the Pied Piper is a raider (a raid bell makes it glow)", () ->
      com.github.alexthe666.rats.registry.RatsEntityRegistry.PIED_PIPER.get().builtInRegistryHolder().is(net.minecraft.tags.EntityTypeTags.RAIDERS));
    check("#940: no rats spawn in the Deep Dark", () -> {
      var biome = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.DEEP_DARK).value();
      for (var category : net.minecraft.world.entity.MobCategory.values()) {
        for (var data : biome.getMobSettings().getMobs(category).unwrap()) {
          if (BuiltInRegistries.ENTITY_TYPE.getKey(data.value().type()).getNamespace().equals(RatsMod.MODID)) return false;
        }
      }
      return true;
    });
    check("#918: ore doubling takes raw ores (what a mined ore drops since 1.17) and ore blocks", () ->
      com.github.alexthe666.rats.server.items.upgrades.OreDoublingRatUpgradeItem.isProcessable(level, new ItemStack(Items.RAW_IRON))
        && com.github.alexthe666.rats.server.items.upgrades.OreDoublingRatUpgradeItem.isProcessable(level, new ItemStack(Items.IRON_ORE))
        && !com.github.alexthe666.rats.server.items.upgrades.OreDoublingRatUpgradeItem.isProcessable(level, new ItemStack(Items.IRON_INGOT)));
    // GitHub #3: since 1.21.11 the server seated nothing on a player, so the rat stayed behind and came back there
    check("GitHub #3: sneak + right click seats a tamed rat on its owner on the server, and it gets off by the owner", () -> {
      com.github.alexthe666.rats.server.entity.rat.TamedRat rat = com.github.alexthe666.rats.registry.RatsEntityRegistry.TAMED_RAT.get().spawn(level, at(-7, 0, -6), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
      rat.tame(player);
      net.minecraft.world.phys.Vec3 start = rat.position();
      player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      player.setShiftKeyDown(true);
      net.minecraft.world.InteractionResult result = rat.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, rat.position());
      player.setShiftKeyDown(false);
      boolean seated = rat.getVehicle() == player;
      rat.stopRiding();
      double fromOwner = rat.distanceTo(player);
      double fromStart = rat.position().distanceTo(start);
      rat.discard();
      if (!seated || fromOwner > 3.0) {
        RatsMod.LOGGER.info(PREFIX + "rat on player: result " + result + ", seated " + seated + ", " + fromOwner + " from the owner, " + fromStart + " from where it was picked up");
      }
      return seated && fromOwner < 3.0 && fromStart > 3.0;
    });
  }

  /** Checks that need a few server ticks first */
  private static void laterChecks(ServerLevel level) {
    check("wild rat still alive after 10 ticks", () -> spawned != null && spawned.isAlive());
    check("tamed rat applied the speed boost", () -> tamed != null && tamed.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
      > tamed.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
    // entities can be found in a chunk only some ticks after it was forced
    AuditTest.checks(level, player, at(8, 0, -54));
    // after a few ticks: Thaumaturge builds its aspect index on the first server tick
    if (TestHooks.thaumaturge != null) {
      check("Thaumaturge: the Caseus aspect and the Rats aspects with it, no compat pack without it", () -> TestHooks.thaumaturge.test(level.getServer()));
    }
  }
}
