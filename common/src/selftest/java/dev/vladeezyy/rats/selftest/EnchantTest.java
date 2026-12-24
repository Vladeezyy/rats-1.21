package dev.vladeezyy.rats.selftest;

import com.github.alexthe666.rats.RatsMod;
import com.github.alexthe666.rats.registry.RatlantisItemRegistry;
import com.github.alexthe666.rats.registry.RatsItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Enchanting and repairing the mod's gear through the vanilla menus, as a player does it (CurseForge report of
 * 2026-12-24: "can't enchant the ratlantis bow or repair it with oratchalcum").
 */
final class EnchantTest {
  private static final String[] ENCHANTABLE_TAGS = {"enchantable/bow", "enchantable/durability", "swords", "pickaxes", "axes", "shovels", "hoes",
    "head_armor", "chest_armor", "leg_armor", "foot_armor"};

  private EnchantTest() {}

  static void checks(MinecraftServer server, ServerLevel level, ServerPlayer player, BlockPos pos) {
    // everything of the mod with durability and an enchantability in 1.20.1 -> what repairs it
    Map<Item, Item> gear = new LinkedHashMap<>();
    gear.put(RatsItemRegistry.PIPER_HAT.get(), null);
    gear.put(RatsItemRegistry.PLAGUE_DOCTOR_MASK.get(), RatsItemRegistry.PLAGUE_ESSENCE.get());
    gear.put(RatsItemRegistry.BLACK_DEATH_MASK.get(), RatsItemRegistry.PLAGUE_ESSENCE.get());
    gear.put(RatsItemRegistry.PLAGUE_SCYTHE.get(), RatsItemRegistry.PLAGUE_ESSENCE.get());
    gear.put(RatlantisItemRegistry.PIRAT_CUTLASS.get(), Items.IRON_INGOT);
    gear.put(RatlantisItemRegistry.GHOST_PIRAT_CUTLASS.get(), RatlantisItemRegistry.GHOST_PIRAT_ECTOPLASM.get());
    gear.put(RatlantisItemRegistry.FERAL_BAGH_NAKHS.get(), RatlantisItemRegistry.FERAL_RAT_CLAW.get());
    for (var item : List.of(RatlantisItemRegistry.RATLANTIS_HELMET, RatlantisItemRegistry.RATLANTIS_CHESTPLATE, RatlantisItemRegistry.RATLANTIS_LEGGINGS,
      RatlantisItemRegistry.RATLANTIS_BOOTS, RatlantisItemRegistry.RATLANTIS_SWORD, RatlantisItemRegistry.RATLANTIS_PICKAXE, RatlantisItemRegistry.RATLANTIS_AXE,
      RatlantisItemRegistry.RATLANTIS_SHOVEL, RatlantisItemRegistry.RATLANTIS_HOE, RatlantisItemRegistry.RATLANTIS_BOW)) {
      gear.put(item.get(), RatlantisItemRegistry.ORATCHALCUM_INGOT.get());
    }

    level.setBlock(pos, Blocks.ENCHANTING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
    for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
      level.setBlock(pos.offset(offset), Blocks.BOOKSHELF.defaultBlockState(), Block.UPDATE_ALL);
    }
    SelfTest.check("enchanting table: every weapon, tool, armor piece and the Ratlantis bow can be enchanted", () -> {
      List<String> refused = new ArrayList<>();
      for (Item item : gear.keySet()) {
        if (!enchantAtTable(level, player, pos, new ItemStack(item)).isEnchanted()) refused.add(item.toString());
      }
      RatsMod.LOGGER.info("[Rats selftest] refused by the enchanting table: {}", refused);
      return refused.isEmpty();
    });
    for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
      level.removeBlock(pos.offset(offset), false);
    }

    level.setBlock(pos, Blocks.ANVIL.defaultBlockState(), Block.UPDATE_ALL);
    SelfTest.check("anvil: the Ratlantis bow takes Power, Punch and Unbreaking from books", () -> {
      List<String> refused = new ArrayList<>();
      for (var key : List.of(Enchantments.POWER, Enchantments.PUNCH, Enchantments.UNBREAKING)) {
        Holder<Enchantment> enchantment = enchantment(server, key);
        ItemStack result = anvil(level, player, pos, new ItemStack(RatlantisItemRegistry.RATLANTIS_BOW.get()), book(enchantment));
        if (result.isEmpty() || result.getEnchantments().getLevel(enchantment) != 1) refused.add(key.toString());
      }
      RatsMod.LOGGER.info("[Rats selftest] books refused by the bow: {}", refused);
      return refused.isEmpty();
    });
    SelfTest.check("anvil: the mod's gear is repaired with its material, the Ratlantis bow with oratchalcum ingots", () -> {
      List<String> refused = new ArrayList<>();
      gear.forEach((item, material) -> {
        if (material == null) return;
        ItemStack damaged = new ItemStack(item);
        damaged.setDamageValue(damaged.getMaxDamage() - 1);
        ItemStack result = anvil(level, player, pos, damaged, new ItemStack(material, 4));
        if (!result.is(item) || result.getDamageValue() != Math.max(0, damaged.getMaxDamage() - 1 - 4 * (damaged.getMaxDamage() / 4))) refused.add(item + " " + result);
      });
      RatsMod.LOGGER.info("[Rats selftest] not repaired: {}", refused);
      return refused.isEmpty();
    });
    level.removeBlock(pos, false);

    // the items are there with the Ratlantis datapack off too; since 1.21 only these tags let them be enchanted
    SelfTest.check("the tags enchantments go by do not come from the Ratlantis datapack", () -> {
      List<String> inPack = new ArrayList<>();
      for (String tag : ENCHANTABLE_TAGS) {
        for (var resource : server.getResourceManager().getResourceStack(ResourceLocation.withDefaultNamespace("tags/item/" + tag + ".json"))) {
          String pack = resource.sourcePackId();
          if (pack.equals("ratlantis") || pack.endsWith(":ratlantis") || pack.endsWith("/ratlantis")) inPack.add(tag);
        }
      }
      RatsMod.LOGGER.info("[Rats selftest] enchantment tags only in the Ratlantis datapack: {}", inPack);
      return inPack.isEmpty();
    });
  }

  private static Holder<Enchantment> enchantment(MinecraftServer server, ResourceKey<Enchantment> key) {
    return server.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
  }

  private static ItemStack book(Holder<Enchantment> enchantment) {
    return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1));
  }

  /** The third button of a table with 15 bookshelves around it (what the player gets back) */
  private static ItemStack enchantAtTable(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack stack) {
    player.experienceLevel = 100;
    EnchantmentMenu menu = new EnchantmentMenu(1, player.getInventory(), ContainerLevelAccess.create(level, pos));
    menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 3));
    menu.getSlot(0).set(stack);
    menu.clickMenuButton(player, 2);
    ItemStack result = menu.getSlot(0).getItem().copy();
    menu.getSlot(0).set(ItemStack.EMPTY);
    menu.getSlot(1).set(ItemStack.EMPTY);
    return result;
  }

  private static ItemStack anvil(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack left, ItemStack right) {
    AnvilMenu menu = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.create(level, pos));
    menu.getSlot(0).set(left.copy());
    menu.getSlot(1).set(right);
    ItemStack result = menu.getSlot(2).getItem().copy();
    menu.getSlot(0).set(ItemStack.EMPTY);
    menu.getSlot(1).set(ItemStack.EMPTY);
    return result;
  }
}
