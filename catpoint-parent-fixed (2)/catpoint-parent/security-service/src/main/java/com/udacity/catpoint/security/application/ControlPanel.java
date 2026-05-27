package com.udacity.catpoint.security.application;

import com.udacity.catpoint.security.data.ArmingStatus;
import com.udacity.catpoint.security.service.SecurityService;
import com.udacity.catpoint.security.service.StyleService;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * JPanel containing buttons to manipulate the arming status of the system.
 */
public class ControlPanel extends JPanel {

    private final SecurityService         securityService;
    private final Map<ArmingStatus, JButton> buttonMap;

    public ControlPanel(SecurityService securityService) {
        super();
        setLayout(new MigLayout());
        this.securityService = securityService;

        JLabel panelLabel = new JLabel("System Control");
        panelLabel.setFont(StyleService.HEADING_FONT);
        add(panelLabel, "span 3, wrap");

        buttonMap = Arrays.stream(ArmingStatus.values())
                .collect(Collectors.toMap(status -> status,
                                          status -> new JButton(status.getDescription())));

        buttonMap.forEach((k, v) -> v.addActionListener(e -> {
            securityService.setArmingStatus(k);
            buttonMap.forEach((status, button) ->
                    button.setBackground(status == k ? status.getColor() : null));
        }));

        Arrays.stream(ArmingStatus.values()).forEach(status -> add(buttonMap.get(status)));

        ArmingStatus current = securityService.getArmingStatus();
        buttonMap.get(current).setBackground(current.getColor());
    }
}
