package com.akai.fire.sequence;

import com.akai.fire.DrumSequencerExtension;
import com.akai.fire.ColorLookup;
import com.akai.fire.ColorUtils;
import com.akai.fire.control.RgbButton;
import com.akai.fire.lights.RgbLigthState;
import com.bitwig.extension.controller.api.ClipLauncherSlot;
import com.bitwig.extension.controller.api.ClipLauncherSlotBank;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.PinnableCursorClip;
import com.bitwig.extension.controller.api.Project;
import com.bitwig.extension.controller.api.Transport;
import com.bitwig.extensions.framework.Layer;

import java.util.List;

public class SeqClipHandler {

    private final DrumSequenceMode parent;
    private final PinnableCursorClip cursorClip;
    private int selectedSlotIndex = -1;
    private final ClipLauncherSlotBank slotBank;
    private final RgbLigthState[] slotColors = new RgbLigthState[16];
    private final CursorTrack cursorTrack;
    private int blinkState = 0;

    // how long an action waits for Bitwig to create the scenes of its slot
    private static final long PENDING_SLOT_MS = 5000;
    private final Project project;
    private final ControllerHost host;
    // what to do with a slot once the scene it needed exists, see createScenesUpTo
    private Runnable pendingSlotAction;
    private int pendingSlotIndex = -1;
    private long pendingSlotSince;

    // Copy of one pad's pattern into another clip (Shift + Copy + clip), see copyPatternTo.
    // Runs once the target clip is reported as selected.
    private Runnable pendingPatternCopy;
    private int patternCopyTarget = -1;
    private int patternCopyId = 0;

    // length of a new clip that has no clip before it to copy
    private static final int NEW_CLIP_BEATS = 4;
    private final Transport transport;

    public SeqClipHandler(final DrumSequencerExtension driver, final DrumSequenceMode parent, final Layer clipLayer) {
        this.parent = parent;
        this.cursorClip = parent.getCursorClip();
        cursorTrack = driver.getViewControl().getCursorTrack();
        slotBank = cursorTrack.clipLauncherSlotBank();
        cursorTrack.exists().markInterested();
        host = driver.host;
        project = host.getProject();
        transport = host.createTransport();
        initClipControlButtons(clipLayer, driver);
        initIdleScreen();
    }

    /**
     * While nothing else is on the display it shows the clip that plays on the track: which one, how
     * often it has looped and a bar with how far it is.
     */
    private void initIdleScreen() {
        cursorTrack.name().addValueObserver(name -> updateIdleScreen());
        cursorTrack.launcherClipProgress().addValueObserver(progress -> updateIdleScreen());
        cursorTrack.launcherClipLoopCount().addValueObserver(count -> updateIdleScreen());
        transport.isPlaying().addValueObserver(playing -> updateIdleScreen());
    }

    private void updateIdleScreen() {
        final int playing = playingSlotIndex();
        if (playing == -1 || !transport.isPlaying().get()) {
            parent.getOled().clearIdleInfo();
            return;
        }
        // counted like the launcher does: the first pass is loop 1
        parent.getOled().setIdleInfo(cursorTrack.name().get(), "Clip " + (playing + 1),
                "Loop " + (cursorTrack.launcherClipLoopCount().get() + 1), cursorTrack.launcherClipProgress().get());
    }

    /** @return the clip pad whose clip plays, -1 if none */
    private int playingSlotIndex() {
        for (int i = 0; i < slotBank.getSizeOfBank(); i++) {
            if (slotBank.getItemAt(i).isPlaying().get()) {
                return i;
            }
        }
        return -1;
    }

