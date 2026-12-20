package com.akai.link;

import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.TrackBank;

/**
 * Keeps the MIDI Mix and the LPD8 on the track the Fire is pinned to.
 * <p>
 * Each extension has a cursor track of its own, and all of them follow the track selected in
 * Bitwig, so unpinned they agree anyway. A pinned track has to be told: Bitwig has nothing that
 * names a track across extensions, so the Fire sends the track's place among all tracks of the
 * project (groups unfolded, first {@value #MAX_TRACKS} tracks), which is the same list in every
 * extension. The others point their cursor track at that place and pin it.
 */
public final class TrackSync {

    private TrackSync() {
    }

    private static final int MAX_TRACKS = 128;

    private static TrackBank allTracks(final ControllerHost host) {
        final TrackBank bank = host.createTrackBank(MAX_TRACKS, 0, 0, true);
        for (int i = 0; i < MAX_TRACKS; i++) {
            bank.getItemAt(i).exists().markInterested();
        }
        return bank;
    }

    /** The Fire's side: tells where its track is and whether it is pinned. */
    public static final class Publisher {
        // a move of the cursor track is reported as leaving one place and arriving at another:
        // wait for both before telling
        private static final long SETTLE_MS = 30;

        private final ControllerHost host;
        private final Link link;
        private boolean pinned = false;
        private int index = -1;
        private boolean publishPending = false;

        public Publisher(final ControllerHost host, final Link link, final CursorTrack cursorTrack) {
            this.host = host;
            this.link = link;
            final TrackBank bank = allTracks(host);
            cursorTrack.isPinned().addValueObserver(isPinned -> {
                pinned = isPinned;
                publish();
            });
            for (int i = 0; i < MAX_TRACKS; i++) {
                final int place = i;
                cursorTrack.createEqualsValue(bank.getItemAt(i)).addValueObserver(same -> {
                    if (same) {
                        index = place;
                    } else if (index == place) {
                        index = -1;
                    }
                    publish();
                });
            }
        }

        /** For an extension that just started. */
        public void sendTo(final Link.Peer peer) {
            link.send(peer, Messages.FIRE_TRACK, pinned ? 1 : 0, index);
        }

        private void publish() {
            if (!publishPending) {
                publishPending = true;
                host.scheduleTask(() -> {
                    publishPending = false;
                    link.sendToOthers(Messages.FIRE_TRACK, pinned ? 1 : 0, index);
                }, SETTLE_MS);
            }
        }
    }

    /** The side of the MIDI Mix and the LPD8: has the cursor track do as the Fire's. */
    public static final class Follower {

        public Follower(final ControllerHost host, final Link link, final CursorTrack cursorTrack) {
            final TrackBank bank = allTracks(host);
            cursorTrack.isPinned().markInterested();
            link.on(Messages.FIRE_TRACK, message -> {
                final boolean pinned = Link.intArg(message, 0) != 0;
                final int index = Link.intArg(message, 1);
                if (pinned && index >= 0 && index < MAX_TRACKS) {
                    cursorTrack.selectChannel(bank.getItemAt(index));
                    cursorTrack.isPinned().set(true);
                } else {
                    // not pinned, or to a track beyond reach: the selected track, as the Fire
                    cursorTrack.isPinned().set(false);
                }
            });
            link.onPeerChange((peer, present) -> {
                if (peer == Link.Peer.FIRE && !present) {
                    cursorTrack.isPinned().set(false);
                }
            });
        }
    }
}
