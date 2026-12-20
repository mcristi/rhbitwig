package com.akai.midimix;

import java.util.UUID;

import com.bitwig.extension.api.PlatformType;
import com.bitwig.extension.controller.AutoDetectionMidiPortNamesList;
import com.bitwig.extension.controller.ControllerExtensionDefinition;
import com.bitwig.extension.controller.ControllerIcon;
import com.bitwig.extension.controller.api.ControllerHost;

public class MidiMixDefinition extends ControllerExtensionDefinition {
    private static final UUID DRIVER_ID = UUID.fromString("52bb5fba-7b98-4754-b71f-d7c839df39ca");

    @Override
    public String getName() {
        return "Drum Sequencer - MIDI Mix";
    }

    @Override
    public String getAuthor() {
        return "mcristi";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public UUID getId() {
        return DRIVER_ID;
    }

    @Override
    public String getHardwareVendor() {
        return "Akai";
    }

    @Override
    public String getHardwareModel() {
        return "MIDI Mix";
    }

    /** 26 for the OSC server that listens on this computer only (OscServer.start(address, port)). */
    @Override
    public int getRequiredAPIVersion() {
        return 26;
    }

    @Override
    public ControllerIcon getIcon() {
        return ControllerIcon.PADS;
    }

    @Override
    public int getNumMidiInPorts() {
        return 1;
    }

    @Override
    public int getNumMidiOutPorts() {
        return 1;
    }

    @Override
    public void listAutoDetectionMidiPortNames(final AutoDetectionMidiPortNamesList list,
                                               final PlatformType platformType) {
        final String[] ports = {platformType == PlatformType.LINUX ? "MIDI Mix MIDI 1" : "MIDI Mix"};
        list.add(ports, ports);
    }

    @Override
    public MidiMixExtension createInstance(final ControllerHost host) {
        return new MidiMixExtension(this, host);
    }
}
