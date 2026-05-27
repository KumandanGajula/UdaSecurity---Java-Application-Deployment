package com.udacity.catpoint.security.application;

/**
 * Main class that launches the CatPoint home security application.
 */
public class CatpointApp {
    public static void main(String[] args) {
        CatpointGui gui = new CatpointGui();
        gui.setVisible(true);
    }
}
