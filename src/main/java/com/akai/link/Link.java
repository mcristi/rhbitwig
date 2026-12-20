package com.akai.link;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.bitwig.extension.api.opensoundcontrol.OscAddressSpace;
import com.bitwig.extension.api.opensoundcontrol.OscConnection;
import com.bitwig.extension.api.opensoundcontrol.OscInvalidArgumentTypeException;
import com.bitwig.extension.api.opensoundcontrol.OscMessage;
import com.bitwig.extension.api.opensoundcontrol.OscModule;
import com.bitwig.extension.api.opensoundcontrol.OscServer;
import com.bitwig.extension.controller.api.ControllerHost;

/**
 * What the Fire, MIDI Mix and LPD8 extensions talk to each other with: each of them listens for OSC
 * messages on a UDP port of its own on this computer (127.0.0.1 only) and sends to the ports of the
 * other two. See {@link Messages} for what is said.
 * <p>
 * An extension that starts says hello to the others, which answer that they are here; one that
 * exits says bye. That is how each knows which of the others run, and nothing is sent to one that
 * does not. Every extension works without the others.
 */
public final class Link {

    /** The three extensions, each with the UDP port it listens on. */
    public enum Peer {
        FIRE("fire", 9471), MIDI_MIX("midimix", 9472), LPD8("lpd8", 9473);

        private final String id;
        private final int port;

        Peer(final String id, final int port) {
            this.id = id;
            this.port = port;
        }

        private static Peer byId(final String id) {
            for (final Peer peer : values()) {
                if (peer.id.equals(id)) {
                    return peer;
                }
            }
            return null;
        }
    }

    public interface Handler {
        void handle(OscMessage message);
    }

    public interface PeerListener {
        /** One of the other extensions started (or was found running), or exited. */
        void changed(Peer peer, boolean present);
    }

    private static final String LOCALHOST = "127.0.0.1";
    private static final String HELLO = "/link/hello";
    private static final String HERE = "/link/here";
    private static final String BYE = "/link/bye";
    // Hello goes out a moment after the start, when Bitwig has reported the values an answer is
    // acted on with
    private static final long HELLO_DELAY_MS = 300;

    private final ControllerHost host;
    private final Peer self;
    private final OscAddressSpace addressSpace;
    private final OscServer server;
    private final Map<Peer, OscConnection> connections = new EnumMap<>(Peer.class);
    private final Set<Peer> present = EnumSet.noneOf(Peer.class);
    private final List<PeerListener> listeners = new ArrayList<>();
    private boolean running = false;

    /** Has to be created while the extension starts, as do its handlers; then {@link #start()}. */
    public Link(final ControllerHost host, final Peer self) {
        this.host = host;
        this.self = self;
        final OscModule osc = host.getOscModule();
        addressSpace = osc.createAddressSpace();
        addressSpace.setName("Drum Sequencer link (" + self.id + ")");
        for (final Peer peer : Peer.values()) {
            if (peer != self) {
                connections.put(peer, osc.connectToUdpServer(LOCALHOST, peer.port, null));
            }
        }
        on(HELLO, message -> {
            final Peer peer = Peer.byId(stringArg(message, 0));
            if (peer != null && peer != self) {
                // answer first, so that the other knows this one before it gets its state
                transmit(peer, HERE, self.id);
                setPresent(peer, true);
            }
        });
        on(HERE, message -> setPresent(Peer.byId(stringArg(message, 0)), true));
        on(BYE, message -> setPresent(Peer.byId(stringArg(message, 0)), false));
        server = osc.createUdpServer(addressSpace);
    }

    /** Has the messages sent to the address handled. To be called before {@link #start()}. */
    public void on(final String address, final Handler handler) {
        addressSpace.registerMethod(address, "*", address, (source, message) -> {
            try {
                handler.handle(message);
            } catch (final RuntimeException e) {
                // a message that is not what this version expects must not stop the extension
                host.errorln("Link: could not handle " + address + ": " + e);
            }
        });
    }

    public void onPeerChange(final PeerListener listener) {
        listeners.add(listener);
    }

    /** Starts listening and tells the others. Without the port the extension works on its own. */
    public void start() {
        try {
            server.start(LOCALHOST, self.port);
            running = true;
        } catch (final IOException e) {
            host.errorln("Link: UDP port " + self.port + " is not available, working without the other "
                    + "controllers: " + e);
            return;
        }
        host.scheduleTask(() -> {
            for (final Peer peer : connections.keySet()) {
                transmit(peer, HELLO, self.id);
            }
        }, HELLO_DELAY_MS);
    }

    /** Tells the others that this extension exits. */
    public void exit() {
        if (!running) {
            return;
        }
        for (final Peer peer : connections.keySet()) {
            transmit(peer, BYE, self.id);
        }
        running = false;
    }

    public boolean isPresent(final Peer peer) {
        return present.contains(peer);
    }

    /**
     * Sends a message to one of the others, if it runs.
     *
     * @param args Integer, Float or String
     */
    public void send(final Peer to, final String address, final Object... args) {
        if (running && present.contains(to)) {
            transmit(to, address, args);
        }
    }

    /** Sends a message to all of the others that run. */
    public void sendToOthers(final String address, final Object... args) {
        for (final Peer peer : connections.keySet()) {
            send(peer, address, args);
        }
    }

    private void transmit(final Peer to, final String address, final Object... args) {
        if (!running) {
            return;
        }
        try {
            connections.get(to).sendMessage(address, args);
        } catch (final OscInvalidArgumentTypeException e) {
            host.errorln("Link: cannot send " + address + ": " + e);
        } catch (final IOException e) {
            // nobody listens on that port: the other extension is not running
        }
    }

    private void setPresent(final Peer peer, final boolean isPresent) {
        if (peer == null || peer == self) {
            return;
        }
        final boolean changed = isPresent ? present.add(peer) : present.remove(peer);
        // also for one that says hello again: it restarted and has lost what it knew
        if (changed || isPresent) {
            for (final PeerListener listener : listeners) {
                listener.changed(peer, isPresent);
            }
        }
    }

    // ---- arguments, whatever number type they arrive as

    public static int intArg(final OscMessage message, final int index) {
        return (int) Math.round(((Number) message.getArguments().get(index)).doubleValue());
    }

    public static double doubleArg(final OscMessage message, final int index) {
        return ((Number) message.getArguments().get(index)).doubleValue();
    }

    public static String stringArg(final OscMessage message, final int index) {
        return String.valueOf(message.getArguments().get(index));
    }
}
