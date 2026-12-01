package com.example.syndicate.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.example.syndicate.domain.enums.BotArchetype;

import lombok.Getter;

/**
 * Jogador da partida (humano ou bot). Nao e thread-safe: o lock fica na Room.
 */
public class Player {

    @Getter
    private final String id;

    @Getter
    private final String name;

    // null para jogadores humanos
    @Getter
    private final BotArchetype botArchetype;

    @Getter
    private int credits;

    @Getter
    private boolean shielded;

    private final List<Card> hiddenCards = new ArrayList<>();
    private final List<Card> revealedCards = new ArrayList<>();

    private Player(String id, String name, int startingCredits, BotArchetype botArchetype) {
        this.id = id;
        this.name = name;
        this.credits = startingCredits;
        this.botArchetype = botArchetype;
    }

    public static Player human(String id, String name, int startingCredits) {
        return new Player(id, name, startingCredits, null);
    }

    public static Player bot(String id, String name, int startingCredits, BotArchetype botArchetype) {
        Objects.requireNonNull(botArchetype, "Um bot precisa de um arquetipo");
        return new Player(id, name, startingCredits, botArchetype);
    }

    public boolean isBot() {
        return botArchetype != null;
    }

    public List<Card> getHiddenCards() {
        return List.copyOf(hiddenCards);
    }

    public List<Card> getRevealedCards() {
        return List.copyOf(revealedCards);
    }
}
