package com.udacity.catpoint.image.service;

import java.awt.image.BufferedImage;

/**
 * Interface for image analysis services that can identify cats in images.
 * Extracted as a separate interface so that SecurityService depends on this
 * abstraction rather than a concrete implementation, making it unit-testable.
 */
public interface ImageService {
    /**
     * Returns true if the provided image contains a cat.
     *
     * @param image               Image to scan
     * @param confidenceThreshold Minimum confidence level (0-100) required to classify as a cat
     * @return true if a cat is detected with at least the given confidence
     */
    boolean imageContainsCat(BufferedImage image, float confidenceThreshold);
}
