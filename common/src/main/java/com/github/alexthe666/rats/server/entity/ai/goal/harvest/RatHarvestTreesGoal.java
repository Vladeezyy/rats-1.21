package com.github.alexthe666.rats.server.entity.ai.goal.harvest;

import com.github.alexthe666.rats.registry.RatsItemRegistry;
import com.github.alexthe666.rats.server.entity.rat.TamedRat;
import com.github.alexthe666.rats.server.misc.RatTreeUtils;
import com.github.alexthe666.rats.server.misc.RatUpgradeUtils;
import com.github.alexthe666.rats.server.misc.RatUtils;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

public class RatHarvestTreesGoal extends BaseRatHarvestGoal {
	private final TamedRat rat;
	private int breakingTime;
	private int previousBreakProgress;
	private int treeSize;
	private List<BlockPos> stumpBlocks;
	@Nullable
	private Block sapling;

	public RatHarvestTreesGoal(TamedRat rat) {
		super(rat);
		this.rat = rat;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (!super.canUse() || !this.checkTheBasics(this.rat.getDepositPos().isPresent(), this.rat.getDepositPos().isPresent())) {
			return false;
		}
		this.resetTarget();
		return this.getTargetBlock() != null;
	}

	private void resetTarget() {
		Level level = this.rat.level();
		this.unreachable.values().removeIf(until -> until <= this.rat.tickCount);
		int radius = this.rat.getRadius();
		BlockPos center = this.rat.getSearchCenter();
		// the tree bases in one cheap pass, then the nearest first (the original took them in scan order and searched a
		// path to each until one was reachable)
		List<BlockPos> bases = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
			if (RatTreeUtils.isTreeLog(level.getBlockState(pos)) && level.getBlockState(pos.below()).is(BlockTags.DIRT) && this.unreachable.getOrDefault(pos, 0) <= this.rat.tickCount) {
				bases.add(pos.immutable());
			}
		}
		bases.sort(this.getTargetSorter());
		for (BlockPos pos : bases) {
			this.treeSize = RatTreeUtils.calculateLogAmount(level, pos);
			// the top of the canopy stays with this goal: the shared map of the original only lost the trees that were
			// felled (it grew with every trunk looked at) and another rat could remove the entry this one needed
			Integer top = RatTreeUtils.highestleaf.remove(pos);
			if (this.treeSize > 0 && top != null) {
				Path path = this.rat.getNavigation().createPath(this.getOffsetToAirPos(pos), 1);
				if (path != null && path.canReach() && RatUtils.canRatBreakBlock(level, pos, this.rat)) {
					this.highestLeaf = top;
					this.setTargetBlock(pos);
					this.searched(true);
					return;
				}
			}
		}
		this.searched(false);
	}

	private int highestLeaf;
	private final com.github.alexthe666.rats.server.entity.ai.goal.ProgressWatch progress = new com.github.alexthe666.rats.server.entity.ai.goal.ProgressWatch();
	/** trees given up on, until the rat's tick count */
	private final java.util.Map<BlockPos, Integer> unreachable = new java.util.HashMap<>();

	@Override
	public void start() {
		super.start();
		this.progress.reset();
		this.stumpBlocks = RatTreeUtils.getAllStumpBlocks(this.rat.level(), this.getTargetBlock(), this.rat.level().getBlockState(this.getTargetBlock()));
	}

	@Override
	public boolean canContinueToUse() {
		return this.checkTheBasics(false, true) && this.getTargetBlock() != null;
	}

	@Override
	public void stop() {
		// the cracks of a tree that was not finished
		this.rat.level().destroyBlockProgress(this.rat.getId(), this.rat.blockPosition(), -1);
		this.breakingTime = 0;
		this.previousBreakProgress = -1;
		super.stop();
		this.rat.crafting = false;
		this.sapling = null;
	}

	@Nullable
	public BlockPos getOffsetToAirPos(@Nullable BlockPos pos) {
		if (pos != null) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos offsetPos = pos.relative(direction);
				if (this.rat.level().isEmptyBlock(offsetPos) || !this.rat.level().getBlockState(offsetPos).canOcclude()) {
					return offsetPos;
				}
			}
		}
		return pos;
	}

	@Override
	public void tick() {
		BlockPos offsetToAirPos = this.getOffsetToAirPos(this.getTargetBlock());
		this.rat.getLookControl().setLookAt(net.minecraft.world.phys.Vec3.atCenterOf(this.getTargetBlock()));
		this.rat.getNavigation().moveTo(offsetToAirPos.getX() + 0.5D, offsetToAirPos.getY(), offsetToAirPos.getZ() + 0.5D, 1.25D);
		if (RatTreeUtils.isTreeLog(this.rat.level().getBlockState(this.getTargetBlock()))) {
			double distance = this.rat.getRatDistanceCenterSq(this.getTargetBlock().getX(), this.getTargetBlock().getY(), this.getTargetBlock().getZ());
			// #818: a tree the rat cannot get to: give up after 5 seconds and skip it for a minute
			if (distance >= this.rat.getRatHarvestDistance(0.0D) && this.progress.stuck(Math.sqrt(distance))) {
				this.unreachable.put(this.getTargetBlock().immutable(), this.rat.tickCount + 1200);
				this.stop();
				return;
			}
			if (distance < this.rat.getRatHarvestDistance(0.0D)) {
				this.progress.reset();
				this.rat.level().broadcastEntityEvent(this.rat, (byte) 85);
				this.rat.crafting = true;
				if (distance < this.rat.getRatHarvestDistance(-1.0D)) {
					this.rat.setDeltaMovement(Vec3.ZERO);
					this.rat.getNavigation().stop();
				}
				this.breakingTime++;
				int i = (int) ((float) this.breakingTime / 160.0F * 10.0F);
				if (breakingTime % 10 == 0) {
					this.rat.playSound(SoundEvents.WOOD.hitSound().get().value(), 1, 1);
					this.rat.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.5F);
				}
				if (i != this.previousBreakProgress) {
					this.rat.level().destroyBlockProgress(this.rat.getId(), this.getTargetBlock(), i);
					this.previousBreakProgress = i;
				}
				if (this.breakingTime >= 160) {
					this.rat.level().broadcastEntityEvent(this.rat, (byte) 86);
					this.rat.playSound(SoundEvents.WOOD.breakSound().get().value(), 1, 1);
					this.breakingTime = 0;
					this.previousBreakProgress = -1;
					this.fellTree();
					if (!this.stumpBlocks.isEmpty() && this.sapling != null && RatUpgradeUtils.hasUpgrade(this.rat, RatsItemRegistry.RAT_UPGRADE_REPLANTER.get())) {
						this.stumpBlocks.forEach(pos -> {
							if (RatUtils.canRatPlaceBlock(this.rat.level(), pos, this.rat)) {
								this.rat.level().setBlockAndUpdate(pos, this.sapling.defaultBlockState());
							}
						});
					}
					this.stop();
				}
			}
		} else {
			this.stop();
		}
	}

	private void fellTree() {
		Level level = this.rat.level();
		BlockPos base = this.getTargetBlock();
		BlockState baseBlock = level.getBlockState(base);
		List<BlockPos> logsToKill = RatTreeUtils.getLogsToBreak(level, base, new ArrayList<>(), level.getBlockState(base));
		for (BlockPos logpos : logsToKill) {
			if (RatUtils.canRatBreakBlock(this.rat.level(), logpos, this.rat)) {
				level.destroyBlock(logpos, true);
			}
		}
		this.handleLeafRemoval(level, base, baseBlock, logsToKill, this.treeSize);
	}

	private void handleLeafRemoval(Level level, BlockPos base, BlockState baseBlock, List<BlockPos> logstobreak, int logCount) {
		// one pass over the crown (the original went over it once per felled log, and tried every leaf against every log)
		Set<BlockPos> leaves = new LinkedHashSet<>();
		BlockState leafblock = null;
		int highest = Integer.MIN_VALUE;
		for (BlockPos logpos : logstobreak) {
			BlockState above = level.getBlockState(logpos.above());
			if (logpos.getY() > highest && RatTreeUtils.isTreeLeaf(above)) {
				highest = logpos.getY();
				leafblock = above;
			}
		}
		if (leafblock == null) {
			return;
		}

		// logs left standing (another tree): their leaves stay
		List<BlockPos> logs = new ArrayList<>();
		for (BlockPos next : BlockPos.betweenClosed(base.getX() - 8, base.getY(), base.getZ() - 8, base.getX() + 8, this.highestLeaf, base.getZ() + 8)) {
			BlockState nextblock = level.getBlockState(next);
			if (RatTreeUtils.isTreeLog(nextblock) && (nextblock.is(baseBlock.getBlock()) || RatTreeUtils.areEqualLogTypes(baseBlock, nextblock))) {
				logs.add(next.immutable());
			}
		}

		int h = RatTreeUtils.getHorizontalAndVerticalValue(logCount).getFirst();
		Set<BlockPos> leftoverleaves = new LinkedHashSet<>();
		for (BlockPos next : BlockPos.betweenClosed(base.getX() - h, base.getY(), base.getZ() - h, base.getX() + h, this.highestLeaf, base.getZ() + h)) {
			BlockState nextblock = level.getBlockState(next);
			if (!leafblock.is(nextblock.getBlock()) || !RatTreeUtils.isTreeLeaf(nextblock)) {
				continue;
			}
			boolean logclose = false;
			for (BlockPos log : logs) {
				if (log.closerThan(next, 3)) {
					logclose = true;
					break;
				}
			}
			(logclose ? leftoverleaves : leaves).add(next.immutable());
		}

		while (!leftoverleaves.isEmpty()) {
			BlockPos leftoverleaf = leftoverleaves.iterator().next();
			leftoverleaves.remove(leftoverleaf);
			Pair<Boolean, List<BlockPos>> connected = RatTreeUtils.isConnectedToLogs(level, leftoverleaf);
			for (BlockPos connectedpos : connected.getSecond()) {
				if (!connected.getFirst()) {
					leaves.add(connectedpos.immutable());
				}
				leftoverleaves.remove(connectedpos);
			}
		}

		for (BlockPos leafPos : leaves) {
			if (this.sapling == null && this.rat.level().getBlockState(leafPos).is(BlockTags.LEAVES)) {
				this.sapling = RatTreeUtils.getSaplingFromLeaves((ServerLevel) this.rat.level(), this.rat.level().getBlockState(leafPos).getBlock());
			}
			if (RatUtils.canRatBreakBlock(this.rat.level(), leafPos, this.rat)) {
				level.destroyBlock(leafPos, true);
			}
		}

	}
}
