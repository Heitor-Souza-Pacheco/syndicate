package com.example.syndicate.domain.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import com.example.syndicate.domain.enums.ActionType;
import com.example.syndicate.domain.enums.CardType;
import com.example.syndicate.domain.enums.GameState;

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

    @Test
    void getPendingAction_semAcaoPendente_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getPendingAction().isEmpty());
    }

    @Test
    void setPendingAction_comJogoEmAndamento_guardaOPedido() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PendingAction pending = coupAgainstNextPlayer(room);

        // When
        room.setPendingAction(pending);

        // Then
        assertTrue(room.getPendingAction().isPresent());
        assertSame(pending, room.getPendingAction().get());
    }

    @Test
    void setPendingAction_comPedidoNulo_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setPendingAction(null));
    }

    @Test
    void setPendingAction_comJogoNaoIniciado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        List<Player> players = room.getPlayers();
        PendingAction pending = new PendingAction(players.get(0), ActionType.GOLPE_DE_ESTADO, players.get(1));

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPendingAction(pending));
        assertTrue(room.getPendingAction().isEmpty());
    }

    @Test
    void setPendingAction_comJogoEncerrado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PendingAction pending = coupAgainstNextPlayer(room);
        room.changeState(GameState.GAME_OVER);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPendingAction(pending));
    }

    @Test
    void setPendingAction_comOutroPedidoPendente_lancaExcecaoEMantemOPrimeiro() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PendingAction first = coupAgainstNextPlayer(room);
        room.setPendingAction(first);
        PendingAction second = coupAgainstNextPlayer(room);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPendingAction(second));
        assertSame(first, room.getPendingAction().get());
    }

    @Test
    void clearPendingAction_liberaASalaParaUmNovoPedido() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.setPendingAction(coupAgainstNextPlayer(room));

        // When
        room.clearPendingAction();
        PendingAction next = coupAgainstNextPlayer(room);
        room.setPendingAction(next);

        // Then
        assertSame(next, room.getPendingAction().get());
    }

    @Test
    void clearPendingAction_semPedidoPendente_naoLanca() {
        // Given
        Room room = roomWithPlayers(2);

        // When / Then
        assertDoesNotThrow(room::clearPendingAction);
    }

    @Test
    void getCardLoss_semPerdaPendente_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getCardLoss().isEmpty());
    }

    @Test
    void setCardLoss_comJogoEmAndamento_guardaAPerda() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        CardLoss loss = new CardLoss(room.getCurrentPlayer(), CardLoss.Outcome.END_TURN);

        // When
        room.setCardLoss(loss);

        // Then
        assertSame(loss, room.getCardLoss().get());
    }

    @Test
    void setCardLoss_comPerdaNula_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setCardLoss(null));
    }

    @Test
    void setCardLoss_comJogoNaoIniciado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        CardLoss loss = new CardLoss(room.getPlayers().get(0), CardLoss.Outcome.END_TURN);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setCardLoss(loss));
    }

    @Test
    void setCardLoss_comOutraPerdaPendente_lancaExcecaoEMantemAPrimeira() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        CardLoss first = new CardLoss(room.getCurrentPlayer(), CardLoss.Outcome.END_TURN);
        room.setCardLoss(first);
        CardLoss second = new CardLoss(room.getPlayers().get(1), CardLoss.Outcome.APPLY_ACTION);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setCardLoss(second));
        assertSame(first, room.getCardLoss().get());
    }

    @Test
    void clearCardLoss_liberaASalaParaUmaNovaPerda() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.setCardLoss(new CardLoss(room.getCurrentPlayer(), CardLoss.Outcome.END_TURN));

        // When
        room.clearCardLoss();

        // Then
        assertTrue(room.getCardLoss().isEmpty());
        assertDoesNotThrow(() -> room.setCardLoss(
                new CardLoss(room.getCurrentPlayer(), CardLoss.Outcome.APPLY_ACTION)));
    }

    @Test
    void cardLoss_comCamposNulos_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new CardLoss(null, CardLoss.Outcome.END_TURN));
        assertThrows(IllegalArgumentException.class,
                () -> new CardLoss(player, null));
    }

    @Test
    void getBlock_semBloqueio_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getBlock().isEmpty());
    }

    @Test
    void setBlock_naJanelaDeBloqueio_guardaOBloqueio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.changeState(GameState.BLOCK_WINDOW);
        Block block = new Block(room.getPlayers().get(1), new Card(CardType.MAGNATA));

        // When
        room.setBlock(block);

        // Then
        assertSame(block, room.getBlock().get());
    }

    @Test
    void setBlock_comBloqueioNulo_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.changeState(GameState.BLOCK_WINDOW);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setBlock(null));
    }

    @Test
    void setBlock_foraDaJanelaDeBloqueio_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        Block block = new Block(room.getPlayers().get(1), new Card(CardType.MAGNATA));

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setBlock(block));
        assertTrue(room.getBlock().isEmpty());
    }

    @Test
    void setBlock_comOutroBloqueioPendente_lancaIllegalStateEMantemOPrimeiro() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        room.changeState(GameState.BLOCK_WINDOW);
        Block first = new Block(room.getPlayers().get(1), new Card(CardType.MAGNATA));
        Block second = new Block(room.getPlayers().get(2), new Card(CardType.MAGNATA));
        room.setBlock(first);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setBlock(second));
        assertSame(first, room.getBlock().get());
    }

    @Test
    void setBlock_comOMesmoObjetoDuasVezes_lancaIllegalState() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.changeState(GameState.BLOCK_WINDOW);
        Block block = new Block(room.getPlayers().get(1), new Card(CardType.MAGNATA));
        room.setBlock(block);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setBlock(block));
    }

    @Test
    void clearBlock_liberaASalaParaUmNovoBloqueio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.changeState(GameState.BLOCK_WINDOW);
        room.setBlock(new Block(room.getPlayers().get(1), new Card(CardType.MAGNATA)));

        // When
        room.clearBlock();

        // Then
        assertTrue(room.getBlock().isEmpty());
        assertDoesNotThrow(() -> room.setBlock(
                new Block(room.getPlayers().get(0), new Card(CardType.MAGNATA))));
    }

    @Test
    void block_comCamposNulos_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new Block(null, new Card(CardType.MAGNATA)));
        assertThrows(IllegalArgumentException.class,
                () -> new Block(player, null));
    }

    @Test
    void getPrivateReveal_semRevelacao_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getPrivateReveal().isEmpty());
    }

    @Test
    void setPrivateReveal_comJogoEmAndamento_guardaARevelacao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PrivateReveal reveal = new PrivateReveal(
                room.getPlayers().get(0), room.getPlayers().get(1), new Card(CardType.HACKER));

        // When
        room.setPrivateReveal(reveal);

        // Then
        assertSame(reveal, room.getPrivateReveal().get());
    }

    @Test
    void setPrivateReveal_comRevelacaoNula_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setPrivateReveal(null));
    }

    @Test
    void setPrivateReveal_comJogoNaoIniciado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        PrivateReveal reveal = new PrivateReveal(
                room.getPlayers().get(0), room.getPlayers().get(1), new Card(CardType.HACKER));

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPrivateReveal(reveal));
        assertTrue(room.getPrivateReveal().isEmpty());
    }

    @Test
    void setPrivateReveal_comJogoEncerrado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PrivateReveal reveal = new PrivateReveal(
                room.getPlayers().get(0), room.getPlayers().get(1), new Card(CardType.HACKER));
        room.changeState(GameState.GAME_OVER);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPrivateReveal(reveal));
    }

    @Test
    void setPrivateReveal_comOutraRevelacaoPendente_substituiAAnterior() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        List<Player> players = room.getPlayers();
        PrivateReveal first = new PrivateReveal(players.get(0), players.get(1), new Card(CardType.HACKER));
        PrivateReveal second = new PrivateReveal(players.get(0), players.get(2), new Card(CardType.MAGNATA));
        room.setPrivateReveal(first);

        // When
        room.setPrivateReveal(second);

        // Then
        assertSame(second, room.getPrivateReveal().get());
    }

    @Test
    void clearPrivateReveal_removeARevelacao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.setPrivateReveal(new PrivateReveal(
                room.getPlayers().get(0), room.getPlayers().get(1), new Card(CardType.HACKER)));

        // When
        room.clearPrivateReveal();

        // Then
        assertTrue(room.getPrivateReveal().isEmpty());
    }

    @Test
    void privateReveal_comCamposNulos_lancaExcecao() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);
        Player owner = Player.human("p2", "Bruno", 2);
        Card card = new Card(CardType.HACKER);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> new PrivateReveal(null, owner, card));
        assertThrows(IllegalArgumentException.class, () -> new PrivateReveal(viewer, null, card));
        assertThrows(IllegalArgumentException.class, () -> new PrivateReveal(viewer, owner, null));
    }

    @Test
    void privateReveal_comObservadorIgualAoDono_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new PrivateReveal(player, player, new Card(CardType.HACKER)));
    }

    @Test
    void getCardExchange_semTroca_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getCardExchange().isEmpty());
    }

    @Test
    void setCardExchange_comJogoEmAndamento_guardaATroca() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        CardExchange exchange = new CardExchange(room.getCurrentPlayer(), 2);

        // When
        room.setCardExchange(exchange);

        // Then
        assertSame(exchange, room.getCardExchange().get());
    }

    @Test
    void setCardExchange_comTrocaNula_lancaIllegalArgument() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setCardExchange(null));
    }

    @Test
    void setCardExchange_comJogoNaoIniciado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        CardExchange exchange = new CardExchange(room.getPlayers().get(0), 2);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setCardExchange(exchange));
    }

    @Test
    void setCardExchange_comOutraTrocaPendente_lancaExcecaoEMantemAPrimeira() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        CardExchange first = new CardExchange(room.getPlayers().get(0), 2);
        CardExchange second = new CardExchange(room.getPlayers().get(1), 1);
        room.setCardExchange(first);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setCardExchange(second));
        assertSame(first, room.getCardExchange().get());
    }

    @Test
    void clearCardExchange_liberaASalaParaUmaNovaTroca() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.setCardExchange(new CardExchange(room.getPlayers().get(0), 2));

        // When
        room.clearCardExchange();

        // Then
        assertTrue(room.getCardExchange().isEmpty());
        assertDoesNotThrow(() -> room.setCardExchange(new CardExchange(room.getPlayers().get(1), 1)));
    }

    @Test
    void cardExchange_comJogadorNuloOuQuantidadeInvalida_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> new CardExchange(null, 2));
        assertThrows(IllegalArgumentException.class, () -> new CardExchange(player, 0));
        assertThrows(IllegalArgumentException.class, () -> new CardExchange(player, -1));
    }

    @Test
    void getPublicReveal_semRevelacao_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getPublicReveal().isEmpty());
    }

    @Test
    void setPublicReveal_comJogoEmAndamento_guardaARevelacao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PublicReveal reveal = new PublicReveal(room.getPlayers().get(1), new Card(CardType.HACKER));

        // When
        room.setPublicReveal(reveal);

        // Then
        assertSame(reveal, room.getPublicReveal().get());
    }

    @Test
    void setPublicReveal_comRevelacaoNula_lancaExcecaoMesmoComUmaJaGuardada() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.setPublicReveal(new PublicReveal(room.getPlayers().get(1), new Card(CardType.HACKER)));

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setPublicReveal(null));
    }

    @Test
    void setPublicReveal_comJogoNaoIniciado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        PublicReveal reveal = new PublicReveal(room.getPlayers().get(0), new Card(CardType.HACKER));

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPublicReveal(reveal));
        assertTrue(room.getPublicReveal().isEmpty());
    }

    @Test
    void setPublicReveal_comJogoEncerrado_lancaExcecao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        PublicReveal reveal = new PublicReveal(room.getPlayers().get(0), new Card(CardType.HACKER));
        room.changeState(GameState.GAME_OVER);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setPublicReveal(reveal));
    }

    @Test
    void setPublicReveal_comOutraRevelacaoPendente_substituiAAnterior() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        List<Player> players = room.getPlayers();
        PublicReveal first = new PublicReveal(players.get(1), new Card(CardType.HACKER));
        PublicReveal second = new PublicReveal(players.get(2), new Card(CardType.MAGNATA));
        room.setPublicReveal(first);

        // When
        room.setPublicReveal(second);

        // Then
        assertSame(second, room.getPublicReveal().get());
    }

    @Test
    void clearPublicReveal_removeARevelacao() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);
        room.setPublicReveal(new PublicReveal(room.getPlayers().get(1), new Card(CardType.HACKER)));

        // When
        room.clearPublicReveal();

        // Then
        assertTrue(room.getPublicReveal().isEmpty());
    }

    @Test
    void publicReveal_comCamposNulos_lancaExcecao() {
        // Given
        Player owner = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> new PublicReveal(null, new Card(CardType.HACKER)));
        assertThrows(IllegalArgumentException.class, () -> new PublicReveal(owner, null));
    }

    @Test
    void getHandsReveal_semRevelacao_devolveVazio() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertTrue(room.getHandsReveal().isEmpty());
    }

    @Test
    void setHandsReveal_comJogoEmAndamento_guardaERecuperaARevelacao() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        HandsReveal reveal = handsRevealOfOthers(room, room.getPlayers().get(0));

        // When
        room.setHandsReveal(reveal);

        // Then
        assertSame(reveal, room.getHandsReveal().orElseThrow());
    }

    @Test
    void setHandsReveal_comRevelacaoNula_lancaIllegalArgument() {
        // Given
        Room room = roomWithPlayers(2);
        room.startGame(MIN_PLAYERS);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setHandsReveal(null));
    }

    @Test
    void setHandsReveal_comRevelacaoNulaEJogoNaoIniciado_priorizaOErroDeArgumento() {
        // Given
        Room room = roomWithPlayers(2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> room.setHandsReveal(null));
    }

    @Test
    void setHandsReveal_comJogoNaoIniciado_lancaIllegalState() {
        // Given
        Room room = roomWithPlayers(3);
        HandsReveal reveal = handsRevealOfOthers(room, room.getPlayers().get(0));

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setHandsReveal(reveal));
        assertTrue(room.getHandsReveal().isEmpty());
    }

    @Test
    void setHandsReveal_comJogoEncerrado_lancaIllegalState() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        HandsReveal reveal = handsRevealOfOthers(room, room.getPlayers().get(0));
        room.changeState(GameState.GAME_OVER);

        // When / Then
        assertThrows(IllegalStateException.class, () -> room.setHandsReveal(reveal));
    }

    @Test
    void setHandsReveal_comOutraRevelacaoPendente_substituiAAnterior() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        HandsReveal first = handsRevealOfOthers(room, room.getPlayers().get(0));
        HandsReveal second = handsRevealOfOthers(room, room.getPlayers().get(1));
        room.setHandsReveal(first);

        // When
        room.setHandsReveal(second);

        // Then
        assertSame(second, room.getHandsReveal().orElseThrow());
    }

    @Test
    void clearHandsReveal_removeARevelacao() {
        // Given
        Room room = roomWithPlayers(3);
        room.startGame(MIN_PLAYERS);
        room.setHandsReveal(handsRevealOfOthers(room, room.getPlayers().get(0)));

        // When
        room.clearHandsReveal();

        // Then
        assertTrue(room.getHandsReveal().isEmpty());
    }

    @Test
    void handsReveal_comCamposNulos_lancaIllegalArgument() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);
        Player owner = Player.human("p2", "Bruno", 2);
        Map<Player, List<Card>> hands = Map.of(owner, List.of(new Card(CardType.HACKER)));

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> new HandsReveal(null, hands));
        assertThrows(IllegalArgumentException.class, () -> new HandsReveal(viewer, null));
    }

    @Test
    void handsReveal_comMapaVazio_lancaIllegalArgument() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> new HandsReveal(viewer, Map.of()));
    }

    @Test
    void handsReveal_comObservadorEntreAsMaos_lancaIllegalArgument() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);
        Map<Player, List<Card>> hands = Map.of(viewer, List.of(new Card(CardType.HACKER)));

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> new HandsReveal(viewer, hands));
    }

    @Test
    void handsReveal_naoMudaQuandoAListaOriginalEAlterada() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);
        Player owner = Player.human("p2", "Bruno", 2);
        List<Card> original = new ArrayList<>(List.of(new Card(CardType.HACKER), new Card(CardType.MAGNATA)));
        Map<Player, List<Card>> source = new HashMap<>();
        source.put(owner, original);
        HandsReveal reveal = new HandsReveal(viewer, source);

        // When
        original.clear();
        source.clear();

        // Then
        assertEquals(1, reveal.hands().size());
        assertEquals(2, reveal.hands().get(owner).size());
    }

    @Test
    void handsReveal_exponhasMapasEListasImutaveis() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);
        Player owner = Player.human("p2", "Bruno", 2);
        HandsReveal reveal = new HandsReveal(viewer, Map.of(owner, List.of(new Card(CardType.HACKER))));

        // When / Then
        assertThrows(UnsupportedOperationException.class, () -> reveal.hands().clear());
        assertThrows(UnsupportedOperationException.class, () -> reveal.hands().get(owner).clear());
    }

    @Test
    void handsReveal_toString_naoExpoeAsCartas() {
        // Given
        Player viewer = Player.human("p1", "Ana", 2);
        Player owner = Player.human("p2", "Bruno", 2);
        HandsReveal reveal = new HandsReveal(viewer, Map.of(owner, List.of(new Card(CardType.SICARIO))));

        // When
        String text = reveal.toString();

        // Then
        assertFalse(text.contains("SICARIO"));
        assertFalse(text.contains("Bruno"));
        assertTrue(text.contains("Ana"));
    }

    /** Monta um HandsReveal com as maos ocultas de todos os jogadores da sala, menos o observador. */
    private HandsReveal handsRevealOfOthers(Room room, Player viewer) {
        Map<Player, List<Card>> hands = new HashMap<>();
        for (Player player : room.getPlayers()) {
            if (player != viewer) {
                hands.put(player, player.getHiddenCards());
            }
        }
        return new HandsReveal(viewer, hands);
    }

    @Test
    void block_comDoisArgumentos_naoEAegis() {
        // Given
        Player blocker = Player.human("p1", "Ana", 2);

        // When
        Block block = new Block(blocker, new Card(CardType.GUARDIA));

        // Then
        assertFalse(block.aegis());
    }

    @Test
    void block_comTresArgumentos_guardaOAegis() {
        // Given
        Player blocker = Player.human("p1", "Ana", 2);

        // When
        Block block = new Block(blocker, new Card(CardType.GUARDIA), true);

        // Then
        assertTrue(block.aegis());
        assertSame(blocker, block.blocker());
    }

    @Test
    void block_comTresArgumentosECamposNulos_lancaExcecao() {
        // Given
        Player blocker = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new Block(null, new Card(CardType.GUARDIA), true));
        assertThrows(IllegalArgumentException.class,
                () -> new Block(blocker, null, true));
    }

    private PendingAction coupAgainstNextPlayer(Room room) {
        Player actor = room.getCurrentPlayer();
        Player target = room.getPlayers().stream()
                .filter(player -> player != actor)
                .findFirst()
                .orElseThrow();
        return new PendingAction(actor, ActionType.GOLPE_DE_ESTADO, target);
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
