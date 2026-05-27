module com.udacity.catpoint.image {
    // Export the service package so other modules (e.g. security-service)
    // can use ImageService, FakeImageService, and AwsImageService.
    exports com.udacity.catpoint.image.service;

    // SLF4J logging
    requires org.slf4j;

    // AWS SDK modules required by AwsImageService
    requires software.amazon.awssdk.auth;
    requires software.amazon.awssdk.core;
    requires software.amazon.awssdk.regions;
    requires software.amazon.awssdk.services.rekognition;

    // java.desktop provides BufferedImage / ImageIO
    requires java.desktop;

    // java.prefs (used transitively by some AWS SDK internals)
    requires java.prefs;
}
