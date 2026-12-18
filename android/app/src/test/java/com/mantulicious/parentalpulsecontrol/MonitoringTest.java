package com.mantulicious.parentalpulsecontrol;

import static org.junit.Assert.*;

import com.mantulicious.parentalpulsecontrol.monitoring.BleHeartRateSourceKt;
import com.mantulicious.parentalpulsecontrol.monitoring.WarningEngine;
import com.mantulicious.parentalpulsecontrol.monitoring.WarningState;
import org.junit.Test;

public class MonitoringTest {
    @Test
    public void parsesBothWidthsAndRejectsBadPackets() {
        assertEquals(Integer.valueOf(200), BleHeartRateSourceKt.parseHeartRate(new byte[] {0, (byte) 200}));
        assertEquals(Integer.valueOf(300), BleHeartRateSourceKt.parseHeartRate(new byte[] {1, 44, 1}));
        assertNull(BleHeartRateSourceKt.parseHeartRate(new byte[] {0}));
        assertNull(BleHeartRateSourceKt.parseHeartRate(new byte[] {1, 44}));
        assertNull(BleHeartRateSourceKt.parseHeartRate(new byte[] {0, 0}));
    }

    @Test
    public void alertsOncePerLevelAndRearmsBelowHysteresis() {
        WarningEngine engine = new WarningEngine(180, 30);
        assertNull(engine.update(149));
        assertEquals(WarningState.WARNING, engine.update(150));
        assertNull(engine.update(151));
        assertEquals(WarningState.MAXIMUM, engine.update(180));
        assertNull(engine.update(160));
        assertNull(engine.update(181));
        assertNull(engine.update(148));
        assertNull(engine.update(150));
        assertNull(engine.update(146));
        assertEquals(WarningState.WARNING, engine.update(150));
        assertFalse(WarningEngine.Companion.isValid(59, 20));
        assertFalse(WarningEngine.Companion.isValid(180, 25));
    }
}