    private void initClipControlButtons(final Layer clipLayer, final DrumSequencerExtension driver) {
        final RgbButton[] rgbButtons = driver.getRgbButtons();
        for (int i = 0; i < 16; i++) {
            final RgbButton button = rgbButtons[i + 16];
            final int index = i;

            final ClipLauncherSlot cs = slotBank.getItemAt(index);

            cs.color().addValueObserver((r, g, b) -> {
                slotColors[index] = ColorLookup.getColor(r, g, b);
            });
            cs.isSelected().addValueObserver(selected -> {
                if (selected) {
                    selectedSlotIndex = index;
                    if (index == patternCopyTarget && pendingPatternCopy != null) {
                        final Runnable copy = pendingPatternCopy;
                        pendingPatternCopy = null;
                        copy.run();
                    }
                }
            });
            slotColors[index] = ColorLookup.getColor(cs.color().get());
            cs.exists().addValueObserver(exists -> {
                if (exists) {
                    runPendingSlotAction(index);
                }
            });
            cs.hasContent().markInterested();
            cs.isPlaybackQueued().markInterested();
            cs.isPlaying().addValueObserver(playing -> updateIdleScreen());
            cs.isRecording().markInterested();
            cs.isRecordingQueued().markInterested();
            cs.isSelected().markInterested();
            cs.isStopQueued().markInterested();

            button.bindPressed(clipLayer, p -> handleClip(index, cs, p), () -> getClipSate(index, cs));
        }
    }

    private RgbLigthState getClipSate(final int index, final ClipLauncherSlot slot) {
        if (slot.hasContent().get()) {
            if (slotColors[index] == null) {
                return RgbLigthState.OFF;
            }
            final RgbLigthState color = slotColors[index];
            // with Copy held the selected clip is what gets copied: blink it like a copied step
            if (parent.isCopyHeld() && index == selectedSlotIndex && parent.isSourceBlinkDark()) {
                return RgbLigthState.GRAY_1;
            }
            if (slot.isSelected().get()) {

                if (slot.isPlaying().get()) {
                    return blinkSlow(color.getBrightest(), color);
                }
                if (slot.isPlaybackQueued().get()) {
                    return blinkFast(color.getBrightest(), color.getDimmed());
                }
                return color.getBrightend();
            } else {
                if (slot.isPlaying().get()) {
                    return blinkSlow(color, color.getDimmed());
                }
                if (slot.isPlaybackQueued().get()) {
                    return blinkFast(color, color.getDimmed());
                }
                return color.getDimmed();
            }
        }
        return RgbLigthState.OFF;
    }

    private RgbLigthState blinkSlow(final RgbLigthState on, final RgbLigthState off) {
        if (blinkState % 8 < 4) {
            return on;
        }
        return off;
    }

    private RgbLigthState blinkFast(final RgbLigthState on, final RgbLigthState off) {
        if (blinkState % 2 == 0) {
            return on;
        }
        return off;
    }

    private void handleClip(final int index, final ClipLauncherSlot slot, final boolean pressed) {
        if (!pressed) {
            return;
        }
        if (parent.isCopyHeld() && parent.isShiftHeld()) {
            // only the selected pad's pattern, not the whole clip
            onSlot(index, slot, () -> copyPatternTo(index, slot));
            return;
        }
        if (slot.hasContent().get()) {
            if (parent.isDeleteHeld()) {
                if (parent.isShiftHeld()) {
                    slot.deleteObject();
                    showClipAction(index, "Deleted");
                } else {
                    // only the notes: the clip and its length stay
                    slot.clearSteps();
                    showClipAction(index, "Notes cleared");
                }
            } else if (parent.isCopyHeld()) { // copies note
                copySelectedClipTo(index, slot);
            } else if (parent.isSelectHeld()) {
                slot.select();
            } else if (parent.isShiftHeld()) {
                slot.color().set(ColorUtils.getColor(slot));
            } else {
                slot.select();
                slot.launch();
            }
        } else if (parent.isCopyHeld()) {
            copySelectedClipTo(index, slot);
        } else if (!parent.isSelectHeld() && !parent.isShiftHeld() && !parent.isDeleteHeld()) {
            // a plain press of an empty pad makes a clip there; with a function button held there is
            // nothing for that function to do on an empty pad
            onSlot(index, slot, () -> createClip(index, slot));
        }
    }

    private void showClipAction(final int index, final String action) {
        parent.getOled().paramInfo("Clip " + (index + 1), action, cursorTrack.name().get());
        parent.getOled().clearScreenDelayed();
    }

    /** Copy + clip pad: the selected clip goes there, replacing what the pad had. */
    private void copySelectedClipTo(final int index, final ClipLauncherSlot slot) {
        final int source = selectedSlotIndex;
        if (source != -1 && source != index) {
            onSlot(index, slot, () -> slot.replaceInsertionPoint().copySlotsOrScenes(slotBank.getItemAt(source)));
        }
    }

