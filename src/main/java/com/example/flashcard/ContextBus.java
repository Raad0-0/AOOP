package com.example.flashcard;

/**
 * Lightweight in-memory handoff for navigation context.
 * Use sparingly and clear after consumption to avoid stale data.
 */
public final class ContextBus {
    private static volatile String deckId;
    private static volatile String deckName;

    private ContextBus() {}

    // Producer side (before switching scenes)
    public static void setDeckContext(String id, String name) {
        deckId = id;
        deckName = name;
    }

    // Consumer side (e.g., in GeneralFlashcardController.initialize)
    public static String consumeDeckId() {
        String v = deckId;
        deckId = null;
        return v;
    }

    public static String consumeDeckName() {
        String v = deckName;
        deckName = null;
        return v;
    }

    // Optional: clear both without reading
    public static void clearDeckContext() {
        deckId = null;
        deckName = null;
    }
}
