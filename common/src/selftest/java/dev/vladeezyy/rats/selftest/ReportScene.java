package dev.vladeezyy.rats.selftest;

import com.github.alexthe666.rats.registry.RatlantisBlockRegistry;
import com.github.alexthe666.rats.registry.RatsItemRegistry;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.client.gui.components.Button;
import com.github.alexthe666.rats.server.entity.rat.RatCommand;

import static dev.vladeezyy.rats.selftest.ClientScene.at;
import static dev.vladeezyy.rats.selftest.ClientScene.check;
import static dev.vladeezyy.rats.selftest.ClientScene.server;
import static dev.vladeezyy.rats.selftest.ClientScene.shot;

/**
 * -Pscene=reports: player reports of 2026-11/12 on a live client.
 * <ul>
 * <li>CurseForge (zander123p, 13rednas): a rat shows the hat and the upgrades put in its screen only after rejoining the
 * world, and keeps showing them after they are taken out. The hat and an upgrade go in and out with real clicks in the
 * rat's screen; the client's rat must show each change.</li>
 * <li>GitHub #5: the game crashes with improved transparency (improved transparency) when the Ratlantis portal is placed.
 * The portal is drawn with improved transparency, its item held in the hand.</li>
 * </ul>
 */
final class ReportScene {
  private static int ratId;
  private static final net.minecraft.client.input.KeyEvent ENTER = new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0, false);

  private ReportScene() {}

  static void steps() {
    int t = ClientScene.bugPad();
    Item hat = RatsItemRegistry.TOP_HAT.get();
    Item upgrade = RatsItemRegistry.RAT_UPGRADE_GOD.get();
    at(t += 40, mc -> server(mc, p -> {
      p.setGameMode(GameType.SURVIVAL);
      p.getInventory().clearContent();
      p.getInventory().setItem(0, new ItemStack(hat));
      p.getInventory().setItem(1, new ItemStack(upgrade));
      ClientScene.bugLook(p, 3.5, 0, 0.5, 3.5, 0, 7);
      ratId = ClientScene.bugRat(p, 3.5, 0, 2.5, ItemStack.EMPTY).getId();
    }));
    at(t += 30, mc -> check("the client sees the rat without a hat and upgrades", rat(mc) != null && rat(mc).getItemBySlot(EquipmentSlot.HEAD).isEmpty()
      && rat(mc).getItemBySlot(EquipmentSlot.CHEST).isEmpty(), rat(mc)));
    // into the rat's screen: hotbar 0 (menu slot 33) to the head slot (1), hotbar 1 (34) to the first upgrade slot (3)
    at(t += 5, mc -> server(mc, p -> ((TamedRat) p.level().getEntity(ratId)).openGUI(p)));
    at(t += 15, mc -> {
      click(mc, 33);
      click(mc, 1);
      click(mc, 34);
      click(mc, 3);
    });
    at(t += 10, mc -> mc.player.closeContainer());
    at(t += 20, mc -> {
      TamedRat rat = rat(mc);
      check("the server's rat got the hat and the upgrade", serverHas(mc, hat, upgrade), "");
      check("the client's rat shows the hat put in its screen", rat != null && rat.getItemBySlot(EquipmentSlot.HEAD).is(hat), rat == null ? null : rat.getItemBySlot(EquipmentSlot.HEAD));
      check("the client's rat has the upgrade put in its screen", rat != null && rat.getItemBySlot(EquipmentSlot.CHEST).is(upgrade), rat == null ? null : rat.getItemBySlot(EquipmentSlot.CHEST));
      shot(mc, "report_rat_dressed");
    });
    // and back out of it
    at(t += 5, mc -> server(mc, p -> ((TamedRat) p.level().getEntity(ratId)).openGUI(p)));
    at(t += 15, mc -> {
      click(mc, 1);
      click(mc, 33);
      click(mc, 3);
      click(mc, 34);
    });
    at(t += 10, mc -> mc.player.closeContainer());
    at(t += 20, mc -> {
      TamedRat rat = rat(mc);
      check("the client's rat drops the hat taken out of its screen", rat != null && rat.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), rat == null ? null : rat.getItemBySlot(EquipmentSlot.HEAD));
      check("the client's rat loses the upgrade taken out of its screen", rat != null && rat.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), rat == null ? null : rat.getItemBySlot(EquipmentSlot.CHEST));
      check("the player got the hat and the upgrade back", mc.player.getInventory().getItem(0).is(hat) && mc.player.getInventory().getItem(1).is(upgrade), mc.player.getInventory().getNonEquipmentItems().subList(0, 2));
      shot(mc, "report_rat_undressed");
    });

    t = workSteps(t, RatCommand.HARVEST);
    t = workSteps(t, RatCommand.GATHER);

    // GitHub #5: with improved transparency, the chunky cheese token placed by the player (it turns into the portal after
    // 592 ticks, with an explosion), the portal it makes, and the portal's item in the hand
    BlockPos[] token = new BlockPos[1];
    at(t += 5, mc -> {
      mc.options.improvedTransparency().set(true);
      // the scene's world is made without the Ratlantis pack; the token is placed only with it (one flag for both sides)
      com.github.alexthe666.rats.RatsMod.RATLANTIS_DATAPACK_ENABLED = true;
      server(mc, p -> {
        token[0] = ClientScene.stage.offset(3, 0, 5);
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(RatlantisBlockRegistry.CHUNKY_CHEESE_TOKEN.get()));
        ClientScene.bugLook(p, 3.5, 0, 1.0, 3.5, 1.5, 5.5);
      });
    });
    at(t += 20, mc -> {
      var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(token[0].below()).add(0, 0.5, 0), net.minecraft.core.Direction.UP, token[0].below(), false);
      // (the client's result can be PASS while the server places it: the next check looks at the block)
      mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
    });
    at(t += 40, mc -> {
      shot(mc, "report_token_transparency");
      check("the chunky cheese token is there", mc.level.getBlockState(token[0]).is(RatlantisBlockRegistry.CHUNKY_CHEESE_TOKEN.get()), mc.level.getBlockState(token[0]));
    });
    at(t += 600, mc -> {
      shot(mc, "report_portal_transparency");
      check("the token made the Ratlantis portal, drawn with improved transparency", mc.options.improvedTransparency().get()
        && mc.level.getBlockState(token[0].above()).is(RatlantisBlockRegistry.RATLANTIS_PORTAL.get()), mc.level.getBlockState(token[0].above()));
      server(mc, p -> {
        p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(RatlantisBlockRegistry.RATLANTIS_PORTAL.get()));
        // (after the token's explosion) the mod's other see-through render types next to it: a glint (idol upgrade),
        // a glowing hat and block
        var glinted = ClientScene.bugRat(p, 1.5, 0, 4.5, new ItemStack(com.github.alexthe666.rats.registry.RatlantisItemRegistry.GHOST_PIRAT_HAT.get()));
        glinted.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RatsItemRegistry.RAT_UPGRADE_IDOL.get()));
        p.level().setBlockAndUpdate(ClientScene.stage.offset(5, 0, 6), com.github.alexthe666.rats.registry.RatsBlockRegistry.UPGRADE_COMBINER.get().defaultBlockState());
      });
    });
    at(t += 20, mc -> {
      shot(mc, "report_portal_item_transparency");
      check("a rat with a glint and a glowing hat is drawn with improved transparency", mc.options.improvedTransparency().get()
        && mc.level.getEntitiesOfClass(TamedRat.class, mc.player.getBoundingBox().inflate(16), r -> r.getItemBySlot(EquipmentSlot.CHEST).is(RatsItemRegistry.RAT_UPGRADE_IDOL.get())).size() == 1, "");
    });
    at(t += 5, mc -> {
      mc.options.improvedTransparency().set(false);
    });
    ClientScene.bugEnd(t + 20);
  }

  /**
   * CurseForge (ripplingcurrent): "the rats are harvesting wheat (but aren't getting materials from it) and the rats set
   * to gather refuse to work". As a player does it: a rat of its own (AI on), the cheese staff selects it and is used on a
   * chest (the staff screen's deposit button), then the command is chosen with the arrows of the rat's screen. HARVEST:
   * ripe wheat on farmland round a water block; GATHER: wheat broken by hand lying on the ground. Either must end up in
   * the chest.
   */
  private static int workSteps(int t, RatCommand command) {
    BlockPos[] chest = new BlockPos[1];
    int[] rat = new int[1];
    at(t += 5, mc -> server(mc, p -> {
      var level = p.level();
      BlockPos stage = ClientScene.stage;
      for (BlockPos pos : BlockPos.betweenClosed(stage.offset(-2, 0, -2), stage.offset(9, 4, 10))) {
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
      }
      for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(stage).inflate(20), e -> !(e instanceof net.minecraft.world.entity.player.Player))) e.discard();
      for (int x = 5; x <= 7; x++) {
        for (int z = 1; z <= 3; z++) {
          BlockPos soil = stage.offset(x, -1, z);
          if (x == 6 && z == 2) {
            level.setBlockAndUpdate(soil, Blocks.WATER.defaultBlockState());
          } else {
            level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(soil.above(), ((CropBlock) Blocks.WHEAT).getStateForAge(command == RatCommand.HARVEST ? 7 : 0));
          }
        }
      }
      if (command == RatCommand.GATHER) {
        // a player broke ripe wheat a few blocks away: its drops lie on the stone
        BlockPos crop = stage.offset(3, 0, 6);
        level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        level.destroyBlock(crop, true);
        level.setBlockAndUpdate(crop.below(), Blocks.STONE.defaultBlockState());
      }
      chest[0] = stage.offset(1, 0, 4);
      level.setBlockAndUpdate(chest[0], Blocks.CHEST.defaultBlockState());
      TamedRat r = ClientScene.bugRat(p, 2.5, 0, 1.5, ItemStack.EMPTY);
      r.setNoAi(false);
      r.setCommand(RatCommand.SIT);
      rat[0] = r.getId();
      p.setGameMode(GameType.SURVIVAL);
      p.getInventory().clearContent();
      p.getInventory().setSelectedSlot(0);
      p.getInventory().setItem(0, new ItemStack(RatsItemRegistry.CHEESE_STICK.get()));
      ClientScene.bugLook(p, 1.5, 0, -0.5, 1.5, 0, 4.5);
    }));
    at(t += 20, mc -> {
      // the client picks the hotbar slot (the server's choice alone is not sent back; the last step left 8 selected)
      mc.player.getInventory().setSelectedSlot(0);
      var r = mc.level.getEntity(rat[0]);
      check(command + ": the staff selects the rat", r != null && mc.gameMode.interact(mc.player, r, new net.minecraft.world.phys.EntityHitResult(r), InteractionHand.MAIN_HAND).consumesAction(), r);
    });
    at(t += 10, mc -> {
      var hit = new BlockHitResult(Vec3.atCenterOf(chest[0]).add(0, 0.5, 0), Direction.UP, chest[0], false);
      mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    });
    at(t += 15, mc -> {
      boolean screen = mc.gui.screen() instanceof com.github.alexthe666.rats.client.gui.CheeseStaffScreen;
      check(command + ": the staff on the chest opens the staff screen", screen, mc.gui.screen());
      if (screen) {
        mc.gui.screen().children().stream().filter(c -> c instanceof Button).map(c -> (Button) c).findFirst().ifPresent(b -> b.onPress(ENTER));
      }
    });
    // an empty hand opens the rat's screen; the arrows pick the command, the middle button sets it
    at(t += 10, mc -> {
      mc.gui.setScreen(null);
      server(mc, p -> p.getInventory().setItem(8, ItemStack.EMPTY));
      mc.player.getInventory().setSelectedSlot(8);
    });
    at(t += 5, mc -> {
      var r = mc.level.getEntity(rat[0]);
      var result = r == null ? null : mc.gameMode.interact(mc.player, r, new net.minecraft.world.phys.EntityHitResult(r), InteractionHand.MAIN_HAND);
      com.github.alexthe666.rats.RatsMod.LOGGER.info("[scene] {}: empty hand on the rat: {} (hand {}, screen {})", command, result, mc.player.getMainHandItem(), mc.gui.screen());
    });
    at(t += 15, mc -> {
      boolean screen = mc.gui.screen() instanceof com.github.alexthe666.rats.client.gui.RatScreen;
      check(command + ": the rat's screen opens", screen, mc.gui.screen());
      if (screen) {
        try {
          var field = com.github.alexthe666.rats.client.gui.RatScreen.class.getDeclaredField("currentDisplayCommand");
          field.setAccessible(true);
          var next = mc.gui.screen().children().stream().filter(c -> c instanceof com.github.alexthe666.rats.client.gui.ChangeCommandButton).map(c -> (Button) c).toList().get(1);
          for (int k = 0; k < RatCommand.values().length && field.getInt(mc.gui.screen()) != command.ordinal(); k++) next.onPress(ENTER);
          mc.gui.screen().children().stream().filter(c -> c instanceof com.github.alexthe666.rats.client.gui.CommandPressButton).map(c -> (Button) c).findFirst().ifPresent(b -> b.onPress(ENTER));
        } catch (ReflectiveOperationException e) {
          check(command + ": the command buttons", false, e);
        }
      }
    });
    at(t += 10, mc -> mc.player.closeContainer());
    at(t += 10, mc -> server(mc, p -> {
      var r = (TamedRat) p.level().getEntity(rat[0]);
      check(command + ": the server's rat has the command and the chest as its deposit point", r != null && r.getCommand() == command
        && r.getDepositPos().map(g -> g.pos().equals(chest[0])).orElse(false), r == null ? null : r.getCommand() + " " + r.getDepositPos());
    }));
    at(t += 700, mc -> shot(mc, "report_work_" + command.name().toLowerCase()));
    at(t += 1, mc -> server(mc, p -> {
      var be = p.level().getBlockEntity(chest[0]) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c ? c : null;
      java.util.List<ItemStack> in = new java.util.ArrayList<>();
      if (be != null) for (int i = 0; i < be.getContainerSize(); i++) if (!be.getItem(i).isEmpty()) in.add(be.getItem(i));
      var r = (TamedRat) p.level().getEntity(rat[0]);
      check(command + ": the rat brought wheat into the chest", in.stream().anyMatch(s -> s.is(Items.WHEAT)),
        "chest " + in + ", rat " + (r == null ? null : r.getCommand() + " at " + r.blockPosition() + " hand " + r.getMainHandItem() + " sitting " + r.isOrderedToSit()
        + " canMove " + r.canMove()) + ", items " + p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(ClientScene.stage).inflate(20)).stream()
        .map(i -> i.getItem() + "@" + i.blockPosition()).toList());
    }));
    return t + 10;
  }

  private static TamedRat rat(Minecraft mc) {
    return mc.level.getEntity(ratId) instanceof TamedRat rat ? rat : null;
  }

  /** The server's rat, read from the client thread (a check, no writes) */
  private static boolean serverHas(Minecraft mc, Item hat, Item upgrade) {
    var level = mc.getSingleplayerServer().getLevel(mc.level.dimension());
    return level != null && level.getEntity(ratId) instanceof TamedRat rat && rat.getItemBySlot(EquipmentSlot.HEAD).is(hat) && rat.getItemBySlot(EquipmentSlot.CHEST).is(upgrade);
  }

  private static void click(Minecraft mc, int slot) {
    mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
  }
}
