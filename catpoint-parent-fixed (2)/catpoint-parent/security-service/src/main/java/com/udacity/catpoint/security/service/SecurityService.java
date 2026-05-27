package com.udacity.catpoint.security.service;

import com.udacity.catpoint.image.service.ImageService;
import com.udacity.catpoint.security.application.StatusListener;
import com.udacity.catpoint.security.data.AlarmStatus;
import com.udacity.catpoint.security.data.ArmingStatus;
import com.udacity.catpoint.security.data.SecurityRepository;
import com.udacity.catpoint.security.data.Sensor;

import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;

/**
 * Service that receives information about changes to the security system.
 * Responsible for forwarding updates to the repository and making decisions
 * about changing the system state.
 *
 * Bug fixes applied:
 *  - Req 4:  Deactivating a sensor while alarm is ALARM must NOT change state.
 *  - Req 5:  Re-activating an already-active sensor while PENDING → ALARM.
 *  - Req 8:  No-cat scan must NOT clear alarm when sensors are still active.
 *  - Req 11: Arming to ARMED_HOME after a cat was detected → ALARM.
 */
public class SecurityService {

    private final ImageService        imageService;
    private final SecurityRepository  securityRepository;
    private final Set<StatusListener> statusListeners = new HashSet<>();

    /**
     * Tracks whether the most recent camera scan detected a cat.
     * Required for Req 11: if the system is armed-home AFTER a cat was detected
     * while disarmed, the alarm must still be triggered.
     */
    private boolean catDetectedInLastScan = false;

    public SecurityService(SecurityRepository securityRepository, ImageService imageService) {
        this.securityRepository = securityRepository;
        this.imageService       = imageService;
    }

    /**
     * Sets the current arming status for the system.
     * Disarming always clears the alarm.
     * Arming resets all sensors to inactive and, if ARMED_HOME with a prior cat
     * detection, triggers the alarm immediately (Req 11).
     */
    public void setArmingStatus(ArmingStatus armingStatus) {
        if (armingStatus == ArmingStatus.DISARMED) {
            // Req 9: disarming → NO_ALARM always
            setAlarmStatus(AlarmStatus.NO_ALARM);
        } else {
            // Req 10: arming → reset every sensor to inactive
            // Copy to a new list first to avoid ConcurrentModificationException
            new ArrayList<>(getSensors()).forEach(s -> {
                s.setActive(false);
                securityRepository.updateSensor(s);
            });
            // Req 11: if a cat was already visible when we arm to ARMED_HOME → ALARM
            if (armingStatus == ArmingStatus.ARMED_HOME && catDetectedInLastScan) {
                setAlarmStatus(AlarmStatus.ALARM);
            }
        }
        securityRepository.setArmingStatus(armingStatus);
    }

    /**
     * Handles alarm state transitions driven by the result of a camera image scan.
     *
     * Req 7 / Req 11: cat + ARMED_HOME → ALARM.
     * Req 8: no cat → NO_ALARM only when no sensors are active.
     */
    private void catDetected(boolean cat) {
        catDetectedInLastScan = cat;

        if (cat && getArmingStatus() == ArmingStatus.ARMED_HOME) {
            setAlarmStatus(AlarmStatus.ALARM);
        } else {
            // Req 8: only clear the alarm when no sensors are currently active
            boolean anySensorActive = getSensors().stream().anyMatch(Sensor::getActive);
            if (!anySensorActive) {
                setAlarmStatus(AlarmStatus.NO_ALARM);
            }
        }
        statusListeners.forEach(sl -> sl.catDetected(cat));
    }

    public void addStatusListener(StatusListener statusListener) {
        statusListeners.add(statusListener);
    }

    public void removeStatusListener(StatusListener statusListener) {
        statusListeners.remove(statusListener);
    }

    public void setAlarmStatus(AlarmStatus status) {
        securityRepository.setAlarmStatus(status);
        statusListeners.forEach(sl -> sl.notify(status));
    }

    /**
     * Handles alarm escalation when a sensor transitions from inactive to active.
     * No-op when DISARMED (Req 1 / Req 2).
     */
    private void handleSensorActivated() {
        if (securityRepository.getArmingStatus() == ArmingStatus.DISARMED) {
            return;
        }
        switch (securityRepository.getAlarmStatus()) {
            case NO_ALARM      -> setAlarmStatus(AlarmStatus.PENDING_ALARM); // Req 1
            case PENDING_ALARM -> setAlarmStatus(AlarmStatus.ALARM);         // Req 2
            default            -> { /* already ALARM — stay there */ }
        }
    }

    /**
     * Handles alarm de-escalation when a sensor transitions from active to inactive.
     *
     * Req 3: PENDING_ALARM + sensor inactive → NO_ALARM.
     * Req 4: ALARM must NOT change — sensor deactivation is ignored in that state.
     */
    private void handleSensorDeactivated() {
        if (securityRepository.getAlarmStatus() == AlarmStatus.PENDING_ALARM) {
            setAlarmStatus(AlarmStatus.NO_ALARM); // Req 3
        }
        // Req 4: if alarm is ALARM, a deactivated sensor changes nothing.
        // NO_ALARM also stays NO_ALARM — nothing to do.
    }

    /**
     * Change the activation status for the specified sensor and update the alarm
     * status if necessary.
     *
     * Four possible transitions:
     *  inactive → active  : handleSensorActivated()          (Reqs 1, 2)
     *  active   → inactive: handleSensorDeactivated()        (Reqs 3, 4)
     *  active   → active  : if PENDING → ALARM               (Req 5)
     *  inactive → inactive: no-op                            (Req 6)
     */
    public void changeSensorActivationStatus(Sensor sensor, Boolean active) {
        boolean wasActive = sensor.getActive();

        if (!wasActive && active) {
            handleSensorActivated();
        } else if (wasActive && !active) {
            handleSensorDeactivated();
        } else if (wasActive && active) {
            // Req 5: already-active sensor signalled again while system is PENDING → ALARM
            if (securityRepository.getAlarmStatus() == AlarmStatus.PENDING_ALARM) {
                setAlarmStatus(AlarmStatus.ALARM);
            }
        }
        // !wasActive && !active → Req 6: no-op, falls through without calling setAlarmStatus

        sensor.setActive(active);
        securityRepository.updateSensor(sensor);
    }

    /**
     * Submit a camera image for analysis. Delegates to the ImageService and
     * then updates the alarm state based on the result.
     */
    public void processImage(BufferedImage currentCameraImage) {
        catDetected(imageService.imageContainsCat(currentCameraImage, 50.0f));
    }

    public AlarmStatus  getAlarmStatus()  { return securityRepository.getAlarmStatus(); }
    public ArmingStatus getArmingStatus() { return securityRepository.getArmingStatus(); }
    public Set<Sensor>  getSensors()      { return securityRepository.getSensors(); }

    public void addSensor(Sensor sensor)    { securityRepository.addSensor(sensor); }
    public void removeSensor(Sensor sensor) { securityRepository.removeSensor(sensor); }
}
