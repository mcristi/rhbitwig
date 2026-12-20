## Akai Fire differences from upstream

### Pads
- Shift + Pad ⇒ cycle and apply color from a predefined color list 
- The Pattern up / down LEDs are lit only if the page in that direction has at least one pad with a device on it (the buttons still work on empty pages)
- Pattern up / down shows the keys of the new pad page on the display (e.g. E2 - G3) and how many of its pads are in use
- Pressing an empty pad of the Drum Machine sets it up for a synth or sample: a Note Transpose followed by an empty Komplete Kontrol (VST3), with a random color from the Shift + Pad list and named after its key (e.g. A#1). The Note Transpose moves the pad's key to C3 (e.g. +14 semitones on A#1), so that samples play at their original pitch
- Shift + Clip ⇒ cycle and apply color from a predefined color list
- Pressing a clip pad (new clip, or Copy + clip) whose scene does not exist yet adds the missing scenes to the project first
- Shift + Last step => duplicate clip content
- Shift + Copy + Clip ⇒ copy only the selected pad's pattern (visible page, with all note values) into that clip, onto the same pad. An empty slot gets a clip of the same length first
- Step colors reflect the note velocity: pad color at the normal velocity, fading to a darker, grayish color for lower velocities and to a darker, more saturated color up to the accent velocity
- New clip action (on pressing empty pad) copies the nearest clip before it to preserve automations; without one it creates an empty clip of 4 beats. Either way the new clip is selected. With Select, Shift or Delete held an empty pad does nothing
- Delete + Clip ⇒ clear the notes of the clip, keeping the clip and its length; Shift + Delete + Clip ⇒ delete the clip (API 26, needs Bitwig Studio 6.2+)
- While nothing else is on the display and a clip of the track plays, it shows the track, the clip, how often it has looped (counted like the launcher: the first pass is Loop 1) and a bar with how far it is (API 26 Beta API, needs Bitwig Studio 6.2+)

### Buttons
- Accent value is reflected on the note repeat
- Metronome is mapped to metronome button
- Pin track instead of pin clip
- Start: continue play instead of start
- Shift + Select mode: toggle normal / alternative mode
- While Shift alone is held (not with Select, Copy, Delete or Last Step) the step pads show which steps have operators: orange = chance, yellow = repeats, green = recurrence, blue = an "if" condition (e.g. Fill on), red = more than one; notes without operators are white, the playhead has the pad's color
- Shift + Grid left / right: previous / next page of 32 steps, for clips longer than 32 steps (Grid left / right alone moves the notes of the visible page)
- Holding steps and touching an encoder or pressing the mode button keeps the steps on release

### Encoders
- New mode: User 2 - first 4 macros from the first device in chain
- New alternate mode: User 2 - last 4 macros from the first device in chain
- Device param names are reflected on the screen
- Repeats are shown like in Bitwig (Off, 2, 3, ... 16). 
- While a step is held and an encoder is used, the second pad row shows the value, colored by encoder like Bitwig's remote controls. It stays until all steps are released and shows the step pressed last, so holding another step switches to its value. Pressing a pad of that row sets the value for all held steps:
  - Velocity (red): 16 pads, 8 per pad, pad 16 = 127
  - Chance (orange): 16 pads, pad 4 = 25%, pad 8 = 50%, pad 16 = 100%
  - Repeats (yellow): as many pads as repeats, the first pad switches them off
  - Recurrence (green): pattern editor as before. The last pad of the row switches the step between Fill on (blue) and Always (grey)
- Modes will reflect step or pad mode and cycle accordingly

### Select mode
- Select + Pad: select the relevant instrument device in the currently selected drum chain for the given pad

### Solo mode
- Activate layer by dedicated `Solo` button (instead of retrigger button) 
- Layer is active while the button is pressed. Pin the layer by pressing Shift + Solo.
- Keep clip colors in solo mode

### Mute mode
- Activate layer by dedicated `Mute` button. (instead of resolution button) 
- Layer is active while the button is pressed. Pin the layer by pressing Shift + Mute.
- Keep clip colors in mute mode

### Mute / solo reset
- In the mute and solo layers the LED next to the Select button is green if no pad is muted (soloed) and red if at least one is
- In those layers the Select button unmutes (unsolos) all pads

### Copy mode
- Copy mode: copy the first selected step to the clipboard
- Paste mode: while keeping the copy button pressed paste the copied step to the selected current step

### Select knob
What the knob does depends on the mode; the first that applies wins: step held, Shift, note repeat, pad.

#### Pad (default)
- Turn: affects the currently selected drum rack device as follows:
  - if 1st in chain is a Sampler: change in steps the 5th param (Pitch)
  - if 1st in chain is a Drum Device (e.g. V9 Kick): change in steps the 1st param (Tune)
  - if 1st in chain is Note Transpose: change in steps the 2nd param (Semis)
- Push: reset that parameter (Tune / Pitch) to its default; for a Note Transpose, back to the original pitch of the sample (pad key moved to C3)

#### Note Repeat enabled
- Turn: change note repeat rate value
- Push: note repeat rate back to 1/16

#### Shift held
- Turn: change grid resolution
- Push: grid resolution back to 1/16

#### Step held: nudge (API 26, needs Bitwig Studio 6.2+)
- Turn: nudge the note off the grid, earlier (left) or later (right), by 1% of a step per click, up to 44% either way. With several steps held all of them are nudged
- Shift + turn: nudge by 0.25% per click. Shift pressed while a step is held does not switch the steps to the operator view and does not show the Shift help on the display
- Push: note back on the grid
- The step is not removed when released
- While nudging, the second pad row shows the nudge of the step pressed last as a pair of purple pads: pads 8 and 9 for a note on the grid, moving one pad to the left or right per 1/16 of a step (6.25%). In between the pair glides: the pad it leaves fades out while the next one fades in
- Pressing pad 8 or 9 of that row puts the note back on the grid, the other pads set the nudge directly, in steps of 6.25%
- Moving the pattern (Grid left / right) and copying steps, pads or clips keep the nudge of the notes

### General
- Connected controllers indicator shows the pads icon (API 26, needs Bitwig Studio 6.2+)
- The extension is flagged as using Beta API: the clip progress and loop count of the idle display are still Beta API in Bitwig Studio 6.2, and without the flag the extension does not start. Beta API may change or go away, so the extension may stop loading after a Bitwig update

## Akai MIDI Mix
- An Akai MIDI Mix (extension "Drum Sequencer - MIDI Mix") shapes the sound of 8 pads of the Drum Machine: faders = pad volume, master fader = track volume, bank left / right = next / previous 8 pads
- The three knobs of a channel (top to bottom) have three layouts, remembered per pad: hybrid (default, no LED) = 2nd remote control of the pad's first device, send 1, send 2; parameters (mute button, amber LED) = 1st, 2nd, 3rd remote control (for a pad that starts with a Note Transpose: its 2nd remote control, then the 1st and 2nd of the device after it); sends (rec arm button, red LED) = send 1, 2, 3. Pressing the lit button goes back to hybrid
- Solo button: mapping mode for the plug-in on the pad that is selected in Bitwig, if it is one of the 8 on the MIDI Mix (the device after its Note Transpose). Its remote controls 1 and 2 that are still empty are mapped. If both are mapped already, a new remote controls page is created for the plug-in, the MIDI Mix switches to it and the two are mapped there (Bitwig does not let a script delete or overwrite a mapping; the old page stays and can be removed in Bitwig). The pad goes to the parameters layout and its mute button flashes slowly (the Solo button's own LED cannot be switched by software); the next parameters touched in Bitwig (by mouse on the plug-in or from another controller) become remote control 1 and 2, which that layout has on knobs 2 and 3. The mute button flashes fast twice for each. Pressing Solo again, or any mute or rec arm button, cancels
- Without the Fire: it works on the Drum Machine of the selected track, the bank buttons go 8 pads up or down, and nothing is shown or flashed
- With the Fire: the 8 pads of the MIDI Mix always are the left or the right half of the 16 pads on the Fire. Its bank buttons go from half to half and take the Fire's page along; the Fire's Pattern up / down take the MIDI Mix along. Select + pad on the Fire, and setting up an empty pad, also bring the MIDI Mix to the half that pad is on. Each change flashes the 8 pads on the Fire white three times
- With the Fire: whatever is moved on the MIDI Mix is shown on the Fire's display: pad, parameter, value and a bar; the knob layout after a switch; and the key range of the 8 pads after a bank change
- The stand-alone MIDI Mix extension has to be switched off in Bitwig when this one is used

## Akai LPD8 mk2
- An Akai LPD8 mk2 has the extension "Drum Sequencer - LPD8" (MIDI input only, nothing is sent to it)
- Pads in note mode: the notes go to Bitwig as they are
- Pads in CC mode (CC 71 - 78): they play the 8 drum pads the MIDI Mix is on, with the value the pad sends as velocity. Without the MIDI Mix they play the first 8 of the Fire's 16 pads; without the Fire too, the 8 pads from C1 up on the selected track. With the drum track armed the hits arrive as played notes and can be recorded; with it not armed they are played on the track directly, so they are heard anyway (but not recorded)
- Knobs: mapped by hand in Bitwig
- The stand-alone LPD8 extension has to be switched off in Bitwig when this one is used

## Three extensions, linked over OSC
- The Fire, the MIDI Mix and the LPD8 mk2 each have an extension of their own now (one file, `DrumSequencer.bwextension`, three controllers in Bitwig: "Drum Sequencer", "Drum Sequencer - MIDI Mix", "Drum Sequencer - LPD8"). Each works with only its own controller connected; before, all three had to be on
- When more than one of them runs they behave as before, as described below: they tell each other over OSC what the others need to know. Each listens on a UDP port of this computer only (127.0.0.1; Fire 9471, MIDI Mix 9472, LPD8 9473) (API 26, needs Bitwig Studio 6.2+). The order in which they start does not matter, and one can be connected or switched off later. If a port is taken by another program, that extension says so in the controller script console and works on its own
- What is shared: the Fire's page of 16 pads, the 8 pads the MIDI Mix is on, the pads to flash and the texts for the Fire's display, and the track the Fire is pinned to
- Pinned track: the MIDI Mix and the LPD8 go to the track the Fire is pinned to and stay there; unpinned, all three follow the track selected in Bitwig. This reaches the first 128 tracks of the project (counted with the tracks inside groups); for a track pinned beyond that the other two stay on the selected track
- In Bitwig's controller settings the old "Fire + MIDIMix + LPD8" controller becomes the Fire alone (one MIDI in / out); the MIDI Mix and the LPD8 have to be added once (they are found automatically by their port names)
