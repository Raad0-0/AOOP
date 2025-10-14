package com.example.flashcard.model;

import java.time.Instant;

public class Deck {
    // Server uses deck_id; carry both string id and numeric if needed
    private String id;           // deck_id as string for paths
    private Integer idInt;       // optional numeric for convenience

    private String name;
    private String description;
    private String audience;     // "general_users" | "kids"
    private Instant updatedAt;
    private int cardCount;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Integer getIdInt() { return idInt; }
    public void setIdInt(Integer idInt) { this.idInt = idInt; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAudience() { return audience; }
    public void setAudience(String audience) { this.audience = audience; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public int getCardCount() { return cardCount; }
    public void setCardCount(int cardCount) { this.cardCount = cardCount; }
}
