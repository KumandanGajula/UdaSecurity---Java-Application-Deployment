package com.udacity.catpoint.security.application;

import com.udacity.catpoint.security.data.Sensor;
import com.udacity.catpoint.security.data.SensorType;
import com.udacity.catpoint.security.service.SecurityService;
import com.udacity.catpoint.security.service.StyleService;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;

/**
 * Panel that allows users to add, toggle, and remove sensors.
 */
public class SensorPanel extends JPanel {

    private final SecurityService securityService;

    private final JLabel     panelLabel          = new JLabel("Sensor Management");
    private final JLabel     newSensorName       = new JLabel("Name:");
    private final JLabel     newSensorType       = new JLabel("Sensor Type:");
    private final JTextField newSensorNameField  = new JTextField();
    @SuppressWarnings("unchecked")
    private final JComboBox<SensorType> newSensorTypeDropdown = new JComboBox<>(SensorType.values());
    private final JButton    addNewSensorButton  = new JButton("Add New Sensor");

    private final JPanel sensorListPanel;

    public SensorPanel(SecurityService securityService) {
        super();
        setLayout(new MigLayout());
        this.securityService = securityService;

        panelLabel.setFont(StyleService.HEADING_FONT);
        addNewSensorButton.addActionListener(e ->
                addSensor(new Sensor(newSensorNameField.getText(),
                        SensorType.valueOf(newSensorTypeDropdown.getSelectedItem().toString()))));

        JPanel newSensorPanel = buildAddSensorPanel();
        sensorListPanel = new JPanel();
        sensorListPanel.setLayout(new MigLayout());
        updateSensorList(sensorListPanel);

        add(panelLabel,     "wrap");
        add(newSensorPanel, "span");
        add(sensorListPanel, "span");
    }

    private JPanel buildAddSensorPanel() {
        JPanel p = new JPanel();
        p.setLayout(new MigLayout());
        p.add(newSensorName);
        p.add(newSensorNameField, "width 50:100:200");
        p.add(newSensorType);
        p.add(newSensorTypeDropdown, "wrap");
        p.add(addNewSensorButton, "span 3");
        return p;
    }

    private void updateSensorList(JPanel p) {
        p.removeAll();
        securityService.getSensors().stream().sorted().forEach(s -> {
            JLabel  sensorLabel        = new JLabel(String.format("%s(%s): %s",
                    s.getName(), s.getSensorType(), s.getActive() ? "Active" : "Inactive"));
            JButton sensorToggleButton = new JButton(s.getActive() ? "Deactivate" : "Activate");
            JButton sensorRemoveButton = new JButton("Remove Sensor");

            sensorToggleButton.addActionListener(e -> setSensorActivity(s, !s.getActive()));
            sensorRemoveButton.addActionListener(e -> removeSensor(s));

            p.add(sensorLabel,        "width 300:300:300");
            p.add(sensorToggleButton, "width 100:100:100");
            p.add(sensorRemoveButton, "wrap");
        });
        repaint();
        revalidate();
    }

    private void setSensorActivity(Sensor sensor, Boolean isActive) {
        securityService.changeSensorActivationStatus(sensor, isActive);
        updateSensorList(sensorListPanel);
    }

    private void addSensor(Sensor sensor) {
        if (securityService.getSensors().size() < 4) {
            securityService.addSensor(sensor);
            updateSensorList(sensorListPanel);
        } else {
            JOptionPane.showMessageDialog(null,
                    "To add more than 4 sensors, please subscribe to our Premium Membership!");
        }
    }

    private void removeSensor(Sensor sensor) {
        securityService.removeSensor(sensor);
        updateSensorList(sensorListPanel);
    }
}
