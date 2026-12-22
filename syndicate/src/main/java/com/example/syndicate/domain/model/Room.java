package com.example.syndicate.domain.model;

import com.example.syndicate.domain.enums.GameState;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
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

    private static final int INITIAL_CARDS = 2;
    private Block block;
    private PendingAction pendingAction;
    private CardLoss cardLoss;
    private PrivateReveal privateReveal;
    private PublicReveal publicReveal;
    private CardExchange cardExchange;
    private HandsReveal handsReveal;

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

    public void startGame(int minPlayers){

        if (state != GameState.WAITING_FOR_PLAYERS) {
            throw new IllegalStateException("O estado da sala nao permite o comeco do jogo");
        }

        if(players.size() < minPlayers){
            throw new IllegalStateException("O numero de jogadores esta abaixo do minimo");
        }

        Collections.shuffle(players);

        for(Player player : players){

            player.receiveCards(deck.draw(INITIAL_CARDS));
        }
        currentPlayerIndex = 0;
        state = GameState.TURN_START;
    }

    public Player getCurrentPlayer(){

        if (state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER) {
            throw new IllegalStateException("Nao ha jogador da vez neste estado");
        }

        return players.get(currentPlayerIndex);
    }

    public List<Player> getAlivePlayers(){
        return players.stream().filter(Player::isAlive).toList();
    }

    public void advanceTurn() {
        if (getAlivePlayers().size() <= 1) {
            state = GameState.GAME_OVER;
            return;
        }

        do {
            currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
        } while (!players.get(currentPlayerIndex).isAlive());

        state = GameState.TURN_START;
    }

    public Optional<Player> getWinner(){

        if(state == GameState.GAME_OVER){
            return getAlivePlayers().stream().findFirst();
        }
        return Optional.empty();
    }

    public void changeState(GameState state){
        this.state = state;
    }

    public List<Player> getPlayers() {
        return List.copyOf(players);
    }

    public Optional<PendingAction> getPendingAction(){
        return Optional.ofNullable(pendingAction);
    }

    public void setPendingAction(PendingAction newPendingAction) {

        if (newPendingAction == null) {
            throw new IllegalArgumentException("A acao nova nao pode ser nula");
        }

        if (state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER) {
            throw new IllegalStateException("O jogo nao aceita mais acoes");
        }

        if (pendingAction != null) {
            throw new IllegalStateException("Ja existe uma acao pendente");
        }

        this.pendingAction = newPendingAction;
    }

    public void clearPendingAction(){
        this.pendingAction = null;
    }

    public Optional<CardLoss> getCardLoss() {
        return Optional.ofNullable(cardLoss);
    }

    public void setCardLoss(CardLoss newCardLoss) {

        if (newCardLoss == null) {
            throw new IllegalArgumentException("A perda de carta nao pode ser nula");
        }

        if (state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER) {
            throw new IllegalStateException("O jogo nao aceita mais acoes");
        }

        if (cardLoss != null) {
            throw new IllegalStateException("Ja existe uma perda de carta pendente");
        }

        this.cardLoss = newCardLoss;
    }

    public void clearCardLoss() {
        this.cardLoss = null;
    }

    public Optional<Block> getBlock(){
        return Optional.ofNullable(block);
    }

    public void setBlock(Block newBlock){
        if(newBlock == null){
            throw new IllegalArgumentException("O block nao pode ser nulo");
        }

        if(state != GameState.BLOCK_WINDOW){
            throw new IllegalStateException("O jogo nao esta na janela de block");
        }

        if (this.block != null) {
            throw new IllegalStateException("Ja existe um bloqueio pendente");
        }

        this.block = newBlock;
    }

    public void clearBlock(){
        this.block = null;
    }

    public Optional<PrivateReveal> getPrivateReveal(){
        return Optional.ofNullable(privateReveal);
    }

    public void setPrivateReveal(PrivateReveal privateReveal){
        if(privateReveal == null){
            throw new IllegalArgumentException("O reveal nao pode ser nulo");
        }
        if(state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER){
            throw new IllegalStateException("O jogo nao comecou ou ja acabou");
        }

        this.privateReveal = privateReveal;
    }

    public void clearPrivateReveal() {
        this.privateReveal = null;
    }

    public Optional<CardExchange> getCardExchange(){
        return Optional.ofNullable(cardExchange);
    }

    public void setCardExchange(CardExchange exchange){

        if(exchange == null){
            throw new IllegalArgumentException("A troca nao pode ser nula");
        }
        if(state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER){
            throw new IllegalStateException("A fase do jogo nao permite a acao");
        }
        if(getCardExchange().isPresent()){
            throw new IllegalStateException("Ja existe uma troca pendente");
        }
        this.cardExchange = exchange;
    }

    public void clearCardExchange(){
        this.cardExchange = null;
    }

    public Optional<PublicReveal> getPublicReveal(){
        return Optional.ofNullable(publicReveal);
    }

    public void setPublicReveal(PublicReveal reveal){

        if (reveal == null) {
            throw new IllegalArgumentException("A carta a ser revelada nao pode ser nula");
        }

        if (state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER) {
            throw new IllegalStateException("O jogo nao esta em andamento");
        }

        this.publicReveal = reveal;
    }

    public void clearPublicReveal(){
        this.publicReveal = null;
    }

    public Optional<HandsReveal> getHandsReveal(){
        return Optional.ofNullable(this.handsReveal);
    }

    public void setHandsReveal(HandsReveal reveal){

        if(reveal == null){
            throw new IllegalArgumentException("O reveal nao pode ser nulo");
        }

        if(state == GameState.WAITING_FOR_PLAYERS || state == GameState.GAME_OVER){
            throw new IllegalStateException("A fase do jogo nao permite a acao");
        }

        this.handsReveal = reveal;
    }

    public void clearHandsReveal(){
        this.handsReveal = null;
    }
}
