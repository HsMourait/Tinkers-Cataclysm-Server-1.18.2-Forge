package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.LavaWalkerModifier;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/**
 * Server-authoritative lava-surface walking. Instead of changing blocks on the client, the server corrects only the
 * player's Y position when it falls below the lava surface, preserving horizontal velocity and client rotation. The
 * client keeps predicting movement; no blocks in the shared world are changed, so nothing can leak into an unload,
 * a logout or a crash. The correction is absolute-Y with relative X/Z, so the client keeps its own horizontal motion.
 */
public final class LavaWalkerManager {
    public static final int NO_SUPPORT = Integer.MIN_VALUE;
    private static final int MAX_SEARCH_DOWN = 32;
    private static final EnumSet<ClientboundPlayerPositionPacket.RelativeArgument> KEEP_HORIZONTAL_AND_ROTATION =
            EnumSet.of(ClientboundPlayerPositionPacket.RelativeArgument.X, ClientboundPlayerPositionPacket.RelativeArgument.Z,
                    ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT, ClientboundPlayerPositionPacket.RelativeArgument.X_ROT);

    private LavaWalkerManager() {}

    /** Called at the end of each player tick. Keeps an active wearer at the top of the lava column beneath them. */
    public static void tick(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.connection == null) return;
        if (!LavaWalkerModifier.isActive(serverPlayer)) return;
        int supportY = findLavaSupportY(serverPlayer);
        if (supportY == NO_SUPPORT) return;
        double surfaceTop = supportY + 1.0D;
        if (serverPlayer.getY() >= surfaceTop - 0.001D) return;
        // X/Z are sent relative with zero delta so the client-owned walking direction and horizontal momentum survive.
        // Y is absolute and zeroes only downward velocity, leaving the standard jump key free to leave the surface.
        serverPlayer.connection.teleport(serverPlayer.getX(), surfaceTop, serverPlayer.getZ(),
                serverPlayer.getYRot(), serverPlayer.getXRot(), KEEP_HORIZONTAL_AND_ROTATION);
        serverPlayer.setDeltaMovement(serverPlayer.getDeltaMovement().x, 0.0D, serverPlayer.getDeltaMovement().z);
        serverPlayer.setOnGround(true);
        // Tell vanilla's move handler this tick is supported from below, so its "floating too long" check does not
        // treat a survival lava walker (or a Creative wearer whose mayfly was yielded to the elytra) as flying.
        serverPlayer.verticalCollisionBelow = true;
        serverPlayer.fallDistance = 0.0F;
    }

    /** True while the worn boots should ignore lava damage; sneaking explicitly opts back into normal lava behavior. */
    public static boolean isProtected(Player player) {
        return LavaWalkerModifier.isActive(player);
    }

    /**
     * Returns the block Y of the topmost lava in the column under the player, or {@link #NO_SUPPORT}. Starting inside
     * lava walks to the top of that contiguous column so a player emerging from deep lava is lifted to the real surface
     * rather than onto an arbitrary block halfway down. Above lava only empty (air-like) space may be crossed.
     */
    public static int findLavaSupportY(Player player) {
        if (!(player.level instanceof net.minecraft.server.level.ServerLevel level)) return NO_SUPPORT;
        int x = player.getBlockX();
        int z = player.getBlockZ();
        int startY = player.getBlockY();
        if (player.getY() - startY < 0.05) startY = player.getBlockY() - 1;
        net.minecraft.core.BlockPos.MutableBlockPos pos = new net.minecraft.core.BlockPos.MutableBlockPos(x, startY, z);
        if (level.getFluidState(pos).is(FluidTags.LAVA)) {
            int topY = startY;
            while (topY + 1 < level.getMaxBuildHeight()) {
                pos.setY(topY + 1);
                if (!level.getFluidState(pos).is(FluidTags.LAVA)) break;
                topY++;
            }
            return topY;
        }
        for (int i = 1; i <= MAX_SEARCH_DOWN; i++) {
            int y = startY - i;
            if (y < level.getMinBuildHeight()) break;
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) return y;
            // Only open space may be between the player and the lava surface. Solid blocks/water stop the search.
            if (!state.isAir()) return NO_SUPPORT;
        }
        return NO_SUPPORT;
    }

    /** No per-player client state or ghost blocks remain to clean up on logout, dimension changes or server stop. */
    public static void discard(Player player) {}

    public static void clearAll() {}
}
