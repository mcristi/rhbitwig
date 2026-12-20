package com.akai.lpd8;

import com.akai.link.Link;
import com.akai.link.Messages;
import com.akai.link.TrackSync;
import com.bitwig.extension.controller.ControllerExtension;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorTrack;

/**
 * The Akai LPD8 mk2 of the Drum Sequencer as an extension of its own, see {@link Lpd8}. Which 8
 * drum pads its pads play in CC mode depends on which of the other extensions run (they tell over
 * OSC, see {@link Link}):
 * <ul>
 * <li>MIDI Mix: the 8 pads the MIDI Mix is on.</li>
 * <li>Fire without MIDI Mix: the first 8 of the Fire's 16 pads.</li>
 * <li>neither: the 8 pads from C1 up, the first ones of a Drum Machine.</li>
 * </ul>
 * With the Fire it plays the track the Fire is pinned to, otherwise the selected track.
 */
public class Lpd8Extension extends ControllerExtension {
    // C1, the first pad of Bitwig's Drum Machine
    private static final int DEFAULT_FIRST_KEY = 36;

    private Link link;
    private Lpd8 lpd8;
    // the key of the first pad of the MIDI Mix / of the Fire, -1 while that extension is not there
    private int midiMixPosition = -1;
    private int firePosition = -1;

    protected Lpd8Extension(final Lpd8Definition definition, final ControllerHost host) {
        super(definition, host);
    }

    @Override
    public void init() {
        final ControllerHost host = getHost();
        link = new Link(host, Link.Peer.LPD8);

        final CursorTrack cursorTrack = host.createCursorTrack("drum-sequencer-lpd8", "Drum Track", 0, 0, true);
        new TrackSync.Follower(host, link, cursorTrack);

        lpd8 = new Lpd8(host.getMidiInPort(0), cursorTrack, this::firstKey);

        link.on(Messages.MIDIMIX_POSITION, message -> midiMixPosition = Link.intArg(message, 0));
        link.on(Messages.FIRE_PAGE, message -> firePosition = Link.intArg(message, 0));
        link.onPeerChange((peer, present) -> {
            if (!present && peer == Link.Peer.MIDI_MIX) {
                midiMixPosition = -1;
            } else if (!present && peer == Link.Peer.FIRE) {
                firePosition = -1;
            }
        });
        link.start();
    }

    private int firstKey() {
        if (midiMixPosition != -1) {
            return midiMixPosition;
        }
        return firePosition != -1 ? firePosition : DEFAULT_FIRST_KEY;
    }

    @Override
    public void exit() {
        link.exit();
        lpd8.exit();
    }

    @Override
    public void flush() {
    }
}
