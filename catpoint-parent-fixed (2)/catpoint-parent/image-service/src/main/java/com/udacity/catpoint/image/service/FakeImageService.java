package com.udacity.catpoint.image.service;

import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Fake image service for local development and testing.
 * Returns a random result rather than calling any external service.
 */
public class FakeImageService implements ImageService {

    private final Random random = new Random();

    @Override
    public boolean imageContainsCat(BufferedImage image, float confidenceThreshold) {
        return random.nextBoolean();
    }
}
