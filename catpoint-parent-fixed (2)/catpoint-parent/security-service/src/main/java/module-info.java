module com.udacity.catpoint.security {
    // ── Exports ───────────────────────────────────────────────────
    exports com.udacity.catpoint.security.data;

    // ── Requires: our own image module ────────────────────────────
    requires com.udacity.catpoint.image;

    // ── Requires: third-party libraries ──────────────────────────
    requires com.google.common;       // Guava (Sensor.compareTo)
    requires com.google.gson;         // Gson  (PretendDatabaseRepo)
    requires miglayout.swing;         // MiG Layout (GUI panels)
    requires org.slf4j;               // Logging

    // ── Requires: JDK modules ─────────────────────────────────────
    requires java.desktop;            // Swing, BufferedImage, Font, Color
    requires java.prefs;              // Preferences (PretendDatabaseRepo)

    // ── Open packages to Gson for reflection-based deserialisation ─
    opens com.udacity.catpoint.security.data to com.google.gson;
}
