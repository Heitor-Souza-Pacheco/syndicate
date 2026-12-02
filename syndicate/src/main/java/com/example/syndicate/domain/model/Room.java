package com.example.syndicate.domain.model;

import com.example.syndicate.domain.enums.GameState;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;


public class Room {

    @Getter
    private final String id;

    @Getter
    private GameState state = GameState.WAITING_FOR_PLAYERS;

    private final List<Player> players = new ArrayList<>();

    @Getter
    private final Deck deck;
    private int currentPlayerIndex;
    private final ReentrantLock lock = new ReentrantLock();

    public Room(String id){
        this.id = id;
        this.deck = new Deck();
    }

    public <T> T withLock(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    public void withLock(Runnable action) {
        lock.lock();
        try {
            action.run();
        } finally {
            lock.unlock();
        }
    }

    public void addPlayer(Player player, int maxPlayers){

        if(state != GameState.WAITING_FOR_PLAYERS){
            throw new IllegalStateException("O estado do jogo nao permite entrada de jogadores");
        }

        if (players.size() >= maxPlayers){
            throw new IllegalStateException("A sala ja atingiu o limite de jogadores");
        }

        if(players.stream().anyMatch(p -> p.getId().equals(player.getId()))){
            throw new IllegalStateException("O jogador ja esta na sala");
        }

        players.add(player);
    }

    public void changeState(GameState state){
        this.state = state;
    }

    public List<Player> getPlayers() {
        return List.copyOf(players);
    }
}
