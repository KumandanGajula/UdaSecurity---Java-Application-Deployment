package com.udacity.catpoint.security.service;

import com.udacity.catpoint.image.service.ImageService;
import com.udacity.catpoint.security.data.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link SecurityService}.
 *
 * Every dependency (SecurityRepository, ImageService) is replaced with a Mockito mock
 * so each test exercises ONLY the SecurityService business logic in complete isolation.
 *
 * ┌─────┬──────────────────────────────────────────────────────────────────────────┐
 * │ Req │ Scenario verified                                                        │
 * ├─────┼──────────────────────────────────────────────────────────────────────────┤
 * │  1  │ Armed + inactive sensor activated               → PENDING_ALARM          │
 * │  2  │ Armed + PENDING_ALARM + inactive sensor activated → ALARM                │
 * │     │   [all sensors were off, one new one comes on]                           │
 * │  3  │ PENDING_ALARM + active sensor deactivated       → NO_ALARM              │
 * │  4  │ ALARM + sensor deactivated                      → alarm UNCHANGED        │
 * │  4  │ ALARM + sensor activated (inactive→active)      → alarm UNCHANGED        │
 * │  5  │ PENDING_ALARM + already-active sensor re-activated → ALARM              │
 * │     │   [one sensor was active and another is activated again]                 │
 * │  6  │ Already-inactive sensor deactivated             → alarm UNCHANGED        │
 * │  7  │ Cat detected + ARMED_HOME                       → ALARM                 │
 * │  8  │ No cat + no active sensors                      → NO_ALARM              │
 * │  8  │ No cat + at least one active sensor             → alarm UNCHANGED        │
 * │  9  │ System disarmed                                 → NO_ALARM              │
 * │ 10  │ System armed (HOME or AWAY)                     → all sensors inactive   │
 * │ 11  │ Cat detected while DISARMED, then ARMED_HOME    → ALARM                 │
 * │ 11  │ Cat detected while ARMED_AWAY, then ARMED_HOME  → ALARM                 │
 * ├─────┼──────────────────────────────────────────────────────────────────────────┤
 * │ COV │ Already-active sensor re-activated while ALARM  → alarm UNCHANGED        │
 * │ COV │ Already-active sensor re-activated while NO_ALARM → alarm UNCHANGED      │
 * └─────┴──────────────────────────────────────────────────────────────────────────┘
 */
@ExtendWith(MockitoExtension.class)
class SecurityServiceTest {

    @Mock private SecurityRepository securityRepository;
    @Mock private ImageService       imageService;

    private SecurityService securityService;

    /** Fresh inactive DOOR sensor, re-created before every test. */
    private Sensor sensor;

    @BeforeEach
    void setUp() {
        securityService = new SecurityService(securityRepository, imageService);
        sensor = new Sensor("Front Door", SensorType.DOOR);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Build a set of {@code count} sensors, all with the given active state. */
    private Set<Sensor> buildSensors(int count, boolean active) {
        Set<Sensor> set = new HashSet<>();
        for (int i = 0; i < count; i++) {
            Sensor s = new Sensor("Sensor-" + i, SensorType.DOOR);
            s.setActive(active);
            set.add(s);
        }
        return set;
    }

    // =========================================================================
    // Req 1 – Armed system: an INACTIVE sensor becomes ACTIVE → PENDING_ALARM
    //
    // Parameterised over ARMED_HOME and ARMED_AWAY — both must behave the same.
    // =========================================================================
    @ParameterizedTest(name = "[{0}] inactive sensor activated → PENDING_ALARM")
    @EnumSource(value = ArmingStatus.class, names = {"ARMED_HOME", "ARMED_AWAY"})
    @DisplayName("Req 1 – Armed + inactive sensor activated → PENDING_ALARM")
    void req1_inactiveSensorActivated_whenArmed_setPendingAlarm(ArmingStatus armingStatus) {
        when(securityRepository.getArmingStatus()).thenReturn(armingStatus);
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.NO_ALARM);

        securityService.changeSensorActivationStatus(sensor, true);

        verify(securityRepository).setAlarmStatus(AlarmStatus.PENDING_ALARM);
    }

