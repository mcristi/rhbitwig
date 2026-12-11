package com.akai.fire.display;

import static com.akai.fire.DrumSequencerExtension.DEVICE_ID;
import static com.akai.fire.DrumSequencerExtension.MAN_ID_AKAI;
import static com.akai.fire.DrumSequencerExtension.PRODUCT_ID;
import static com.akai.fire.DrumSequencerExtension.SE_EN;
import static com.akai.fire.DrumSequencerExtension.SE_OLED_RGB;
import static com.akai.fire.DrumSequencerExtension.SE_ST;

import java.text.Normalizer;
import java.util.List;

import com.akai.fire.SysExUtil;
import com.bitwig.extension.controller.api.MidiOut;

public class OledDisplay {
	private static final int GENERAL_BAR_WIDTH = 126;
	private final byte[] oledBar = new byte[] { SE_ST, MAN_ID_AKAI, DEVICE_ID, PRODUCT_ID, 0x09, 0x00, 0x08, //
			0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, SE_EN };
	private final byte[] oledCmd = new byte[] { SE_ST, MAN_ID_AKAI, DEVICE_ID, PRODUCT_ID, SE_OLED_RGB, 00 };
	private static final byte[] oledPack = new byte[] { SE_ST, MAN_ID_AKAI, DEVICE_ID, PRODUCT_ID, 0x0E };

	private final MidiOut midiOut;
	private boolean inGraphicsMode = false;
	// the packed all-black frame never changes, build it once
	private final byte[] emptyScreenSysex = buildImageSysex(SysExUtil.EMPTY_SCREEN);
	// nothing was drawn since the last clear, so another clear can be skipped
	private boolean screenBlank = false;
	private long clearTask = -1;
	private long logoBlock;

	// Idle: the screen was cleared and nothing was shown since. That is when the idle screen is up, if
	// there is one (see setIdleInfo).
	private boolean idle = false;
	// what the idle screen is to show, idleName == null for nothing
	private String idleTitle;
	private String idleName;
	private String idleValue;
	private double idleProgress;
	// what of it is on the screen right now, to send only what changed
	private boolean idleDrawn = false;
	private String idleDrawnText;
	private int idleDrawnBar = -1;

	public enum Fill {
		Empty, Solid, Fifty, Hatch;
	}

	public enum TextJustification {
		LEFT((byte) 0), CENTER((byte) 1), RIGHT((byte) 2);

		private byte code;

		private TextJustification(final byte code) {
			this.code = code;
		}

		public byte getCode() {
			return code;
		}
	}

	public OledDisplay(final MidiOut midiOut) {
		super();
		this.midiOut = midiOut;
	}

	public void showLogo() {
		sendImage(SysExUtil.PLASTIKMAN_LOGO);
		this.logoBlock = System.currentTimeMillis();
	}

	public void clearScreenDelayed() {
		clearTask = System.currentTimeMillis();
	}

	public void clearScreen() {
		if (!screenBlank) {
			midiOut.sendSysex(emptyScreenSysex);
			screenBlank = true;
		}
		inGraphicsMode = false;
		idle = true;
		idleDrawn = false;
	}

	/**
	 * What to show while nothing else is on the screen, in the layout of a parameter: a small title, two
	 * lines and a bar. It appears as soon as the screen is cleared and gives way to anything else.
	 *
	 * @param progress 0..1 for the bar
	 */
	public void setIdleInfo(final String title, final String name, final String value, final double progress) {
		idleTitle = title;
		idleName = name;
		idleValue = value;
		idleProgress = progress;
	}

	/** Nothing to show while idle: the screen stays dark. */
	public void clearIdleInfo() {
		idleName = null;
	}

	/** Something else is about to be drawn: the idle screen goes, so that nothing of it is left over. */
	private void leaveIdle() {
		if (idleDrawn) {
			midiOut.sendSysex(emptyScreenSysex);
			idleDrawn = false;
		}
		idle = false;
	}

	private void updateIdleScreen() {
		if (!idle) {
			return;
		}
		if (idleName == null) {
			if (idleDrawn) {
				midiOut.sendSysex(emptyScreenSysex);
				screenBlank = true;
				idleDrawn = false;
			}
			return;
		}
		final String text = idleTitle + "\n" + idleName + "\n" + idleValue;
		if (!idleDrawn || !text.equals(idleDrawnText)) {
			writeString(0, TextJustification.CENTER, 0, idleTitle);
			writeString(2, TextJustification.CENTER, 1, idleName);
			writeString(2, TextJustification.CENTER, 3, idleValue);
			writeString(0, TextJustification.CENTER, 5, "");
			idleDrawnText = text;
			idleDrawnBar = -1;
		}
		final int bar = (int) Math.round(Math.max(0, Math.min(1, idleProgress)) * GENERAL_BAR_WIDTH);
		if (bar != idleDrawnBar) {
			writeBar(true, GENERAL_BAR_WIDTH, 1, Fill.Fifty, Fill.Empty, 6, 0, bar);
			idleDrawnBar = bar;
		}
		idleDrawn = true;
		screenBlank = false;
	}

