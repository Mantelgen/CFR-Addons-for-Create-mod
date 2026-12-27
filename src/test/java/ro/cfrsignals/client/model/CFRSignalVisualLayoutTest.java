package ro.cfrsignals.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import ro.cfrsignals.config.AuxiliaryIndicator;
import ro.cfrsignals.config.CFRSignalConfiguration;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.config.IdentificationPlatePosition;
import ro.cfrsignals.config.SignalHeadAlignment;
import ro.cfrsignals.config.SignalMount;
import ro.cfrsignals.config.SignalOptionCompatibility;

final class CFRSignalVisualLayoutTest {
    @Test
    void slopedLadderJoinsAcrossSectionsAndKeepsItsSupportsOnTheMast() {
        float rail = 9.85F / 16;
        for (int above = 1; above <= 12; above++) {
            assertEquals(CFRLadderModel.ladderOffset(above, 1, rail),
                    CFRLadderModel.ladderOffset(above - 1, 0, rail));
            assertTrue(CFRLadderModel.ladderOffset(above, 0, rail)
                    > CFRLadderModel.ladderOffset(above, 1, rail));
            assertEquals(0, CFRLadderModel.ladderOffset(above, 0.5F, 9.1F / 16));
        }
    }

    @Test
    void modernHeadHasALargerFaceAndStaysInFrontOfMast() {
        var layout = CFRSignalVisualLayout.headLayout(CFRSignalConfiguration.defaults());
        assertEquals(1.5, layout.top() - layout.bottom(), 0.00001);
        assertEquals(0.75, layout.scale() * 7.5 / 16, 0.00001);
        assertTrue(CFRSignalVisualLayout.headForwardOffsetZ() < 0.0D);
    }

    @Test
    void tmvCurrentAndAdvanceSpeedDisplaysClearTheLampsAndTheOverheadBeam() {
        var tmv = CFRSignalConfiguration.defaults().withFamily(SignalFamily.TMV);
        var current = CFRSignalVisualLayout.headLayout(tmv.withAuxiliaryIndicator(AuxiliaryIndicator.SPEED_60));
        var advance = CFRSignalVisualLayout.headLayout(tmv.withAuxiliaryIndicator(AuxiliaryIndicator.NEXT_SPEED_60));
        assertTrue(current.hasUpperPanel() && current.hasLowerPanel());
        assertTrue(!advance.hasUpperPanel() && advance.hasLowerPanel());
        assertEquals(advance.bottom(), current.bottom());
        assertTrue(current.upperPanelY() - 5.0 / 16 > 1);
        assertTrue(current.lowerPanelY() < 0);

        var hanging = CFRSignalVisualLayout.headLayout(tmv.withMount(SignalMount.CANTILEVER)
                .withAuxiliaryIndicator(AuxiliaryIndicator.SPEED_60));
        assertTrue(!hanging.hasUpperPanel() && hanging.hasLowerPanel());
        assertTrue(hanging.top() < 1);
    }

    @Test
    void plateClearsTheHeadAndAnyFittedPanelOnEveryMount() {
        for (SignalFamily family : SignalFamily.values()) {
            if (family == SignalFamily.MECHANICAL_SEMAPHORE || family == SignalFamily.EMERGENCY) {
                continue;
            }
            for (SignalMount mount : SignalOptionCompatibility.allowedMounts(family)) {
                for (AuxiliaryIndicator indicator : SignalOptionCompatibility.allowedIndicators(family)) {
                    var config = CFRSignalConfiguration.defaults().withFamily(family)
                            .withMount(mount).withAuxiliaryIndicator(indicator);
                    var layout = CFRSignalVisualLayout.headLayout(config);
                    double previous = Double.NEGATIVE_INFINITY;
                    for (var position : new IdentificationPlatePosition[]{
                            IdentificationPlatePosition.LOW, IdentificationPlatePosition.NORMAL,
                            IdentificationPlatePosition.HIGH}) {
                        double offset = CFRSignalVisualLayout.plateOffset(config.withIdentificationPlatePosition(position));
                        assertTrue(offset > previous);
                        assertTrue(offset + 3 * CFRSignalVisualLayout.plateScale(mount) / 16 < layout.bottom());
                        previous = offset;
                    }
                }
            }
        }
    }

    @Test
    void mechanicalSemaphoreIsEnlarged() {
        assertEquals(1.15F, CFRSignalVisualLayout.mechanicalSemaphoreScale());
    }

