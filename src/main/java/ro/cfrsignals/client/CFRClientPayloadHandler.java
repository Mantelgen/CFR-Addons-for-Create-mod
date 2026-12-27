package ro.cfrsignals.client;

import net.minecraft.client.Minecraft;
import ro.cfrsignals.client.renderer.CFRCrossingCoverage;
import ro.cfrsignals.client.screen.CFRCrossingConfigurationScreen;
import ro.cfrsignals.client.screen.CFRSignalConfigurationScreen;
import ro.cfrsignals.client.screen.CFRTracksideSignScreen;
import ro.cfrsignals.network.CrossingConfigurationPayload;
import ro.cfrsignals.network.OpenSignalConfigurationPayload;
import ro.cfrsignals.network.TracksideSignPayload;

public final class CFRClientPayloadHandler {
    private CFRClientPayloadHandler() {
    }

    public static void openSignalConfiguration(OpenSignalConfigurationPayload payload) {
        CFRSignalConfigurationScreen.open(payload);
    }

    public static void openCrossingConfiguration(CrossingConfigurationPayload.Open payload) {
        Minecraft.getInstance().setScreen(new CFRCrossingConfigurationScreen(payload));
    }

    public static void showCrossingCoverage(CrossingConfigurationPayload.Coverage payload) {
        CFRCrossingCoverage.show(payload);
    }

    public static void openTracksideSign(TracksideSignPayload.Open payload) {
        CFRTracksideSignScreen.open(payload);
    }
}
