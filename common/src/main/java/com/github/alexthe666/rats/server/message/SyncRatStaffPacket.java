package com.github.alexthe666.rats.server.message;

import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerPlayer;
import com.github.alexthe666.rats.RatsMod;
import dev.vladeezyy.rats.platform.PacketContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.github.alexthe666.rats.RatConfig;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;


public record SyncRatStaffPacket(int entityId, long pos, int facing, int control, int extraData) implements CustomPacketPayload {

	public static final Type<SyncRatStaffPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RatsMod.MODID, "sync_rat_staff"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SyncRatStaffPacket> CODEC = StreamCodec.of((buf, packet) -> encode(packet, buf), SyncRatStaffPacket::decode);

	@Override
	public Type<SyncRatStaffPacket> type() {
		return TYPE;
	}


	public SyncRatStaffPacket(int entityId, BlockPos pos, Direction facing, int control) {
		this(entityId, pos.asLong(), facing.ordinal(), control, 0);
	}

	public SyncRatStaffPacket(int entityId, BlockPos pos, Direction facing, int control, int extraData) {
		this(entityId, pos.asLong(), facing.ordinal(), control, extraData);
	}

	public static SyncRatStaffPacket decode(RegistryFriendlyByteBuf buf) {
		return new SyncRatStaffPacket(buf.readInt(), buf.readLong(), buf.readInt(), buf.readInt(), buf.readInt());
	}

	public static void encode(SyncRatStaffPacket packet, RegistryFriendlyByteBuf buf) {
		buf.writeInt(packet.entityId());
		buf.writeLong(packet.pos());
		buf.writeInt(packet.facing());
		buf.writeInt(packet.control());
		buf.writeInt(packet.extraData());
	}

	public static class Handler {
		public static void handle(SyncRatStaffPacket packet, PacketContext context) {
			context.enqueueWork(() -> {
				Player player = ((ServerPlayer) context.player());
				if (player != null) {
					TamedRat rat = RatsNetworkHandler.ownedRat(player, packet.entityId());
					if (rat != null) {
						switch (packet.control) {
							case 0 -> {//deposit
								rat.setDepositPos(GlobalPos.of(player.level().dimension(), BlockPos.of(packet.pos())));
								rat.depositFacing = Direction.from3DDataValue(packet.facing());
							}
							case 1 -> {//pickup
								rat.setPickupPos(GlobalPos.of(player.level().dimension(), BlockPos.of(packet.pos())));
								rat.pickupFacing = Direction.from3DDataValue(packet.facing());
							}
							case 2 ->//set homepoint
								rat.setHomePoint(GlobalPos.of(player.level().dimension(), BlockPos.of(packet.pos())));
							case 3 ->//detach homepoint
								rat.setHomePoint(null);
							case 4 ->//set radius home point
								rat.setRadiusCenter(GlobalPos.of(player.level().dimension(), BlockPos.of(packet.pos())));
							case 5 ->//set radius scale
								rat.setRadius(Mth.clamp(packet.extraData(), 1, RatConfig.maxRatRadius));
							case 6 -> {//reset radius
								rat.setRadiusCenter(null);
								rat.setRadius(RatConfig.defaultRatRadius);
							}
							case 7 -> { //reset deposit and pickup
								rat.setPickupPos(null);
								rat.setDepositPos(null);
							}
						}
					}
				}
			});
		}
	}
}
