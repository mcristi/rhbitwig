package com.akai.fire.sequence;

import java.util.List;

import com.akai.fire.DrumSequencerExtension;
import com.akai.fire.control.RgbButton;
import com.akai.fire.lights.RgbLigthState;
import com.bitwig.extension.controller.api.NoteStep;
import com.bitwig.extensions.framework.Layer;

/**
 * Shows a value of the held step as a bar on the second pad row and lets a pad press set the value
 * for all held steps. Once opened by touching the encoder it stays until all steps are released and
 * always shows the step pressed last, so holding another step switches to its value. The last pad
 * of the bar is dimmed if the value lies between two pads. Colors follow the encoder position like
 * Bitwig's remote controls.
 * <ul>
 * <li>Velocity (red): 16 pads, 8 per pad, pad 16 = 127</li>
 * <li>Chance (orange): 16 pads, pad 4 = 25%, pad 8 = 50%, pad 16 = 100%</li>
 * <li>Repeats (yellow): as many pads as repeats, nothing = off, pad 1 switches them off</li>
 * </ul>
 * Nudge (purple) is not a bar but a pair of pads: pads 8 and 9 for a note on the grid, moving one pad
 * to the left or right per 1/16 of a step. In between the pair glides: the pad it leaves fades out
 * while the next one fades in. Pad 8 or 9 puts the note back on the grid, the pads left and right of
 * them set the nudge that has the pair reach that pad.
 */
public class StepValueBar {
	private static final int PADS = 16;
	private static final int VELOCITY_PER_PAD = 8;
	private static final int CHANCE_PADS = PADS;
	// a pad of the second row is this much nudge, as a fraction of the step
	private static final double NUDGE_PER_PAD = 1.0 / PADS;
	/** A click of the Select knob nudges by 1% of the step: 100 positions per step. */
	public static final int NUDGE_PER_STEP = 100;
	/** With Shift a click is 0.25%. */
	public static final int NUDGE_FINE_PER_STEP = 400;
	// the outer pads of the row: the pair of pads is on them at 7/16 of a step
	private static final int OUTER_PAD_POSITION = PADS / 2 - 1;
	// the furthest the knob nudges, where the pair has (almost) reached the end of the row
	private static final double MAX_NUDGE = 0.44;

	private final DrumSequenceMode parent;
	private final Layer layer;
	private NoteStepAccess active;

	public StepValueBar(final DrumSequencerExtension driver, final DrumSequenceMode parent) {
		this.parent = parent;
		layer = new Layer(driver.getLayers(), parent.getName() + "_VALUE_BAR");
		final RgbButton[] rgbButtons = driver.getRgbButtons();
		for (int i = 0; i < PADS; i++) {
			final int index = i;
			rgbButtons[i + PADS].bindPressed(layer, pressed -> handlePad(pressed, index), () -> getState(index));
		}
		// the bar belongs to the held steps, it goes away with them
		parent.getHeldSteps().addSizeValueListener(stepsHeld -> {
			if (stepsHeld == 0) {
				abort();
			}
		});
	}

	public static boolean supports(final NoteStepAccess accessor) {
		return accessor == NoteStepAccess.VELOCITY || accessor == NoteStepAccess.CHANCE
				|| accessor == NoteStepAccess.REPEATS || accessor == NoteStepAccess.NUDGE;
	}

	/**
	 * @param offset the nudge of a note, as a fraction of the step
	 * @param inc    clicks of the knob, negative = earlier
	 * @return the offset after moving to the next nudge position in that direction. A note that is
	 *         already further out than the controller nudges stays where it is.
	 */
	public static double nudged(final double offset, final int inc, final boolean fine) {
		final int perStep = fine ? NUDGE_FINE_PER_STEP : NUDGE_PER_STEP;
		final double position = offset * perStep;
		// a note between two positions first goes onto the next one
		final double target = (inc > 0 ? Math.floor(position + 1e-6) : Math.ceil(position - 1e-6)) + inc;
		final double result = Math.max(-MAX_NUDGE, Math.min(MAX_NUDGE, target / perStep));
		return (result - offset) * inc > 0 ? result : offset;
	}

	/** e.g. "+19%" or "+6.25%": how far the note is off the grid, in percent of a step. */
	public static String nudgeText(final double offset) {
		// hundredths of a percent, so that 0.25% steps and the 6.25% of a pad show as what they are
		final long hundredths = Math.round(offset * 10000);
		if (hundredths == 0) {
			return "0%";
		}
		String text = String.format(java.util.Locale.ROOT, "%+.2f", hundredths / 100.0);
		if (text.endsWith("00")) {
			text = text.substring(0, text.length() - 3);
		} else if (text.endsWith("0")) {
			text = text.substring(0, text.length() - 1);
		}
		return text + "%";
	}

