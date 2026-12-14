package dev.vladeezyy.rats.selftest;

import com.github.alexthe666.rats.RatsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Multiplayer check ({@code tools/nettest.sh}), inert unless {@code rats.scene} is {@code net}: the dev client joins
 * a dev dedicated server as an operator and plays like a player (here: gets the example block and places it, the
 * server confirms the block). Add the mod's multiplayer checks as more steps. Logs {@code [scene] CHECK/DONE}, quits.
 */
public final class NetScene {
  private static final boolean ENABLED = System.getProperty("rats.scene", "").equals("net");
  private static final int Y = 200;
  private static final BlockPos PLACE = new BlockPos(2, Y, 2);
  private static int tick, checks, failures;
  private static boolean joining;
  private static boolean quitting;

  static void check(String name, boolean ok, Object detail) {
    checks++;
    if (!ok) {
      failures++;
    }
    RatsMod.LOGGER.info("[scene] CHECK " + (ok ? "OK " : "FAIL ") + name + (ok ? "" : " (" + detail + ")"));
  }

  private static void command(Minecraft mc, String command) {
    mc.player.connection.sendCommand(command);
  }

  /** After every client tick (wired by the loader's test hooks) */
  public static void onClientTick() {
    if (!ENABLED) {
      return;
    }
    Minecraft mc = Minecraft.getInstance();
    if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
      mc.options.onboardAccessibility = false;
      mc.options.save();
      mc.gui.setScreen(new TitleScreen());
      return;
    }
    // 26.x ignores --quickPlayMultiplayer in the dev run (the client waits on the title screen): join from code
    if (!joining && mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) {
      joining = true;
      net.minecraft.client.gui.screens.ConnectScreen.startConnecting(mc.gui.screen(), mc,
        net.minecraft.client.multiplayer.resolver.ServerAddress.parseString("localhost:25565"),
        new net.minecraft.client.multiplayer.ServerData("Test server", "localhost:25565", net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null);
      return;
    }
    // kicked or the server went away: fail and quit instead of waiting on the screen until the script's timeout
    if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen && !quitting) {
      quitting = true;
      check("stayed connected to the server", false, "disconnected");
      done(mc);
      return;
    }
    if (quitting || mc.player == null || mc.getConnection() == null) {
      return;
    }
    mc.options.pauseOnLostFocus = false;
    mc.gui.toastManager().clear();
    tick++;
    try {
      step(mc);
    } catch (RuntimeException e) {
      check("net step at tick " + tick + " ran", false, e);
      RatsMod.LOGGER.error("[scene] net step failed", e);
    }
  }

  private static void step(Minecraft mc) {
    switch (tick) {
      case 40 -> {
        check("joined the dedicated server with the mod", mc.getSingleplayerServer() == null && mc.getConnection().getConnection().isConnected(), "no connection");
        command(mc, "time set day");
        command(mc, "gamerule doMobSpawning false");
        command(mc, "forceload add -4 -4 8 8");
      }
      case 50 -> {
        command(mc, "fill -4 " + (Y - 1) + " -4 8 " + (Y - 1) + " 8 minecraft:stone");
        command(mc, "fill -4 " + Y + " -4 8 " + (Y + 3) + " 8 minecraft:air");
        command(mc, "gamemode survival");
        command(mc, "tp @s 0.5 " + Y + " 0.5 -45 30");
        command(mc, "item replace entity @s weapon.mainhand with " + RatsMod.MODID + ":block_of_cheese");
      }
      // after the teleport the client needs a moment to get the chunks
      case 100 -> check("the item arrived in the hand", mc.player.getMainHandItem().is(com.github.alexthe666.rats.registry.RatsBlockRegistry.BLOCK_OF_CHEESE.get().asItem()), mc.player.getMainHandItem());
      case 105 -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
        new BlockHitResult(Vec3.atCenterOf(PLACE.below()).add(0, 0.5, 0), Direction.UP, PLACE.below(), false));
      case 125 -> check("the server confirmed the placed block", mc.level.getBlockState(PLACE).is(com.github.alexthe666.rats.registry.RatsBlockRegistry.BLOCK_OF_CHEESE.get()), mc.level.getBlockState(PLACE));
      case 130 -> {
        check("still connected", mc.getConnection() != null && mc.getConnection().getConnection().isConnected(), "");
        // CurseForge (zander123p, 13rednas): a hat and upgrades put in a rat's screen showed only after rejoining
        int[] uuid = net.minecraft.core.UUIDUtil.uuidToIntArray(mc.player.getUUID());
        command(mc, "summon " + RatsMod.MODID + ":tamed_rat 0.5 " + Y + " 2.5 {NoAI:1b,PersistenceRequired:1b,Owner:[I;" + uuid[0] + "," + uuid[1] + "," + uuid[2] + "," + uuid[3] + "]}");
        command(mc, "item replace entity @s hotbar.0 with " + RatsMod.MODID + ":top_hat");
        command(mc, "item replace entity @s hotbar.1 with " + RatsMod.MODID + ":rat_upgrade_god");
        mc.player.getInventory().setSelectedSlot(2);
      }
      case 160, 210 -> {
        var rat = rat(mc);
        check("the owned rat is there (" + tick + ")", rat != null && rat.isOwnedBy(mc.player), rat);
        if (rat != null) {
          mc.gameMode.interact(mc.player, rat, new net.minecraft.world.phys.EntityHitResult(rat), InteractionHand.MAIN_HAND);
        }
      }
      case 175 -> {
        check("the rat's screen opened", mc.gui.screen() instanceof com.github.alexthe666.rats.client.gui.RatScreen, mc.gui.screen());
        // hotbar 0 (menu slot 33) to the head slot (1), hotbar 1 (34) to the first upgrade slot (3)
        click(mc, 33);
        click(mc, 1);
        click(mc, 34);
        click(mc, 3);
      }
      case 225 -> {
        click(mc, 1);
        click(mc, 33);
        click(mc, 3);
        click(mc, 34);
      }
      case 180, 230 -> mc.player.closeContainer();
      case 200 -> {
        var rat = rat(mc);
        check("the client's rat shows the hat put in its screen", rat != null && rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(com.github.alexthe666.rats.registry.RatsItemRegistry.TOP_HAT.get()), rat == null ? null : rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
        check("the client's rat has the upgrade put in its screen", rat != null && rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_GOD.get()), rat == null ? null : rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
      }
      case 250 -> {
        var rat = rat(mc);
        check("the client's rat drops the hat taken out of its screen", rat != null && rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(), rat == null ? null : rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
        check("the client's rat loses the upgrade taken out of its screen", rat != null && rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(), rat == null ? null : rat.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
        check("the player got the hat and the upgrade back", mc.player.getInventory().getItem(0).is(com.github.alexthe666.rats.registry.RatsItemRegistry.TOP_HAT.get())
          && mc.player.getInventory().getItem(1).is(com.github.alexthe666.rats.registry.RatsItemRegistry.RAT_UPGRADE_GOD.get()), mc.player.getInventory().getItem(0) + ", " + mc.player.getInventory().getItem(1));
      }
      case 260 -> {
        quitting = true;
        done(mc);
      }
      default -> {
      }
    }
  }

  private static com.github.alexthe666.rats.server.entity.rat.TamedRat rat(Minecraft mc) {
    return mc.level.getEntitiesOfClass(com.github.alexthe666.rats.server.entity.rat.TamedRat.class, mc.player.getBoundingBox().inflate(16)).stream().findFirst().orElse(null);
  }

  private static void click(Minecraft mc, int slot) {
    mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player);
  }

  private static void done(Minecraft mc) {
    RatsMod.LOGGER.info("[scene] DONE " + (checks - failures) + "/" + checks + (failures == 0 ? " passed" : " (" + failures + " failed)"));
    mc.disconnectWithSavingScreen();
    mc.stop();
  }
}