	public void sendImage(final int[] imageData) {
		sendImageData(imageData);
		inGraphicsMode = true;
	}

	public void sendImageData(final int[] imageData) {
		// the image covers the whole screen
		idleDrawn = false;
		idle = false;
		midiOut.sendSysex(buildImageSysex(imageData));
		screenBlank = false;
	}

	private static byte[] buildImageSysex(final int[] imageData) {
		final byte[] bytelist = SysExUtil.toBytePack(imageData);
		final int datalen = bytelist.length + 4;
		final byte[] sysex = new byte[oledPack.length + bytelist.length + 7];

		System.arraycopy(oledPack, 0, sysex, 0, oledPack.length);
		System.arraycopy(bytelist, 0, sysex, 11, bytelist.length);
		sysex[5] = (byte) (datalen >> 7 & 0x7F);
		sysex[6] = (byte) (datalen & 0x7F);
		sysex[7] = (byte) 0;
		sysex[8] = (byte) 7;
		sysex[9] = (byte) 0;
		sysex[10] = (byte) 127;
		sysex[sysex.length - 1] = SE_EN;
		return sysex;
	}

	public void showBar(final boolean outline, final int width, final int height, final Fill foreground,
			final Fill background, final int offset, final int start, final int end) {
		leaveIdle();
		writeBar(outline, width, height, foreground, background, offset, start, end);
	}

	private void writeBar(final boolean outline, final int width, final int height, final Fill foreground,
			final Fill background, final int offset, final int start, final int end) {
		oledBar[7] = (byte) width;
		oledBar[8] = (byte) height;
		oledBar[9] = (byte) (outline ? 1 : 0);
		oledBar[10] = (byte) foreground.ordinal();
		oledBar[11] = (byte) background.ordinal();
		oledBar[12] = (byte) offset;
		oledBar[13] = (byte) start;
		oledBar[14] = (byte) end;
		midiOut.sendSysex(oledBar);
		screenBlank = false;
	}

	public void detailInfo(final String title, final String lines) {
		final String[] line = lines.split("\\n");
		sendString(1, TextJustification.CENTER, 0, title);
		for (int i = 0; i < 7; i++) {
			final String l = i < line.length ? line[i] : "";
			sendString(0, TextJustification.LEFT, 2 + i * 1, l);
		}
	}

	public void lineInfo(final String title, final String lines) {
		final String[] line = lines.split("\\n");
		sendString(2, TextJustification.CENTER, 0, title);
		for (int i = 0; i < 3; i++) {
			final String l = i < line.length ? line[i] : "";
			sendString(1, TextJustification.LEFT, 2 + i * 2, l);
		}
	}

