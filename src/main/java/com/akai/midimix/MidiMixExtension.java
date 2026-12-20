package com.akai.midimix;

import com.akai.link.Link;
import com.akai.link.Messages;
import com.akai.link.PadPages;
import com.akai.link.TrackSync;
import com.bitwig.extension.controller.ControllerExtension;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.HardwareSurface;

/**
 * The Akai MIDI Mix of the Drum Sequencer as an extension of its own, see {@link MidiMix}. It
 * works alone, and together with the Fire and the LPD8 extensions when they run:
 * <ul>
 * <li>Fire: the 8 pads are one half of the Fire's 16 and move with them, the Fire flashes them and
 * shows on its display what the MIDI Mix changes, and the MIDI Mix is on the track the Fire is
 * pinned to.</li>
 * <li>LPD8: its pads in CC mode play the 8 pads the MIDI Mix is on.</li>
 * </ul>
 * The extensions talk over OSC, see {@link Link}.
 */
public class MidiMixExtension extends ControllerExtension {
    private HardwareSurface surface;
    private Link link;
    private MidiMix midiMix;
    // the key of the first of the Fire's 16 pads, -1 until the Fire has told
    private int firePosition = -1;

    protected MidiMixExtension(final MidiMixDefinition definition, final ControllerHost host) {
        super(definition, host);
    }

    @Override
    public void init() {
        final ControllerHost host = getHost();
        surface = host.createHardwareSurface();
        link = new Link(host, Link.Peer.MIDI_MIX);

        final CursorTrack cursorTrack = host.createCursorTrack("drum-sequencer-midi-mix", "Drum Track", 0, 0, true);
        new TrackSync.Follower(host, link, cursorTrack);

        midiMix = new MidiMix(host, surface, host.getMidiInPort(0), host.getMidiOutPort(0), cursorTrack,
                new FireOverLink());
        midiMix.setPositionListener(position -> link.send(Link.Peer.LPD8, Messages.MIDIMIX_POSITION, position));

        link.on(Messages.FIRE_PAGE, message -> {
            firePosition = Link.intArg(message, 0);
            midiMix.firePageChanged(firePosition);
        });
        link.on(Messages.FIRE_PAD_SELECTED, message -> midiMix.showPad(Link.intArg(message, 0)));
        link.onPeerChange((peer, present) -> {
            if (peer == Link.Peer.FIRE && !present) {
                firePosition = -1;
            } else if (peer == Link.Peer.LPD8 && present) {
                link.send(peer, Messages.MIDIMIX_POSITION, midiMix.getPosition());
            }
        });
        link.start();
    }

    /** The Fire for the MIDI Mix: what it does is asked for with messages to the Fire's extension. */
    private class FireOverLink implements MidiMix.Fire {
        @Override
        public boolean isPresent() {
            return link.isPresent(Link.Peer.FIRE) && firePosition != -1;
        }

        @Override
        public int position() {
            return firePosition;
        }

        @Override
        public boolean scrollPage(final int dir) {
            if (!isPresent() || PadPages.pageTarget(firePosition, dir) == -1) {
                return false;
            }
            link.send(Link.Peer.FIRE, Messages.FIRE_SCROLL_PAGE, dir);
            return true;
        }

        @Override
        public void flash(final int firstKey, final int count) {
            link.send(Link.Peer.FIRE, Messages.FIRE_FLASH, firstKey, count);
        }

        @Override
        public void showParameter(final String element, final String parameterName, final double value,
                                  final String displayedValue) {
            link.send(Link.Peer.FIRE, Messages.FIRE_SHOW_PARAMETER, element, parameterName, (float) value,
                    displayedValue);
        }

        @Override
        public void showMessage(final String title, final String text, final String element) {
            link.send(Link.Peer.FIRE, Messages.FIRE_SHOW_MESSAGE, title, text, element);
        }
    }

    @Override
    public void exit() {
        link.exit();
        midiMix.exit();
    }

    @Override
    public void flush() {
        surface.updateHardware();
    }
}
