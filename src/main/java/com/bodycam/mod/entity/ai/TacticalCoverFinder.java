package com.bodycam.mod.entity.ai;

import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.entity.TacticalGrenadeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tactical Wall & Block Cover Scanner:
 * Evaluates walkable blocks around an enemy soldier to locate genuine solid cover
 * that breaks Line-Of-Sight (crouch or full wall) from the player, ideally adjacent
 * to a peekable corner or low wall so the soldier can pop out, fire a burst, and duck back!
 */
public class TacticalCoverFinder {

    public record CoverSpot(BlockPos coverPos, BlockPos peekPos, int peekSide, boolean isHalfWall, double score) {}

    public static CoverSpot findBestCover(TacticalEnemyEntity soldier, LivingEntity threat,
                                          int searchRadius, boolean preferAdvance) {
        Level level = soldier.level();
        BlockPos origin = soldier.blockPosition();
        Vec3 threatEye = threat.getEyePosition();
        EnemyRole role = soldier.getRole();

        // Gather squadmates (for anti-clustering/flanking spread) and live grenades (danger avoidance)
        AABB scanBox = soldier.getBoundingBox().inflate(searchRadius + 6);
        List<TacticalEnemyEntity> squad = level.getEntitiesOfClass(TacticalEnemyEntity.class, scanBox,
                e -> e != soldier && e.isAlive());
        List<TacticalGrenadeEntity> grenades = level.getEntitiesOfClass(TacticalGrenadeEntity.class, scanBox,
                g -> g.getGrenadeType() == TacticalGrenadeEntity.TYPE_FRAG);

        CoverSpot best = null;
        double bestScore = -1e9;

        double prefMin = role.minPreferredRange;
        double prefMax = role.maxPreferredRange;
        double prefMid = (prefMin + prefMax) * 0.5;
        double curDistToThreat = soldier.position().distanceTo(threat.position());

        // Direction perpendicular to threat for checking left/right wall corners
        Vec3 toThreat = threat.position().subtract(soldier.position());
        Vec3 horizToThreat = new Vec3(toThreat.x, 0, toThreat.z);
        if (horizToThreat.lengthSqr() < 0.001) horizToThreat = new Vec3(0, 0, 1);
        horizToThreat = horizToThreat.normalize();
        Vec3 rightVec = new Vec3(-horizToThreat.z, 0, horizToThreat.x);

        for (int dx = -searchRadius; dx <= searchRadius; dx += 1) {
            for (int dz = -searchRadius; dz <= searchRadius; dz += 1) {
                if (dx * dx + dz * dz > searchRadius * searchRadius) continue;

                // Find valid walkable Y near soldier's height (-2..+2)
                BlockPos candidate = findWalkableY(level, origin.getX() + dx, origin.getY(), origin.getZ() + dz);
                if (candidate == null) continue;

                Vec3 candCenter = Vec3.atBottomCenterOf(candidate);
                double distThreat = candCenter.distanceTo(threat.position());
                if (distThreat < 3.0) continue; // Don't hug the player's face

                // Hard danger check: avoid live frag grenades!
                boolean nearGrenade = false;
                for (TacticalGrenadeEntity g : grenades) {
                    if (g.position().distanceToSqr(candCenter) < 42.0) {
                        nearGrenade = true;
                        break;
                    }
                }
                if (nearGrenade) continue;

                // Check solid cover at crouch height (y+0.95) and standing eye height (y+1.65)
                Vec3 crouchEye = candCenter.add(0, 0.95, 0);
                Vec3 standEye = candCenter.add(0, 1.65, 0);
                boolean crouchBlocked = isSightBlocked(level, crouchEye, threatEye);
                boolean standBlocked = isSightBlocked(level, standEye, threatEye);

                // Must have at least crouch-level cover behind a wall/block!
                if (!crouchBlocked) continue;

                // Verify there's actually a solid block adjacent toward the threat (feels like real cover!)
                BlockPos coverWallPos = BlockPos.containing(
                        candCenter.x + horizToThreat.x * 1.05,
                        candCenter.y + 0.4,
                        candCenter.z + horizToThreat.z * 1.05);
                boolean hasAdjacentWall = isSolidCoverBlock(level, coverWallPos);

                double score = 0.0;
                score += standBlocked ? 42.0 : 30.0; // Full wall slightly safer, half wall great too
                if (hasAdjacentWall) score += 26.0;

                // Determine peekability (either stand up over half-wall, OR lean/step 1 block left/right around corner!)
                BlockPos peekPos = candidate;
                int peekSide = 0; // 0 = stand over half-wall, -1 = left corner, +1 = right corner
                boolean isHalfWall = !standBlocked && crouchBlocked;

                if (isHalfWall) {
                    // Half-wall cover (sandbags / low concrete wall): crouch to hide, stand to shoot!
                    score += 34.0;
                } else {
                    // Full wall: check if stepping 1.2 blocks left or right gives clear line of fire!
                    BlockPos leftPos = findWalkableY(level,
                            (int) Math.floor(candCenter.x - rightVec.x * 1.25),
                            candidate.getY(),
                            (int) Math.floor(candCenter.z - rightVec.z * 1.25));
                    BlockPos rightPos = findWalkableY(level,
                            (int) Math.floor(candCenter.x + rightVec.x * 1.25),
                            candidate.getY(),
                            (int) Math.floor(candCenter.z + rightVec.z * 1.25));

                    boolean leftCanShoot = leftPos != null && !isSightBlocked(level, Vec3.atBottomCenterOf(leftPos).add(0, 1.55, 0), threatEye);
                    boolean rightCanShoot = rightPos != null && !isSightBlocked(level, Vec3.atBottomCenterOf(rightPos).add(0, 1.55, 0), threatEye);

                    if (leftCanShoot) {
                        peekPos = leftPos;
                        peekSide = -1;
                        score += 38.0; // Prime corner peek spot!
                    } else if (rightCanShoot) {
                        peekPos = rightPos;
                        peekSide = 1;
                        score += 38.0;
                    } else {
                        // Still usable as safe retreat/heal cover, just less offensive
                        score -= 10.0;
                    }
                }

                // Role preferred distance curve
                if (distThreat >= prefMin && distThreat <= prefMax) {
                    score += 24.0 - Math.abs(distThreat - prefMid) * 0.9;
                } else {
                    double excess = distThreat < prefMin ? (prefMin - distThreat) : (distThreat - prefMax);
                    score -= excess * 2.4;
                }

                // Bounding advance bonus (e.g. Shotgunner pushing closer from cover to cover!)
                if (preferAdvance && distThreat < curDistToThreat - 2.0 && distThreat >= prefMin) {
                    score += 18.0;
                }

                // Distance cost from soldier's current spot (prefer quick sprintable cover, avoid crossing open ground far)
                double moveDist = candCenter.distanceTo(soldier.position());
                score -= moveDist * 1.55;

                // Slight elevation bonus for RPG / Assault
                if ((role == EnemyRole.RPG || role == EnemyRole.ASSAULT) && candidate.getY() > threat.blockPosition().getY()) {
                    score += 8.0;
                }

                // Anti-clustering penalty: spread squad across different cover blocks!
                for (TacticalEnemyEntity mate : squad) {
                    double dMate = mate.position().distanceTo(candCenter);
                    if (dMate < 3.5) {
                        score -= (3.5 - dMate) * 14.0;
                    }
                }

                // Small random tiebreaker for natural flanking variety
                score += soldier.getRandom().nextDouble() * 3.5;

                if (score > bestScore) {
                    bestScore = score;
                    best = new CoverSpot(candidate, peekPos, peekSide, isHalfWall, score);
                }
            }
        }

        return best;
    }

    public static BlockPos findWalkableY(Level level, int x, int baseY, int z) {
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos p1 = new BlockPos(x, baseY + dy, z);
            if (isStandable(level, p1)) return p1;
            if (dy > 0) {
                BlockPos p2 = new BlockPos(x, baseY - dy, z);
                if (isStandable(level, p2)) return p2;
            }
        }
        return null;
    }

    public static boolean isStandable(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        return !below.getCollisionShape(level, pos.below()).isEmpty()
                && feet.getCollisionShape(level, pos).isEmpty()
                && head.getCollisionShape(level, pos.above()).isEmpty();
    }

    public static boolean isSolidCoverBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    public static boolean isSightBlocked(Level level, Vec3 from, Vec3 to) {
        BlockHitResult hit = level.clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return hit.getType() == HitResult.Type.BLOCK;
    }
}