	/** Bitwig counts repeats as Off, 2, 3, ...: the API value is one lower. */
	public static String repeatsText(final int repeatCount) {
		return repeatCount <= 0 ? "Off" : Integer.toString(repeatCount + 1);
	}

	private RgbLigthState color() {
		switch (active) {
		case VELOCITY:
			return RgbLigthState.RED;
		case CHANCE:
			return RgbLigthState.ORANGE;
		case NUDGE:
			return RgbLigthState.PURPLE;
		default:
			return RgbLigthState.YELLOW;
		}
	}

	/** @return how many pads the value of the note fills, fractions included */
	private double filledPads(final NoteStep note) {
		switch (active) {
		case VELOCITY: {
			final int velocity = active.getInt(note);
			return velocity <= 0 ? 0 : (velocity + 1) / (double) VELOCITY_PER_PAD;
		}
		case CHANCE:
			// rounded, so that e.g. 0.3 from summed-up encoder steps still fills exactly 3 pads
			return Math.round(note.chance() * CHANCE_PADS * 1000) / 1000.0;
		default:
			return note.repeatCount() <= 0 ? 0 : note.repeatCount() + 1;
		}
	}

	private RgbLigthState getState(final int index) {
		final NoteStep note = active == null ? null : parent.getFocusNote();
		if (note == null) {
			return RgbLigthState.OFF;
		}
		if (active == NoteStepAccess.NUDGE) {
			return nudgeState(note, index);
		}
		final double filled = filledPads(note);
		if (filled >= index + 1) {
			return color();
		}
		if (filled > index) {
			return color().getVeryDimmed();
		}
		return RgbLigthState.OFF;
	}

	private RgbLigthState nudgeState(final NoteStep note, final int index) {
		// the middle of the pair: between pad 8 and 9 (index 7 and 8) for a note on the grid
		final double center = (PADS - 1) / 2.0 + note.offset() / NUDGE_PER_PAD;
		// full within half a pad of the middle, fading out over the next pad
		final double distance = Math.abs(index - center);
		return color().getAtBrightness(1.5 - distance);
	}

	private void handlePad(final boolean pressed, final int index) {
		final List<NoteStep> editedSteps = parent.getHeldNotes();
		if (!pressed || active == null || editedSteps.isEmpty()) {
			return;
		}
		final String details = parent.getDetails(editedSteps);
		switch (active) {
		case VELOCITY: {
			final int velocity = (index + 1) * VELOCITY_PER_PAD - 1;
			editedSteps.forEach(note -> note.setVelocity(velocity / 127.0));
			parent.getOled().paramInfo(active.getName(), velocity, details, active.getMinInt(), active.getMaxInt());
			break;
		}
		case CHANCE: {
			if (index >= CHANCE_PADS) {
				return;
			}
			final double chance = (index + 1) / (double) CHANCE_PADS;
			editedSteps.forEach(note -> note.setChance(chance));
			parent.getOled().paramInfoPercent(active.getName(), chance, details, active.getMin(), active.getMax());
			break;
		}
		case NUDGE: {
			// the pad becomes the outer pad of the pair: pad 8 and 9 are the grid position
			final int position = index < PADS / 2 ? index - OUTER_PAD_POSITION : index - PADS / 2;
			final double offset = position * NUDGE_PER_PAD;
			editedSteps.forEach(note -> note.setOffset(offset));
			parent.getOled().paramInfoText(active.getName(), offset, nudgeText(offset), details, active.getMin(),
					active.getMax());
			break;
		}
		default: {
			if (index > active.getMaxInt()) {
				return;
			}
			// pad 1 = off, pad n = n repeats
			final int repeatCount = index;
			editedSteps.forEach(note -> note.setRepeatCount(repeatCount));
			parent.getOled().paramInfo(active.getName(), repeatCount, repeatsText(repeatCount), details,
					active.getMinInt(), active.getMaxInt());
			break;
		}
		}
	}

	public void enter(final NoteStepAccess accessor) {
		if (supports(accessor)) {
			active = accessor;
			layer.activate();
		}
	}

	public void abort() {
		active = null;
		layer.deactivate();
	}
}