	public void functionInfo(final String details, final String functionName, final String lines) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, functionName);
		sendString(0, TextJustification.LEFT, 3, "");
		final String[] line = lines.split("\\n");
		for (int i = 0; i < 4; i++) {
			final String l = i < line.length ? line[i] : "";
			sendString(0, TextJustification.LEFT, 4 + i * 1, l);
		}
	}

	/** @return false if nothing was shown because the start-up logo is still up */
	public boolean showInfo(final DisplayInfo info, final Object... values) {
		if (logoBlock != -1 && System.currentTimeMillis() - logoBlock < 3000) {
			return false;
		}
		final List<Line> lines = info.getLines();
		for (final Line line : lines) {
			showLine(line);
		}
		return true;
	}

	public void showLine(final Line line) {
		sendString(line.getSize(), line.getJustification(), line.getOffset(), line.getViewText());
	}

	public void paramInfo(final String paramName, final String details) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(2, TextJustification.CENTER, 3, "");
		sendString(3, TextJustification.CENTER, 5, "");
	}

	public void paramInfo(final String paramName, final String value, final String details) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(0, TextJustification.CENTER, 3, "");
		sendString(2, TextJustification.CENTER, 4, value);
		sendString(0, TextJustification.CENTER, 6, "");
	}

	public void paramInfo(final String paramName, final int value, final String details, final int min, final int max) {
		paramInfo(paramName, value, details, min, max, null);
	}

	public void parameterInfo(final String element, final String parameterName, final double value,
			final String displayValue, final boolean biPolar) {
		sendString(0, TextJustification.CENTER, 0, element);
		sendString(2, TextJustification.CENTER, 1, parameterName);
		sendString(2, TextJustification.CENTER, 3, displayValue);
		sendString(0, TextJustification.CENTER, 5, "");
		if (biPolar) {
			barValue(value - 0.5, -0.5, 0.5);
		} else {
			barValue(value, 0, 1);
		}
	}

	public void paramInfo(final String paramName, final int value, final String details, final int min, final int max,
			final Integer offValue) {
		final boolean off = offValue != null && value == offValue.intValue();
		paramInfo(paramName, value, off ? "Off" : Integer.toString(value), details, min, max);
	}

	/** @param valueText what to show for the value; the bar still follows value within min..max */
	public void paramInfo(final String paramName, final int value, final String valueText, final String details,
			final int min, final int max) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(2, TextJustification.CENTER, 3, valueText);
		sendString(0, TextJustification.CENTER, 5, "");

		final int range = max - min;
		final double unit = (double) GENERAL_BAR_WIDTH / (double) range;
		final int bar = (int) Math.round(min + unit * (value - min));
		showBar(true, GENERAL_BAR_WIDTH, 1, Fill.Fifty, Fill.Empty, 6, 0, bar);
	}

	public void valueInfo(final String title, final String value) {
		sendString(2, TextJustification.CENTER, 0, title);
		sendString(3, TextJustification.CENTER, 2, value);
		sendString(2, TextJustification.CENTER, 6, "");
	}

	public void paramInfoDouble(final String paramName, final double value, final String details, final double min,
			final double max) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(2, TextJustification.CENTER, 3, Integer.toString((int) value));
		sendString(0, TextJustification.CENTER, 5, "");
		barValue(value, min, max);
	}

	public void paramInfoPercent(final String paramName, final double value, final String details, final double min,
			final double max) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(2, TextJustification.CENTER, 3, toPercent(value));
		sendString(0, TextJustification.CENTER, 5, "");
		barValue(value, min, max);
	}

	/** @param valueText what to show for the value; the bar still follows value within min..max */
	public void paramInfoText(final String paramName, final double value, final String valueText,
			final String details, final double min, final double max) {
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(2, TextJustification.CENTER, 3, valueText);
		sendString(0, TextJustification.CENTER, 5, "");
		barValue(value, min, max);
	}

	public void paramInfoDuration(final String paramName, final double duration, final String details,
			final double gridRes) {
		final double stepLen = duration / gridRes;
		sendString(0, TextJustification.CENTER, 0, details);
		sendString(2, TextJustification.CENTER, 1, paramName);
		sendString(2, TextJustification.CENTER, 3, String.format("%.2f", stepLen));
		sendString(0, TextJustification.CENTER, 5, "");
		sendString(3, TextJustification.CENTER, 6, "");
	}

	private void barValue(final double value, final double min, final double max) {
		final double range = max - min;
		final double unit = GENERAL_BAR_WIDTH / range;
		int start = 0;
		int end = 0;
		if (min < 0) {
			if (value < 0) {
				end = GENERAL_BAR_WIDTH / 2;
				start = end + (int) Math.round(unit * value);
			} else {
				start = GENERAL_BAR_WIDTH / 2;
				end = start + (int) Math.round(unit * value);
			}
		} else {
			end = (int) Math.round(unit * value);
		}
		showBar(true, GENERAL_BAR_WIDTH, 1, Fill.Fifty, Fill.Empty, 6, start, end);
	}

	private String toPercent(final double chance) {
		final int val = (int) Math.round(chance * 100);
		return Integer.toString(val) + "%";
	}

	/**
	 * SysEx data bytes must stay below 0x80, so text is reduced to printable ASCII: accents are
	 * stripped (é -> e), anything else that does not fit becomes '?'.
	 */
	static String toAscii(final String text) {
		if (text == null) {
			return "";
		}
		final String decomposed = Normalizer.normalize(text.replace("±", "+/-"), Normalizer.Form.NFD);
		final StringBuilder sb = new StringBuilder(decomposed.length());
		for (int i = 0; i < decomposed.length(); i++) {
			final char c = decomposed.charAt(i);
			if (Character.getType(c) == Character.NON_SPACING_MARK) {
				continue;
			}
			sb.append(c >= 0x20 && c < 0x7F ? c : '?');
		}
		return sb.toString();
	}

	public void sendString(final int fontSize, final TextJustification justification, final int placement,
			final String text) {
		if (inGraphicsMode) {
			clearScreen();
		}
		leaveIdle();
		writeString(fontSize, justification, placement, text);
		clearTask = -1;
	}

	private void writeString(final int fontSize, final TextJustification justification, final int placement,
			final String text) {
		if (placement > 7 || fontSize > 3) {
			return;
		}
		final String safeText = toAscii(text);
		final String fitText = safeText.length() > 20 ? safeText.substring(0, 20) : safeText;
		final byte[] sysex = new byte[fitText.length() + oledCmd.length + 5];
		System.arraycopy(oledCmd, 0, sysex, 0, oledCmd.length);
		sysex[sysex.length - 1] = SE_EN;
		sysex[6] = (byte) (fitText.length() + 3);
		sysex[7] = (byte) fontSize;
		sysex[8] = justification.getCode();
		sysex[9] = (byte) placement;
		for (int i = 0; i < fitText.length(); i++) {
			sysex[10 + i] = (byte) fitText.charAt(i);
		}
		midiOut.sendSysex(sysex);
		screenBlank = false;
	}

	public void notifyBlink(final int blinkTicks) {
		if (clearTask > 0 && System.currentTimeMillis() - clearTask > 1500) {
			clearScreen();
			clearTask = -1;
		}
		if (logoBlock > 0 && System.currentTimeMillis() - logoBlock > 3000) {
			logoBlock = -1;
			// take the logo down, unless something else has replaced it already
			if (inGraphicsMode) {
				clearScreen();
			}
		}
		updateIdleScreen();
	}

}
