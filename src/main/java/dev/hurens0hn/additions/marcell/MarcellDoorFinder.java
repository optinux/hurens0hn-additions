package dev.hurens0hn.additions.marcell;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;

/**
 * Spatial helper for finding the nearest closed valid door, determining its "outside"
 * standing position away from a phone block, and finding fallback doorless spawn spots.
 */
public final class MarcellDoorFinder {
    private MarcellDoorFinder() {
    }

    public record DoorMatch(BlockPos lowerDoorPos, Direction outsideDirection, BlockPos outsideStandPos) {
    }

    public record DoorSearchResult(@Nullable DoorMatch match, boolean foundDoorButBusy, boolean foundDoorNoSpace) {
    }

    public static DoorSearchResult findNearestValidDoor(
            ServerWorld world,
            BlockPos center,
            @Nullable BlockPos referencePos,
            int radius,
            boolean allowIronDoors,
            @Nullable Predicate<BlockPos> isDoorBusy
    ) {
        int minY = Math.max(world.getBottomY(), center.getY() - Math.min(8, radius));
        int maxY = Math.min(world.getTopYInclusive() - 1, center.getY() + Math.min(8, radius));
        int minX = center.getX() - radius;
        int maxX = center.getX() + radius;
        int minZ = center.getZ() - radius;
        int maxZ = center.getZ() + radius;
        double maxDistSq = (double) radius * radius;

        Set<BlockPos> seenDoors = new HashSet<>();
        List<BlockPos> candidates = new ArrayList<>();

        for (BlockPos pos : BlockPos.iterate(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (!world.isPosLoaded(pos)) {
                continue;
            }
            BlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock door)) {
                continue;
            }
            BlockPos lowerPos = state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.down() : pos.toImmutable();
            if (!seenDoors.add(lowerPos)) {
                continue;
            }
            if (lowerPos.getSquaredDistance(center) > maxDistSq) {
                continue;
            }
            BlockState lowerState = pos.equals(lowerPos) ? state : world.getBlockState(lowerPos);
            if (!(lowerState.getBlock() instanceof DoorBlock) || lowerState.get(DoorBlock.OPEN)) {
                continue;
            }
            if (!allowIronDoors && !door.getBlockSetType().canOpenByHand()) {
                continue;
            }
            candidates.add(lowerPos);
        }

        candidates.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(center)));

        boolean sawBusy = false;
        boolean sawNoSpace = false;
        for (BlockPos lowerPos : candidates) {
            if (isDoorBusy != null && isDoorBusy.test(lowerPos)) {
                sawBusy = true;
                continue;
            }
            BlockState lowerState = world.getBlockState(lowerPos);
            Direction outDir = determineOutsideDirection(world, lowerPos, lowerState, referencePos);
            BlockPos standPos = findStandingPosOutside(world, lowerPos, outDir);
            if (standPos != null) {
                return new DoorSearchResult(new DoorMatch(lowerPos, outDir, standPos), false, false);
            }
            sawNoSpace = true;
        }
        return new DoorSearchResult(null, sawBusy, sawNoSpace);
    }

    public static Direction determineOutsideDirection(
            ServerWorld world,
            BlockPos lowerDoorPos,
            BlockState lowerDoorState,
            @Nullable BlockPos referencePos
    ) {
        Direction facing = lowerDoorState.get(DoorBlock.FACING);
        if (facing.getAxis().isVertical()) {
            facing = Direction.NORTH;
        }
        BlockPos sideA = lowerDoorPos.offset(facing);
        BlockPos sideB = lowerDoorPos.offset(facing.getOpposite());

        if (referencePos != null) {
            return sideA.getSquaredDistance(referencePos) >= sideB.getSquaredDistance(referencePos)
                    ? facing
                    : facing.getOpposite();
        }
        boolean skyA = world.isSkyVisible(sideA.up());
        boolean skyB = world.isSkyVisible(sideB.up());
        if (skyA != skyB) {
            return skyA ? facing : facing.getOpposite();
        }
        return facing.getOpposite();
    }

    @Nullable
    public static BlockPos findStandingPosOutside(ServerWorld world, BlockPos lowerDoorPos, Direction outsideDir) {
        Direction sideRight = outsideDir.rotateYClockwise();
        int[] outDistances = {1, 2};
        int[] lateralOffsets = {0, 1, -1};
        int[] verticalOffsets = {0, 1, -1};

        for (int out : outDistances) {
            for (int dy : verticalOffsets) {
                for (int lat : lateralOffsets) {
                    if (out == 2 && Math.abs(lat) > 0 && dy != 0) {
                        continue;
                    }
                    BlockPos candidate = lowerDoorPos
                            .offset(outsideDir, out)
                            .offset(sideRight, lat)
                            .up(dy);
                    if (isValidStandingSpot(world, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    public static BlockPos findDoorlessSpawnPos(ServerWorld world, ServerPlayerEntity target) {
        Vec3d look = target.getRotationVector();
        double hx = look.x;
        double hz = look.z;
        double hLen = Math.hypot(hx, hz);
        if (hLen < 1.0e-4) {
            float yawRad = target.getYaw() * ((float) Math.PI / 180.0f);
            hx = -MathHelper.sin(yawRad);
            hz = MathHelper.cos(yawRad);
        } else {
            hx /= hLen;
            hz /= hLen;
        }

        double[] angles = {0.0, 0.4, -0.4, 0.85, -0.85, 1.4, -1.4, Math.PI};
        int[] distances = {7, 6, 8};

        for (double ang : angles) {
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            double dx = hx * cos - hz * sin;
            double dz = hx * sin + hz * cos;
            for (int dist : distances) {
                int x = MathHelper.floor(target.getX() + dx * dist);
                int z = MathHelper.floor(target.getZ() + dz * dist);
                if (!world.isChunkLoaded(ChunkPos.toLong(x >> 4, z >> 4))) {
                    continue;
                }
                int baseY = MathHelper.floor(target.getY());
                for (int dy = 0; Math.abs(dy) <= 5; dy = (dy <= 0 ? 1 - dy : -dy)) {
                    BlockPos candidate = new BlockPos(x, baseY + dy, z);
                    if (isValidStandingSpot(world, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    public static boolean isValidStandingSpot(ServerWorld world, BlockPos feetPos) {
        if (feetPos.getY() <= world.getBottomY() || feetPos.getY() >= world.getTopYInclusive()) {
            return false;
        }
        if (!world.isChunkLoaded(ChunkPos.toLong(feetPos.getX() >> 4, feetPos.getZ() >> 4))) {
            return false;
        }
        BlockPos floor = feetPos.down();
        if (world.getBlockState(floor).getCollisionShape(world, floor).isEmpty()) {
            return false;
        }
        if (!world.getFluidState(feetPos).isEmpty() || !world.getFluidState(feetPos.up()).isEmpty()) {
            return false;
        }
        return world.getBlockState(feetPos).getCollisionShape(world, feetPos).isEmpty()
                && world.getBlockState(feetPos.up()).getCollisionShape(world, feetPos.up()).isEmpty();
    }
}
