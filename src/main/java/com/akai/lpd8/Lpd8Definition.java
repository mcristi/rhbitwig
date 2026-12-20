package com.akai.lpd8;

import java.util.UUID;

import com.bitwig.extension.api.PlatformType;
import com.bitwig.extension.controller.AutoDetectionMidiPortNamesList;
import com.bitwig.extension.controller.ControllerExtensionDefinition;
import com.bitwig.extension.controller.ControllerIcon;
import com.bitwig.extension.controller.api.ControllerHost;

public class Lpd8Definition extends ControllerExtensionDefinition {
    private static final UUID DRIVER_ID = UUID.fromString("960b69eb-8f88-44b6-ab00-60c86e39de5f");

    @Override
    public String getName() {
        return "Drum Sequencer - LPD8";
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
        return "LPD8 mk2";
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

    /** Nothing is sent to the LPD8. */
    @Override
    public int getNumMidiOutPorts() {
        return 0;
    }

    @Override
    public void listAutoDetectionMidiPortNames(final AutoDetectionMidiPortNamesList list,
                                               final PlatformType platformType) {
        list.add(new String[]{"LPD8 mk2"}, new String[]{});
    }

    @Override
    public Lpd8Extension createInstance(final ControllerHost host) {
        return new Lpd8Extension(this, host);
    }
}
