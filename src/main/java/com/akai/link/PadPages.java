package com.akai.link;

/**
 * The pages of 16 drum pads the Fire moves in, known to the MIDI Mix too: it has to tell whether
 * the Fire has a further page before asking it to go there.
 */
public final class PadPages {

    private PadPages() {
    }

    public static final int PAGE_SIZE = 16;
    // Bitwig's Drum Machine pages are 16 keys from C1 (36) up and down. That leaves a single row of
    // 4 below the lowest full page and 3 rows above the highest one; a page move never goes there.
    public static final int LOWEST_FULL_PAGE = 4;
    public static final int HIGHEST_FULL_PAGE = 100;

    /**
     * @param position the key of the first pad of the current page
     * @param dir      +1 for up, -1 for down
     * @return the position of the page in that direction, -1 if there is none
     */
    public static int pageTarget(final int position, final int dir) {
        final int target = position + dir * PAGE_SIZE;
        return target >= LOWEST_FULL_PAGE && target <= HIGHEST_FULL_PAGE ? target : -1;
    }
}
