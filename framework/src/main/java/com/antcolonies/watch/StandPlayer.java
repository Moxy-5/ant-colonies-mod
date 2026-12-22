package com.antcolonies.watch;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * A real player on the measuring server (measuring only, {@code FLIGHT_PLAYER=1 tools/flight.sh ... stand}), whose screen is
 * thrown away: with only the pretend player's land kept loaded, Minecraft spawns nothing, ticks no grass and sends
 * nobody anything, so a tick was measured without those. This one is in creative mode, stands still and answers what a
 * game answers (land received, still here).
 */
final class StandPlayer {
    final ServerPlayer player;
    private final Connection connection = new Connection(PacketFlow.SERVERBOUND);
    private final EmbeddedChannel line = new EmbeddedChannel(connection);
    /** What it was sent, for the report. */
    long packets;

    StandPlayer(MinecraftServer server, double x, double y, double z, int view) {
        GameProfile name = new GameProfile(UUIDUtil.createOfflinePlayerUUID("Stander"), "Stander");
        ClientInformation asks = ClientInformation.createDefault();
        asks = new ClientInformation(asks.language(), view, asks.chatVisibility(), asks.chatColors(), asks.modelCustomisation(), asks.mainHand(),
                asks.textFilteringEnabled(), asks.allowsListing());
        player = new ServerPlayer(server, server.overworld(), name, asks);
        player.setPos(x, y, z); // (its moveTo tells its connection, which it has not got yet)
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, new CommonListenerCookie(name, 0, asks, false, ConnectionType.NEOFORGE));
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.connection.teleport(x, y, z, 0, 0);
        player.serverLevel().getChunkSource().move(player); // (a kept world put it where it last stood: the land goes with it)
    }

    /** Once a tick: its connection's own tick (which ticks the player), then what it was sent is read, answered and dropped. */
    void tick() {
        connection.tick();
        for (Object sent = line.outboundMessages().poll(); sent != null; sent = line.outboundMessages().poll()) {
            packets++;
            if (sent instanceof ClientboundKeepAlivePacket alive) {
                player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(alive.getId()));
            } else if (sent instanceof ClientboundChunkBatchFinishedPacket) {
                player.connection.chunkSender.onChunkBatchReceivedByClient(20);
            }
        }
        line.checkException();
    }
}