    @Test
    void mechanicalArmSideUsesARealLateralMirror() {
        assertEquals(-1.0F, CFRSignalVisualLayout.mechanicalArmScaleX(SignalHeadAlignment.LEFT));
        assertEquals(1.0F, CFRSignalVisualLayout.mechanicalArmScaleX(SignalHeadAlignment.RIGHT));
        assertEquals(1.0F, CFRSignalVisualLayout.mechanicalArmScaleX(SignalHeadAlignment.CENTER));
    }

    @Test
    void inlineMechanicalSemaphoreProjectsInFrontOfContinuousPole() {
        assertEquals(-6.0D / 16.0D, CFRSignalVisualLayout.mechanicalInlineForwardOffsetZ());
        assertTrue(
                CFRSignalVisualLayout.mechanicalInlineForwardOffsetZ()
                        < CFRSignalVisualLayout.headForwardOffsetZ()
        );
    }

    @Test
    void identificationTextShrinksOnlyWhenNeeded() {
        assertEquals(1.6F, CFRSignalVisualLayout.identificationPlateScale());
        assertEquals(1.2F, CFRSignalVisualLayout.bridgeIdentificationPlateScale());
        assertTrue(CFRSignalVisualLayout.identificationTextOffsetZ() < 5.62D / 16.0D);
        assertEquals(180.0F, CFRSignalVisualLayout.identificationTextYRotation());
        assertEquals(0.0125F, CFRSignalVisualLayout.identificationTextScale(20));
        assertEquals(0.006875F, CFRSignalVisualLayout.identificationTextScale(48), 0.000001F);
    }

    @Test
    void identificationTextIsSkippedBeyondReadableDistance() {
        assertTrue(CFRSignalVisualLayout.shouldRenderIdentificationText(48.0D * 48.0D));
        assertEquals(false, CFRSignalVisualLayout.shouldRenderIdentificationText(48.01D * 48.01D));
    }

    @Test
    void platePositionsAreOrderedAndFamilyAware() {
        double modernNormal = CFRSignalVisualLayout.identificationPlateOffsetY(
                SignalFamily.TWO_LIGHT,
                5,
                IdentificationPlatePosition.NORMAL
        );
        assertTrue(CFRSignalVisualLayout.identificationPlateOffsetY(
                SignalFamily.TWO_LIGHT,
                5,
                IdentificationPlatePosition.HIGH
        ) > modernNormal);
        assertTrue(CFRSignalVisualLayout.identificationPlateOffsetY(
                SignalFamily.TWO_LIGHT,
                5,
                IdentificationPlatePosition.LOW
        ) < modernNormal);
        assertEquals(
                4.05D,
                CFRSignalVisualLayout.identificationPlateOffsetY(
                        SignalFamily.MECHANICAL_SEMAPHORE,
                        6,
                        IdentificationPlatePosition.NORMAL
                )
        );

        double wallNormal = CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                SignalMount.WALL,
                IdentificationPlatePosition.NORMAL
        );
        assertTrue(CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                SignalMount.WALL,
                IdentificationPlatePosition.HIGH
        ) > wallNormal);
        assertTrue(CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                SignalMount.WALL,
                IdentificationPlatePosition.LOW
        ) < wallNormal);

        double bridgeNormal = CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                SignalMount.CANTILEVER,
                IdentificationPlatePosition.NORMAL
        );
        assertEquals(-0.25D, bridgeNormal);
        assertTrue(CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                SignalMount.CANTILEVER,
                IdentificationPlatePosition.HIGH
        ) > bridgeNormal);
        assertTrue(CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                SignalMount.CANTILEVER,
                IdentificationPlatePosition.LOW
        ) < bridgeNormal);
        assertEquals(
                bridgeNormal,
                CFRSignalVisualLayout.identificationPlateOffsetFromHead(
                        SignalMount.POLE_INLINE,
                        IdentificationPlatePosition.NORMAL
                )
        );
    }

    @Test
    void lateralAlignmentRemainsSymmetric() {
        assertEquals(
                -CFRSignalVisualLayout.headOffsetX(SignalHeadAlignment.LEFT),
                CFRSignalVisualLayout.headOffsetX(SignalHeadAlignment.RIGHT)
        );
        assertEquals(0.0D, CFRSignalVisualLayout.headOffsetX(SignalHeadAlignment.CENTER));
    }

    @Test
    void dwarfHeadIsLoweredOntoItsBase() {
        double dwarfBaseTop = 5.0D / 16.0D;
        double shuntingScale = 0.82D * 0.72D;
        double scaledHeadBottom = CFRSignalVisualLayout.dwarfHeadOffsetY()
                + 0.5D / 16.0D * shuntingScale;

        assertTrue(scaledHeadBottom <= dwarfBaseTop);
    }
}
