package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.TinkersCataclysm;
import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.modifiers.LavaWalkerModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Server-side Lava Walker in the style of Cataclysm 1.18.2's Ignitium boots: while the wearer is on the ground, the
 * lava sources around their feet are turned into Cataclysm's melting netherrack. Those are real blocks broadcast to
 * every client, so the vanilla client uses its normal solid-block collision and movement prediction: the wearer
 * stands on top of the lava, is not slowed by lava drag, can jump normally and never sits inside the fluid.
 *
 * <p>This is the 1.18.2 Cataclysm mechanism (see {@code ServerEventHandler#onLivingUpdateEvent}): only source lava
 * (LiquidBlock LEVEL 0) with air above, inside a radius of 4 blocks around the feet, and only where the new block
 * can survive and is unobstructed. Each placed block is scheduled to melt after 60-120 ticks exactly like the
 * original; melting netherrack also has random ticks enabled in Cataclysm, so the shelf melts back into lava on its
 * own and no per-player state or cleanup list is needed. Other players see the same temporary shelf in the shared
 * world, just as they do with Cataclysm's boots.
 */
public final class LavaWalkerManager {
    public static final ResourceLocation MELTING_NETHERRACK_ID = new ResourceLocation("cataclysm", "melting_netherrack");

    private static boolean warnedMissingBlock;

    private LavaWalkerManager() {}

    /** Current conversion radius in blocks (config-backed; Cataclysm 1.18.2 uses 4). */
    public static int transformRadius() {
        return TCConfig.LAVA_WALKER_TRANSFORM_RADIUS.get();
    }

    public static int meltDelayMinTicks() {
        return Math.min(TCConfig.LAVA_WALKER_MELT_DELAY_MIN_TICKS.get(), TCConfig.LAVA_WALKER_MELT_DELAY_MAX_TICKS.get());
    }

    public static int meltDelayMaxTicks() {
        return Math.max(TCConfig.LAVA_WALKER_MELT_DELAY_MIN_TICKS.get(), TCConfig.LAVA_WALKER_MELT_DELAY_MAX_TICKS.get());
    }

    /**
     * Called at the end of each player tick. Mirrors Cataclysm 1.18.2's server-side event: the wearer must actually be
     * standing on something (not sneaking/flying: covered by {@link LavaWalkerModifier#isActive(Player)}), and only
     * then are the lava sources at the feet layer converted into the walkable shelf.
     */
    public static void tick(Player player) {
        if (!(player.level instanceof ServerLevel level)) return;
        if (!LavaWalkerModifier.isActive(player) || !player.isOnGround()) return;
        Block melting = meltingNetherrack();
        if (melting == null) return;
        BlockState shelf = melting.defaultBlockState();

        // Read the stored position fields directly (getX/getBlockX) instead of the overridable position()/blockPosition()
        // accessors: Forge's FakePlayer returns (0, 0, 0) from those accessors, which would make the self-test convert
        // blocks around the world origin. Real ServerPlayers are unaffected.
        int centerX = player.getBlockX();
        int centerY = player.getBlockY();
        int centerZ = player.getBlockZ();
        Vec3 centerPos = new Vec3(player.getX(), player.getY(), player.getZ());
        int feetY = centerY - 1;
        int radius = transformRadius();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos pos = new BlockPos(centerX + dx, feetY, centerZ + dz);
                // Same circular test Cataclysm uses: block centre within 4 blocks of the player position.
                if (!pos.closerToCenterThan(centerPos, radius)) continue;
                // The melting netherrack has to be placed into the feet-block layer and must not replace anything above.
                if (!level.getBlockState(pos.above()).isAir()) continue;
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() != Blocks.LAVA || state.getValue(LiquidBlock.LEVEL) != 0) continue;
                if (state.getMaterial() != Material.LAVA) continue;
                if (!shelf.canSurvive(level, pos)) continue;
                if (!level.isUnobstructed(shelf, pos, CollisionContext.empty())) continue;
                if (ForgeEventFactory.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, pos), Direction.UP)) continue;
                level.setBlockAndUpdate(pos, shelf);
                level.scheduleTick(pos, melting, Mth.nextInt(level.random, meltDelayMinTicks(), meltDelayMaxTicks()));
            }
        }
    }

    /** Cataclysm's melting netherrack block, or null when the installed Cataclysm does not register it. */
    public static Block meltingNetherrack() {
        Block block = ForgeRegistries.BLOCKS.getValue(MELTING_NETHERRACK_ID);
        if (block == null || block == Blocks.AIR) {
            if (!warnedMissingBlock) {
                warnedMissingBlock = true;
                TinkersCataclysm.LOGGER.warn("Lava Walker: {} is not registered; the lava-to-melting-netherrack shelf is disabled", MELTING_NETHERRACK_ID);
            }
            return null;
        }
        return block;
    }

    /** True while the worn boots should ignore lava damage; sneaking explicitly opts back into normal lava behavior. */
    public static boolean isProtected(Player player) {
        return LavaWalkerModifier.isActive(player);
    }
}