    // =========================================================================
    // Req 2 – Armed + PENDING_ALARM: a fresh INACTIVE sensor is activated → ALARM
    //
    // Clarification: "the case where all sensors are deactivated and then one
    // gets activated" — system already in PENDING_ALARM, one more inactive sensor
    // transitions to active, pushing alarm to ALARM.
    // =========================================================================
    @ParameterizedTest(name = "[{0}] inactive sensor activated while PENDING → ALARM")
    @EnumSource(value = ArmingStatus.class, names = {"ARMED_HOME", "ARMED_AWAY"})
    @DisplayName("Req 2 – Armed + PENDING_ALARM + inactive sensor activated → ALARM")
    void req2_inactiveSensorActivated_whenArmedAndPending_setAlarm(ArmingStatus armingStatus) {
        when(securityRepository.getArmingStatus()).thenReturn(armingStatus);
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.PENDING_ALARM);

        securityService.changeSensorActivationStatus(sensor, true);

        verify(securityRepository).setAlarmStatus(AlarmStatus.ALARM);
    }

    // =========================================================================
    // Req 3 – PENDING_ALARM: active sensor deactivated → NO_ALARM
    // =========================================================================
    @Test
    @DisplayName("Req 3 – PENDING_ALARM + active sensor deactivated → NO_ALARM")
    void req3_activeSensorDeactivated_whenPending_setNoAlarm() {
        sensor.setActive(true);
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.PENDING_ALARM);

        securityService.changeSensorActivationStatus(sensor, false);

        verify(securityRepository).setAlarmStatus(AlarmStatus.NO_ALARM);
    }

    // =========================================================================
    // Req 4 – ALARM active: DEACTIVATING a sensor must NOT change the alarm
    //
    // Tip: "Activate sensor 1 → PENDING. Activate sensor 2 → ALARM.
    //       Now deactivate sensor 1 → alarm must NOT change."
    // =========================================================================
    @Test
    @DisplayName("Req 4 – ALARM active + sensor DEACTIVATED → alarm UNCHANGED")
    void req4_sensorDeactivated_whenAlarm_alarmUnchanged() {
        sensor.setActive(true);
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.ALARM);

        securityService.changeSensorActivationStatus(sensor, false);

        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Req 4 – ALARM active: ACTIVATING an inactive sensor must also NOT change alarm
    //
    // Tip: "any change in sensor state should not change the status from ALARM."
    // handleSensorActivated() hits the default branch → no setAlarmStatus call.
    // =========================================================================
    @Test
    @DisplayName("Req 4 – ALARM active + inactive sensor ACTIVATED → alarm UNCHANGED")
    void req4_inactiveSensorActivated_whenAlarm_alarmUnchanged() {
        // sensor starts inactive; alarm is already ALARM
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.ARMED_HOME);
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.ALARM);

        securityService.changeSensorActivationStatus(sensor, true);

        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Req 5 – Already-active sensor re-activated while system is PENDING → ALARM
    //
    // Clarification: "the case where one sensor is ALREADY active and then another
    // gets activated" — modelled by calling changeSensorActivationStatus with
    // active=true on a sensor whose active flag is already TRUE.
    // =========================================================================
    @Test
    @DisplayName("Req 5 – Already-active sensor re-activated + PENDING_ALARM → ALARM")
    void req5_alreadyActiveSensorReactivated_whenPending_setAlarm() {
        sensor.setActive(true);   // sensor is already active (active→active path)
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.PENDING_ALARM);

        securityService.changeSensorActivationStatus(sensor, true);

        verify(securityRepository).setAlarmStatus(AlarmStatus.ALARM);
    }

    // =========================================================================
    // Req 6 – Already-inactive sensor deactivated → no alarm change
    // =========================================================================
    @Test
    @DisplayName("Req 6 – Already-inactive sensor deactivated → alarm UNCHANGED")
    void req6_alreadyInactiveSensorDeactivated_alarmUnchanged() {
        sensor.setActive(false); // already inactive

        securityService.changeSensorActivationStatus(sensor, false);

        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Req 7 – Image contains a cat + system is ARMED_HOME → ALARM
    // =========================================================================
    @Test
    @DisplayName("Req 7 – Cat detected + ARMED_HOME → ALARM")
    void req7_catDetected_whenArmedHome_setAlarm() {
        when(imageService.imageContainsCat(any(BufferedImage.class), anyFloat()))
                .thenReturn(true);
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.ARMED_HOME);

        securityService.processImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));

        verify(securityRepository).setAlarmStatus(AlarmStatus.ALARM);
    }

    // =========================================================================
    // Req 8 – No cat AND no active sensors → NO_ALARM
    //
    // "as long as the sensors are not active" — satisfied by empty sensor set.
    // =========================================================================
    @Test
    @DisplayName("Req 8 – No cat + no active sensors → NO_ALARM")
    void req8_noCat_noActiveSensors_setNoAlarm() {
        when(imageService.imageContainsCat(any(BufferedImage.class), anyFloat()))
                .thenReturn(false);
        when(securityRepository.getSensors()).thenReturn(new HashSet<>());

        securityService.processImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));

        verify(securityRepository).setAlarmStatus(AlarmStatus.NO_ALARM);
    }

    // =========================================================================
    // Req 8 (guard) – No cat BUT an active sensor exists → alarm must NOT be cleared
    //
    // Tip: "Arm, scan cat, activate sensor, scan no-cat → system stays in alarm."
    // =========================================================================
    @Test
    @DisplayName("Req 8 – No cat BUT active sensor present → alarm NOT cleared")
    void req8_noCat_withActiveSensor_alarmNotCleared() {
        when(imageService.imageContainsCat(any(BufferedImage.class), anyFloat()))
                .thenReturn(false);
        when(securityRepository.getSensors()).thenReturn(buildSensors(1, true));

        securityService.processImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));

        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Req 9 – System disarmed → NO_ALARM (always)
    // =========================================================================
    @Test
    @DisplayName("Req 9 – System disarmed → NO_ALARM")
    void req9_systemDisarmed_setNoAlarm() {
        securityService.setArmingStatus(ArmingStatus.DISARMED);

        verify(securityRepository).setAlarmStatus(AlarmStatus.NO_ALARM);
    }

    // =========================================================================
    // Req 10 – System armed (HOME or AWAY) → every sensor reset to inactive
    //
    // Tip: "Activate sensors while disarmed, then arm → all sensors go inactive."
    // Parameterised over both armed states.
    // =========================================================================
    @ParameterizedTest(name = "[{0}] arming resets all sensors to inactive")
    @EnumSource(value = ArmingStatus.class, names = {"ARMED_HOME", "ARMED_AWAY"})
    @DisplayName("Req 10 – System armed → all sensors reset to inactive")
    void req10_systemArmed_allSensorsResetToInactive(ArmingStatus armingStatus) {
        Set<Sensor> activeSensors = buildSensors(3, true);
        when(securityRepository.getSensors()).thenReturn(activeSensors);

        securityService.setArmingStatus(armingStatus);

        activeSensors.forEach(s ->
                assertFalse(s.getActive(),
                        s.getName() + " must be inactive after arming to " + armingStatus));
    }

    // =========================================================================
    // Req 11 – Cat detected while DISARMED, then system armed to ARMED_HOME → ALARM
    //
    // Tip: "DISARMED: scan until cat detected. Then switch to ARMED_HOME → ALARM."
    // Uses the catDetectedInLastScan flag inside SecurityService.
    // =========================================================================
    @Test
    @DisplayName("Req 11 – Cat detected while DISARMED, then armed to ARMED_HOME → ALARM")
    void req11_catDetectedWhileDisarmed_thenArmedHome_setAlarm() {
        // Step 1: scan an image with a cat while DISARMED
        when(imageService.imageContainsCat(any(BufferedImage.class), anyFloat()))
                .thenReturn(true);
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.DISARMED);
        // catDetected() takes the else-branch (DISARMED ≠ ARMED_HOME) → checks sensors
        when(securityRepository.getSensors()).thenReturn(new HashSet<>());

        securityService.processImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));

        // Step 2: arm to ARMED_HOME — catDetectedInLastScan==true must fire ALARM
        securityService.setArmingStatus(ArmingStatus.ARMED_HOME);

        verify(securityRepository).setAlarmStatus(AlarmStatus.ALARM);
    }

    // =========================================================================
    // Req 11 – Cat detected while ARMED_AWAY, then switched to ARMED_HOME → ALARM
    //
    // Tip explicitly names ARMED_AWAY as another valid starting state.
    // =========================================================================
    @Test
    @DisplayName("Req 11 – Cat detected while ARMED_AWAY, then switched to ARMED_HOME → ALARM")
    void req11_catDetectedWhileArmedAway_thenArmedHome_setAlarm() {
        // Step 1: scan an image with a cat while ARMED_AWAY
        when(imageService.imageContainsCat(any(BufferedImage.class), anyFloat()))
                .thenReturn(true);
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.ARMED_AWAY);
        // catDetected() else-branch (ARMED_AWAY ≠ ARMED_HOME) → checks sensors
        when(securityRepository.getSensors()).thenReturn(new HashSet<>());

        securityService.processImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));

        // Step 2: switch to ARMED_HOME — catDetectedInLastScan==true must fire ALARM
        securityService.setArmingStatus(ArmingStatus.ARMED_HOME);

        verify(securityRepository).setAlarmStatus(AlarmStatus.ALARM);
    }

    // =========================================================================
    // Coverage – Already-active sensor re-activated while alarm is ALARM → no change
    //
    // This covers the false-branch of the inner-if inside the (wasActive && active)
    // block of changeSensorActivationStatus: the condition is evaluated but
    // setAlarmStatus is NOT called because the current state is already ALARM,
    // not PENDING_ALARM.
    // =========================================================================
    @Test
    @DisplayName("Coverage – Already-active sensor re-activated while ALARM → alarm UNCHANGED")
    void coverage_alreadyActiveSensorReactivated_whenAlarm_alarmUnchanged() {
        sensor.setActive(true);   // active → active path enters the third else-if
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.ALARM);

        securityService.changeSensorActivationStatus(sensor, true);

        // Inner condition (PENDING_ALARM) is false → setAlarmStatus never called
        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Coverage – Already-active sensor re-activated while alarm is NO_ALARM → no change
    //
    // Exercises the same false-branch with NO_ALARM as the current alarm status,
    // ensuring 100% branch coverage of the third else-if block.
    // =========================================================================
    @Test
    @DisplayName("Coverage – Already-active sensor re-activated while NO_ALARM → alarm UNCHANGED")
    void coverage_alreadyActiveSensorReactivated_whenNoAlarm_alarmUnchanged() {
        sensor.setActive(true);   // active → active path
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.NO_ALARM);

        securityService.changeSensorActivationStatus(sensor, true);

        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Edge – Sensor activated while DISARMED → alarm untouched
    //
    // Covers the early-return path in handleSensorActivated() when DISARMED.
    // =========================================================================
    @Test
    @DisplayName("Edge – Sensor activated while DISARMED → alarm UNCHANGED")
    void edge_sensorActivated_whenDisarmed_alarmUnchanged() {
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.DISARMED);

        securityService.changeSensorActivationStatus(sensor, true);

        verify(securityRepository, never()).setAlarmStatus(any(AlarmStatus.class));
    }

    // =========================================================================
    // Edge – Cat detected + ARMED_AWAY → NO_ALARM  (only ARMED_HOME triggers ALARM)
    // =========================================================================
    @Test
    @DisplayName("Edge – Cat detected + ARMED_AWAY → NO_ALARM (not ALARM)")
    void edge_catDetected_whenArmedAway_setNoAlarm() {
        when(imageService.imageContainsCat(any(BufferedImage.class), anyFloat()))
                .thenReturn(true);
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.ARMED_AWAY);
        when(securityRepository.getSensors()).thenReturn(new HashSet<>());

        securityService.processImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB));

        verify(securityRepository).setAlarmStatus(AlarmStatus.NO_ALARM);
        verify(securityRepository, never()).setAlarmStatus(AlarmStatus.ALARM);
    }

    // =========================================================================
    // Edge – Every SensorType behaves identically: activation while armed → PENDING_ALARM
    // =========================================================================
    @ParameterizedTest(name = "SensorType {0} activated while armed → PENDING_ALARM")
    @EnumSource(SensorType.class)
    @DisplayName("Edge – All SensorTypes: activation while armed → PENDING_ALARM")
    void edge_allSensorTypes_activated_whenArmed_setPendingAlarm(SensorType type) {
        Sensor s = new Sensor("S", type);
        when(securityRepository.getArmingStatus()).thenReturn(ArmingStatus.ARMED_AWAY);
        when(securityRepository.getAlarmStatus()).thenReturn(AlarmStatus.NO_ALARM);

        securityService.changeSensorActivationStatus(s, true);

        verify(securityRepository).setAlarmStatus(AlarmStatus.PENDING_ALARM);
    }

    // =========================================================================
    // Edge – Disarming does NOT reset sensors (only arming does)
    // =========================================================================
    @Test
    @DisplayName("Edge – Disarming does NOT reset sensors to inactive")
    void edge_disarming_doesNotResetSensors() {
        securityService.setArmingStatus(ArmingStatus.DISARMED);

        verify(securityRepository, never()).updateSensor(any(Sensor.class));
    }
}