    /**
     * Runs the action on the slot. If the project has fewer scenes than the slot needs, they are added
     * first and the action runs once Bitwig reports the slot.
     */
    private void onSlot(final int index, final ClipLauncherSlot slot, final Runnable action) {
        if (slot.exists().get()) {
            action.run();
        } else {
            createScenesUpTo(index, action);
        }
    }

    /**
     * Copies the pattern of the selected pad from the selected clip into the clip of the given slot,
     * onto the same pad, replacing what that pad had there. An empty slot gets a clip of the same
     * length first. Notes can only be written into the clip on display, so this goes there, writes,
     * and comes back to the source clip.
     */
    private void copyPatternTo(final int index, final ClipLauncherSlot slot) {
        final int source = selectedSlotIndex;
        if (patternCopyTarget != -1 || source == -1 || source == index) {
            return;
        }
        final List<StepData> pattern = parent.snapshotPattern();
        if (pattern.isEmpty()) {
            // an empty pattern would only wipe the pad in the target clip
            parent.getOled().paramInfo("Copy pattern", "No notes", parent.getPadInfo());
            parent.getOled().clearScreenDelayed();
            return;
        }
        final boolean newClip = !slot.hasContent().get();
        final double length = parent.getClipLength();
        if (newClip) {
            slot.createEmptyClip(Math.max(1, (int) Math.ceil(length)));
        }
        final int id = ++patternCopyId;
        patternCopyTarget = index;
        pendingPatternCopy = () -> {
            if (newClip) {
                parent.setClipLength(length);
            }
            parent.clearPattern();
            // give Bitwig's reports about the target clip's old notes time to pass before the new
            // notes are expected
            host.scheduleTask(() -> {
                if (id == patternCopyId && patternCopyTarget == index) {
                    parent.writePattern(pattern, true, () -> finishPatternCopy(id, source));
                }
            }, 100);
        };
        parent.getOled().paramInfo("Copy pattern", "to clip " + (index + 1), parent.getPadInfo());
        parent.getOled().clearScreenDelayed();
        slot.select();
        // never stay stuck if Bitwig does not report the selection
        host.scheduleTask(() -> {
            if (id == patternCopyId && pendingPatternCopy != null) {
                pendingPatternCopy = null;
                patternCopyTarget = -1;
            }
        }, 2000);
    }

    private void finishPatternCopy(final int id, final int source) {
        if (id != patternCopyId) {
            return;
        }
        patternCopyTarget = -1;
        slotBank.getItemAt(source).select();
    }

    /** Adds scenes at the end of the project until the slot exists, then runs the action on it. */
    private void createScenesUpTo(final int index, final Runnable action) {
        if (!cursorTrack.exists().get()) {
            return;
        }
        int lastExisting = -1;
        for (int i = index - 1; i >= 0 && lastExisting == -1; i--) {
            if (slotBank.getItemAt(i).exists().get()) {
                lastExisting = i;
            }
        }
        pendingSlotAction = action;
        pendingSlotIndex = index;
        pendingSlotSince = System.currentTimeMillis();
        for (int i = lastExisting; i < index; i++) {
            project.createScene();
        }
    }

    private void runPendingSlotAction(final int index) {
        if (pendingSlotAction == null || index != pendingSlotIndex) {
            return;
        }
        final Runnable action = pendingSlotAction;
        pendingSlotAction = null;
        pendingSlotIndex = -1;
        if (System.currentTimeMillis() - pendingSlotSince <= PENDING_SLOT_MS) {
            action.run();
        }
    }

    /**
     * New clip in an empty slot: a copy of the nearest clip before it (keeps automation), else an empty
     * one. Either way the new clip is selected, so its steps are on the pads at once.
     */
    private void createClip(final int index, final ClipLauncherSlot slot) {
        for (int previous = index - 1; previous >= 0; previous--) {
            final ClipLauncherSlot source = slotBank.getItemAt(previous);
            if (source.hasContent().get()) {
                slot.replaceInsertionPoint().copySlotsOrScenes(source);
                slot.select();
                return;
            }
        }
        // creates it in this slot, as it is empty, and selects it
        slotBank.createNewLauncherClip(index, NEW_CLIP_BEATS);
    }

    public void notifyBlink(final int blinkState) {
        this.blinkState = blinkState;
    }

}
