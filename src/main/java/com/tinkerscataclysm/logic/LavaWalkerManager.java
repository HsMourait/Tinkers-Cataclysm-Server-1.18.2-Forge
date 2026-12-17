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
 * Server-only lava walking without touching the real world. While the boots are active we send this player (and only
 * this player) invisible barrier blocks 5x5 around the lava surface. The vanilla client then gets an ordinary solid
 * collision, so its own movement prediction has no lava drag and no sinking. The server world remains lava; the fake
 * blocks are removed with real block-update packets as soon as the ability stops, and they are never persisted.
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
        final Set<BlockPos> fakeBlocks = new HashSet<>();
        long lastRefresh;

        State(ServerLevel level) {
            this.level = level;
        }
    }

    /** Called at the end of each player tick; this is the cleanup/update point for the client-only collision shelf. */
    public static void tick(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        // Forge's headless FakePlayer has no network connection; real players always do.
        if (serverPlayer.connection == null) return;
        State state = STATES.get(player.getUUID());
        if (!LavaWalkerModifier.isActive(player)) {
            stop(serverPlayer, state, true);
            return;
        }

        int supportY = findLavaSupportY(player);
        if (supportY == NO_SUPPORT) {
            stop(serverPlayer, state, true);
            return;
        }

        ServerLevel level = serverPlayer.getLevel();
        if (state != null && state.level != level) {
            // A dimension change rebuilds the client world; the old positions must not be reverted as packets in the new dimension.
            STATES.remove(player.getUUID(), state);
            state = null;
        }
        if (state == null) {
            state = new State(level);
            state.lastRefresh = level.getGameTime();
            STATES.put(player.getUUID(), state);
        }

        Set<BlockPos> desired = new HashSet<>();
        int centerX = serverPlayer.getBlockX();
        int centerZ = serverPlayer.getBlockZ();
        for (int dx = -PLATFORM_RADIUS; dx <= PLATFORM_RADIUS; dx++) {
            for (int dz = -PLATFORM_RADIUS; dz <= PLATFORM_RADIUS; dz++) {
                BlockPos pos = new BlockPos(centerX + dx, supportY, centerZ + dz);
                if (level.getFluidState(pos).is(FluidTags.LAVA)) desired.add(pos);
            }
        }

        for (BlockPos oldPos : new ArrayList<>(state.fakeBlocks)) {
            if (!desired.contains(oldPos)) {
                serverPlayer.connection.send(new ClientboundBlockUpdatePacket(oldPos, level.getBlockState(oldPos)));
                state.fakeBlocks.remove(oldPos);
            }
        }
        BlockState fakeState = Blocks.BARRIER.defaultBlockState();
        for (BlockPos pos : desired) {
            if (state.fakeBlocks.add(pos)) {
                serverPlayer.connection.send(new ClientboundBlockUpdatePacket(pos, fakeState));
            }
        }

        // A client that is already a little inside the lava block will not be pushed out by collision alone. Lift
        // the feet to the top of the newly provided shelf once, after the block packets, so it can stand and jump
        // normally from the first tick instead of remaining embedded in the barrier collision shape.
        double shelfTop = supportY + 1.0;
        if (serverPlayer.getY() < shelfTop - 0.01) {
            serverPlayer.connection.teleport(serverPlayer.getX(), shelfTop, serverPlayer.getZ(), serverPlayer.getYRot(), serverPlayer.getXRot());
        }

        // A flowing lava update can overwrite our client-side block state. A cheap periodic refresh keeps the shelf solid.
        long now = level.getGameTime();
        if (state.fakeBlocks.size() != desired.size() || now - state.lastRefresh >= REFRESH_TICKS) {
            for (BlockPos pos : state.fakeBlocks) {
                serverPlayer.connection.send(new ClientboundBlockUpdatePacket(pos, fakeState));
            }
            state.lastRefresh = now;
        }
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
            // Only open space may be between the player and the lava surface. Solid blocks/water stop the search.
            if (!state.isAir()) return NO_SUPPORT;
        }
        return NO_SUPPORT;
    }

    private static void stop(ServerPlayer player, State state, boolean restoreClientBlocks) {
        if (state == null) return;
        STATES.remove(player.getUUID(), state);
        if (!restoreClientBlocks || player.connection == null || player.level != state.level) return;
        for (BlockPos pos : state.fakeBlocks) {
            player.connection.send(new ClientboundBlockUpdatePacket(pos, state.level.getBlockState(pos)));
        }
        state.fakeBlocks.clear();
    }

    public static void discard(Player player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        // Death is the important case here: the player stays in the same client world at the death screen, so restore
        // the real lava under them just as for any other deactivation. Across dimensions stop() sees the level differ
        // and only forgets the state, because the client world has already been rebuilt.
        if (player instanceof ServerPlayer serverPlayer) {
            stop(serverPlayer, state, true);
        } else {
            STATES.remove(player.getUUID(), state);
            state.fakeBlocks.clear();
        }
    }

    public static void clearAll() {
        STATES.clear();
    }
}
