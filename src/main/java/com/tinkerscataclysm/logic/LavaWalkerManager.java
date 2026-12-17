package com.tinkerscataclysm.logic;

import com.tinkerscataclysm.modifiers.LavaWalkerModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-only lava walking with working client-side prediction. The real world is never modified: while the boots are
 * active, the server sends only that player a personal 5x5 invisible barrier shelf over the lava surface. The vanilla
 * client then uses its ordinary solid-block collision and movement prediction, so it does not sink, is not slowed by
 * lava drag, can jump normally, and never sees itself burning. The server world stays lava, so other players, block
 * updates and saves are unaffected.
 *
 * <p>Cataclysm 1.20.1's Ignitium boots (LionfishAPI StandOnFluidEvent) clip Entity.collide on both the client and the
 * server. A server-only mod cannot install that client hook, so the per-player block updates reproduce the same
 * outcome on the client: standing on a solid surface at the lava surface. All ghost blocks are reverted by sending the
 * real block states as soon as the ability stops, on death, logout and dimension change. They are never persisted.
 */
public final class LavaWalkerManager {
    public static final int NO_SUPPORT = Integer.MIN_VALUE;
    private static final int PLATFORM_RADIUS = 2;
    private static final int MAX_SEARCH_DOWN = 32;
    private static final int REFRESH_TICKS = 10;
    private static final Map<UUID, State> STATES = new HashMap<>();

    private LavaWalkerManager() {}

    private static final class State {
        final ServerLevel level;
        final Set<BlockPos> ghostBlocks = new HashSet<>();
        long lastRefresh;

        State(ServerLevel level) {
            this.level = level;
        }
    }

    /** Called at the end of each player tick; maintains the per-player client collision shelf. */
    public static void tick(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        // Forge's headless FakePlayer has no network connection; real players always do.
        if (serverPlayer.connection == null) return;
        State state = STATES.get(player.getUUID());
        if (!LavaWalkerModifier.isActive(serverPlayer)) {
            stop(serverPlayer, state);
            return;
        }

        int supportY = findLavaSupportY(serverPlayer);
        if (supportY == NO_SUPPORT) {
            stop(serverPlayer, state);
            return;
        }

        ServerLevel level = serverPlayer.getLevel();
        if (state != null && state.level != level) {
            // A dimension change rebuilds the client world; never send old positions as packets in the new dimension.
            STATES.remove(player.getUUID(), state);
            state = null;
        }
        if (state == null) {
            state = new State(level);
            state.lastRefresh = level.getGameTime();
            STATES.put(player.getUUID(), state);
        }

        Set<BlockPos> desired = computePlatform(level, serverPlayer.getBlockX(), serverPlayer.getBlockZ(), supportY);
        for (BlockPos oldPos : new ArrayList<>(state.ghostBlocks)) {
            if (!desired.contains(oldPos)) {
                serverPlayer.connection.send(new ClientboundBlockUpdatePacket(oldPos, level.getBlockState(oldPos)));
                state.ghostBlocks.remove(oldPos);
            }
        }
        BlockState shelf = Blocks.BARRIER.defaultBlockState();
        for (BlockPos pos : desired) {
            if (state.ghostBlocks.add(pos)) {
                serverPlayer.connection.send(new ClientboundBlockUpdatePacket(pos, shelf));
            }
        }

        // If the player is already a little inside the lava block when the shelf appears (packet latency, or stepping
        // in from a lower shore), lift the feet to the shelf top once so the client's solid collision can take over.
        double shelfTop = supportY + 1.0D;
        if (serverPlayer.getY() < shelfTop - 0.01D) {
            serverPlayer.connection.teleport(serverPlayer.getX(), shelfTop, serverPlayer.getZ(), serverPlayer.getYRot(), serverPlayer.getXRot());
        }

        // A server-side lava flow update can overwrite our client-side block state; a cheap periodic refresh keeps the
        // shelf solid until the client walks to a new support column.
        long now = level.getGameTime();
        if (now - state.lastRefresh >= REFRESH_TICKS) {
            for (BlockPos pos : state.ghostBlocks) {
                serverPlayer.connection.send(new ClientboundBlockUpdatePacket(pos, shelf));
            }
            state.lastRefresh = now;
        }
    }

    /**
     * The client-visible shelf: every lava block in a 5x5 square around the player at the support Y. These are the blocks
     * replaced with barriers on that player's client only. Exposed for the server self-test.
     */
    public static Set<BlockPos> computePlatform(ServerLevel level, int centerX, int centerZ, int supportY) {
        Set<BlockPos> positions = new HashSet<>();
        for (int dx = -PLATFORM_RADIUS; dx <= PLATFORM_RADIUS; dx++) {
            for (int dz = -PLATFORM_RADIUS; dz <= PLATFORM_RADIUS; dz++) {
                BlockPos pos = new BlockPos(centerX + dx, supportY, centerZ + dz);
                if (level.getFluidState(pos).is(FluidTags.LAVA)) positions.add(pos);
            }
        }
        return positions;
    }

    /** True while the worn boots should ignore lava damage; sneaking explicitly opts back into normal lava behavior. */
    public static boolean isProtected(Player player) {
        return LavaWalkerModifier.isActive(player);
    }

    /**
     * Returns the block Y of the topmost lava in the column under the player, or {@link #NO_SUPPORT}. Starting inside
     * lava walks to the top of that contiguous column so a player emerging from deep lava is lifted to the real surface
     * rather than onto an arbitrary block halfway down. Above lava only non-motion-blocking, non-fluid space may be
     * crossed (air, fire, grass and similar may be passed; solid blocks and water stop the search).
     */
    public static int findLavaSupportY(Player player) {
        if (!(player.level instanceof ServerLevel level)) return NO_SUPPORT;
        int x = player.getBlockX();
        int z = player.getBlockZ();
        int startY = player.getBlockY();
        if (player.getY() - startY < 0.05) startY = player.getBlockY() - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, startY, z);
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
            if (!state.getFluidState().isEmpty() || state.getMaterial().blocksMotion()) return NO_SUPPORT;
        }
        return NO_SUPPORT;
    }

    /** Restores the real block states on the player's client and drops the tracking state. */
    private static void stop(ServerPlayer player, State state) {
        if (state == null) return;
        STATES.remove(player.getUUID(), state);
        if (player.connection == null || player.level != state.level) return;
        for (BlockPos pos : state.ghostBlocks) {
            player.connection.send(new ClientboundBlockUpdatePacket(pos, state.level.getBlockState(pos)));
        }
        state.ghostBlocks.clear();
    }

    /**
     * Called on death, logout and dimension change. Death and logout stay in the same client world, so the real lava
     * must be restored; across dimensions the client world is rebuilt and old positions must not be reverted into it.
     */
    public static void discard(Player player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        if (player instanceof ServerPlayer serverPlayer) {
            stop(serverPlayer, state);
        } else {
            STATES.remove(player.getUUID(), state);
            state.ghostBlocks.clear();
        }
    }

    public static void clearAll() {
        STATES.clear();
    }
}