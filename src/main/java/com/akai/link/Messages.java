package com.akai.link;

/**
 * The OSC messages the Fire, MIDI Mix and LPD8 extensions send each other over the {@link Link}.
 * An address starts with the extension whose state it reports, or that is asked to do something.
 * Numbers are sent as int32, except where float is noted.
 */
public final class Messages {

    private Messages() {
    }

    // ---- from the Fire, on every change and to an extension that starts

    /** (position) The key of the first of the 16 drum pads on the Fire. */
    public static final String FIRE_PAGE = "/fire/page";

    /**
     * (pinned 0/1, index) Whether the Fire's track is pinned, and the track's place among all
     * tracks of the project, -1 if not known. See {@link TrackSync}.
     */
    public static final String FIRE_TRACK = "/fire/track";

    /** (key) A pad got its device selected on the Fire (Select + pad), or was newly set up. */
    public static final String FIRE_PAD_SELECTED = "/fire/padSelected";

    // ---- to the Fire

    /** (direction +1/-1) Move the Fire one page of 16 pads up or down. */
    public static final String FIRE_SCROLL_PAGE = "/fire/scrollPage";

    /** (first key, count) Flash the pads of these keys. */
    public static final String FIRE_FLASH = "/fire/flash";

    /** (element, parameter, value 0..1 as float, displayed value) Show a parameter on the display. */
    public static final String FIRE_SHOW_PARAMETER = "/fire/display/parameter";

    /** (title, text, element) Show a message on the display. */
    public static final String FIRE_SHOW_MESSAGE = "/fire/display/message";

    // ---- from the MIDI Mix, on every change and to an extension that starts

    /** (position) The key of the first of the 8 drum pads the MIDI Mix is on. */
    public static final String MIDIMIX_POSITION = "/midimix/position";
}
