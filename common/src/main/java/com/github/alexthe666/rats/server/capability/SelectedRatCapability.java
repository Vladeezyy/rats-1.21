package com.github.alexthe666.rats.server.capability;

import java.lang.ref.WeakReference;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.github.alexthe666.rats.server.message.RatsNetworkHandler;
import com.github.alexthe666.rats.server.message.UpdateSelectedRatPacket;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public class SelectedRatCapability {

	// weak: the map in SelectedRats is keyed by the player, a strong reference here kept every player object that ever
	// joined, its rat and their level
	private WeakReference<Player> host = new WeakReference<>(null);
	private WeakReference<TamedRat> rat = new WeakReference<>(null);


	public void setPlayer(Player player) {
		this.host = new WeakReference<>(player);
	}


	public void clearSelectedRat() {
		this.rat.clear();
	}

	@Nullable

	public TamedRat getSelectedRat() {
		TamedRat selected = this.rat.get();
		return selected == null || selected.isRemoved() ? null : selected;
	}


	public void setSelectedRat(@Nullable TamedRat rat) {
		this.rat = new WeakReference<>(rat);
		this.sendPacket();
	}

	private void sendPacket() {
		Player player = this.host.get();
		if (player != null && !player.level().isClientSide()) {
			RatsNetworkHandler.toTrackingAndSelf(player, new UpdateSelectedRatPacket(player, this));
		}
	}
}
