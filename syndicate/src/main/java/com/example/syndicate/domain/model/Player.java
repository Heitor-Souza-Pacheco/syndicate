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

    public void receiveCards(List<Card> received){

        if(received == null || received.isEmpty()){
            throw new IllegalArgumentException("A lista nao pode ser vazia ou nula");
        }
        hiddenCards.addAll(received);
    }

    public void loseCard(Card card){

        removeHidden(card);
        revealedCards.add(card);
    }

    public boolean isAlive(){
        return !hiddenCards.isEmpty();
    }

    public void addCredits(int amount){

        if(amount<0){
            throw new IllegalArgumentException("O valor de creditos adicionado nao pode ser negativo");
        }
        this.credits += amount;
    }

    public void removeCredits(int amount){
        if(this.credits<amount){
            throw new IllegalArgumentException("O valor de creditos removidos supera a quantidade total de creditos");
        }
        if(amount<0){
            throw new IllegalArgumentException("O valor de creditos removidos nao pode ser negativo");
        }
        this.credits -= amount;
    }

    public void equipShield(){
        shielded = true;
    }

    public void consumeShield(){
        shielded = false;
    }

    private void removeHidden(Card card) {
        if (!hiddenCards.remove(card)) {
            throw new IllegalArgumentException("A carta nao esta na mao do jogador");
        }
    }

    public void replaceCard(Card old, Card fresh){

        removeHidden(old);
        hiddenCards.add(fresh);
    }

    public void giveBack(Card card){
        if(getHiddenCards().size() <= 1){
            throw new IllegalStateException("O jogador nao pode devolver a ultima carta");
        }
        removeHidden(card);
    }

}
