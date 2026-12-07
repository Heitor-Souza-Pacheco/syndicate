package com.example.syndicate.domain.model;

import com.example.syndicate.domain.enums.GameState;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RoomTest {

    private static final int MAX_PLAYERS = 6;
    private static final int MIN_PLAYERS = 2;
    private static final int ATTEMPTS = 200;
    private static final int CARDS_PER_PLAYER = 2;
    private static final int DECK_SIZE = 18;

    @RepeatedTest(100)
    void addPlayer_comVariasThreads_naoUltrapassaOLimite() throws InterruptedException {
        // Given
        Room room = new Room("r1");
        CountDownLatch startSignal = new CountDownLatch(1);

        // When
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < ATTEMPTS; i++) {
                Player player = Player.human("p" + i, "Jogador" + i, 2);
                executor.submit(() -> {
                    startSignal.await();
                    try {
                        room.withLock(() -> room.addPlayer(player, MAX_PLAYERS));
                    } catch (IllegalStateException ignored) {
                        // esperado: sala cheia para as tentativas excedentes
                    }
                    return null;
                });
            }
            startSignal.countDown();
        }

        // Then
        assertEquals(MAX_PLAYERS, room.getPlayers().size());
    }

    @Test
    void addPlayer_comIdRepetido_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(1);
        Player duplicate = Player.human("p0", "Outro", 2);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.addPlayer(duplicate, MAX_PLAYERS));
        assertEquals(1, room.getPlayers().size());
    }

    @Test
    void addPlayer_comJogoIniciado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        Player late = Player.human("late", "Atrasado", 2);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.addPlayer(late, MAX_PLAYERS));
    }

    @Test
    void startGame_comTresJogadores_distribuiCartasEIniciaOTurno() {
        // Given
        Room room = roomWithPlayers(3);

        // When
        room.startGame(MIN_PLAYERS);

        // Then
        assertEquals(GameState.TURN_START, room.getState());
        assertEquals(DECK_SIZE - 3 * CARDS_PER_PLAYER, room.getDeck().size());
        for (Player player : room.getPlayers()) {
            assertEquals(CARDS_PER_PLAYER, player.getHiddenCards().size());
        }
    }

    @Test
    void startGame_comJogadoresAbaixoDoMinimo_lancaExcecaoESemAlterarEstado() {
        // Given
        Room room = roomWithPlayers(1);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.startGame(MIN_PLAYERS));
        assertEquals(GameState.WAITING_FOR_PLAYERS, room.getState());
        assertEquals(DECK_SIZE, room.getDeck().size());
        assertTrue(room.getPlayers().get(0).getHiddenCards().isEmpty());
    }

    @Test
    void startGame_chamadoDuasVezes_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.startGame(MIN_PLAYERS));
    }

    @Test
    void startGame_mantemTodosOsJogadoresNaSala() {
        // Given
        Room room = roomWithPlayers(4);
        List<String> idsBefore = room.getPlayers().stream().map(Player::getId).sorted().toList();

        // When
        room.startGame(MIN_PLAYERS);

        // Then
        List<String> idsAfter = room.getPlayers().stream().map(Player::getId).sorted().toList();
        assertEquals(idsBefore, idsAfter);
    }

    @Test
    void getCurrentPlayer_antesDeIniciar_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);

        // When / Then
        assertThrows(IllegalStateException.class, room::getCurrentPlayer);
    }

    @Test
    void getCurrentPlayer_aposIniciar_devolveOPrimeiroDaOrdem() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);

        // When
        Player current = room.getCurrentPlayer();

        // Then
        assertSame(room.getPlayers().get(0), current);
    }

    @Test
    void getCurrentPlayer_emJanelaDeContestacao_continuaDevolvendoOJogadorDaVez() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        Player expected = room.getCurrentPlayer();

        // When
        room.changeState(GameState.CHALLENGE_WINDOW);

        // Then
        assertSame(expected, room.getCurrentPlayer());
    }

    @Test
    void advanceTurn_doUltimoJogador_voltaAoPrimeiro() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        List<Player> order = room.getPlayers();

        // When
        room.advanceTurn();
        room.advanceTurn();
        room.advanceTurn();

        // Then
        assertSame(order.get(0), room.getCurrentPlayer());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void advanceTurn_comProximoEliminado_pulaParaOSeguinteVivo() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        List<Player> order = room.getPlayers();
        eliminate(order.get(1));

        // When
        room.advanceTurn();

        // Then
        assertSame(order.get(2), room.getCurrentPlayer());
    }

    @Test
    void advanceTurn_comUnicoVivo_encerraOJogoEDefineOVencedor() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        List<Player> order = room.getPlayers();
        eliminate(order.get(1));
        eliminate(order.get(2));

        // When
        room.advanceTurn();

        // Then
        assertEquals(GameState.GAME_OVER, room.getState());
        assertTrue(room.getWinner().isPresent());
        assertSame(order.get(0), room.getWinner().get());
    }

    @Test
    void getWinner_comJogoEmAndamento_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertFalse(room.getWinner().isPresent());
    }

    @Test
    void getAlivePlayers_naoIncluiEliminados() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        Player eliminated = room.getPlayers().get(1);
        eliminate(eliminated);

        // When
        List<Player> alive = room.getAlivePlayers();

        // Then
        assertEquals(2, alive.size());
        assertFalse(alive.contains(eliminated));
    }

    private Room roomWithPlayers(int count) {
        Room room = new Room("r1");
        for (int i = 0; i < count; i++) {
            room.addPlayer(Player.human("p" + i, "Jogador" + i, 2), MAX_PLAYERS);
        }
        return room;
    }

    private void eliminate(Player player) {
        for (Card card : player.getHiddenCards()) {
            player.loseCard(card);
        }
    }
}
