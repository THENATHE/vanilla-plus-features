package com.thenathe.vanillaplus.client;

import com.thenathe.vanillaplus.client.mixin.CreativeModeTabsAccessor;
import com.thenathe.vanillaplus.config.ServerConfig;
import com.thenathe.vanillaplus.features.TemperTakeover;
import com.thenathe.vanillaplus.network.WheelPayloads;
import com.thenathe.vanillaplus.portable.ContainerPath;
import com.thenathe.vanillaplus.portable.PortableKind;
import java.util.Set;

/** What the connected server told this client. Everything resets on disconnect. */
public final class ClientState {
    private static boolean protocolSupported;
    private static int flags;
    private static ServerConfig serverSettings;
    private static boolean mayEditServerSettings;
    private static Set<TemperTakeover.Feature> leftToTemper = Set.of();
    private static boolean anvilLimitLifted;
    private static int nextRequestId;
    private static PendingOpen pendingOpen;

    /** A creative-inventory open waiting for the list that carries its fingerprint. */
    record PendingOpen(int requestId, PortableKind kind, ContainerPath path) {
    }

    private ClientState() {
    }

    static void hello(int protocolVersion, int newFlags) {
        protocolSupported = protocolVersion == WheelPayloads.PROTOCOL_VERSION;
        flags = newFlags;
    }

    static void settings(boolean canEdit, ServerConfig settings, Set<TemperTakeover.Feature> leftByServer, boolean liftsAnvilLimit) {
        boolean chalkChanged = serverSettings != null && settings != null && serverSettings.chalk != settings.chalk;
        boolean leftChanged = !leftToTemper.equals(leftByServer);
        mayEditServerSettings = canEdit;
        serverSettings = settings;
        leftToTemper = leftByServer;
        anvilLimitLifted = liftsAnvilLimit;
        if (chalkChanged || leftChanged) {
            // The chalk and Swift Flight entries in the creative menu follow the next time the menu opens.
            CreativeModeTabsAccessor.vanillaPlus$setCachedParameters(null);
        }
    }

    static void reset() {
        protocolSupported = false;
        flags = 0;
        serverSettings = null;
        mayEditServerSettings = false;
        leftToTemper = Set.of();
        anvilLimitLifted = false;
        pendingOpen = null;
    }

    public static boolean canOpen(PortableKind kind) {
        if (kind == PortableKind.CRAFTING_STATION) {
            // Not in the hello, whose flags belong to the wheel protocol.
            return serverSettings != null && serverSettings.openStations;
        }
        int flag = kind == PortableKind.SHULKER_BOX ? WheelPayloads.FLAG_OPEN_SHULKER : WheelPayloads.FLAG_OPEN_ENDER_CHEST;
        return protocolSupported && (flags & flag) != 0;
    }

    /** The server's settings as last sent, or null when the server doesn't have the mod. */
    public static ServerConfig serverSettings() {
        return serverSettings;
    }

    public static boolean mayEditServerSettings() {
        return mayEditServerSettings;
    }

    /** What the connected server leaves to Temper. */
    public static Set<TemperTakeover.Feature> leftToTemper() {
        return leftToTemper;
    }

    /** Whether the connected server's anvils have no price limit. */
    static boolean anvilLimitLifted() {
        return anvilLimitLifted;
    }

    static int startOpen(PortableKind kind, ContainerPath path) {
        int requestId = ++nextRequestId;
        pendingOpen = new PendingOpen(requestId, kind, path);
        return requestId;
    }

    static PendingOpen takePendingOpen(int requestId) {
        PendingOpen pending = pendingOpen;
        if (pending == null || pending.requestId() != requestId) {
            return null;
        }
        pendingOpen = null;
        return pending;
    }
}
