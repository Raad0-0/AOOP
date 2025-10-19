package com.example.flashcard.util;

import javafx.scene.image.Image;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Loads a pool of bundled images once and returns a random one on demand.
 * Place files in: /com/example/flashcard/Style/kids-random/
 * Example names: k1.png, k2.png, ... (adjust NAMES array to match).
 */
public final class RandomIconPool {
    private static final String BASE = "/com/example/flashcard/Style/kids-random/";

    // Edit this list to match the actual files you ship
    private static final String[] NAMES = {
            "k1.png","k2.png","k3.png","k4.png","k5.png",
            "k6.png","k7.png","k8.png","k9.png","k10.png",
            "k10.png","k11.png","k12.png","k13.png","k14.png","k15.png",
            "k16.png"
    };

    private static final List<String> URLS = new ArrayList<>();
    private static volatile boolean INIT = false;
    private static final Random RNG = new Random();

    private RandomIconPool() {}

    private static void ensure() {
        if (INIT) return;
        synchronized (RandomIconPool.class) {
            if (INIT) return;
            for (String n : NAMES) {
                URL u = RandomIconPool.class.getResource(BASE + n);
                if (u != null) URLS.add(u.toExternalForm());
            }
            // Fallback to a generic asset if none found
            if (URLS.isEmpty()) {
                URL u = RandomIconPool.class.getResource("/com/example/flashcard/Style/logo/question.jpg");
                if (u != null) URLS.add(u.toExternalForm());
            }
            INIT = true;
        }
    }

    public static String randomUrl() {
        ensure();
        if (URLS.isEmpty()) return null;
        return URLS.get(RNG.nextInt(URLS.size()));
    }

    public static Image randomImage() {
        String url = randomUrl();
        return url == null ? null : new Image(url, true);
    }
}
