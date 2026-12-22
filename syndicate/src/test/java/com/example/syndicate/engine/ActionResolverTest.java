package com.example.syndicate.engine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.example.syndicate.config.GameProperties;
import com.example.syndicate.domain.enums.ActionType;
import com.example.syndicate.domain.enums.CardType;
import com.example.syndicate.domain.enums.GameState;
import com.example.syndicate.domain.model.Card;
import com.example.syndicate.domain.model.CardLoss;
import com.example.syndicate.domain.model.HandsReveal;
import com.example.syndicate.domain.model.Player;
import com.example.syndicate.domain.model.PrivateReveal;
import com.example.syndicate.domain.model.PublicReveal;
import com.example.syndicate.domain.model.Room;

public class ActionResolverTest {

    private static final int MAX_PLAYERS = 6;
    private static final int MIN_PLAYERS = 2;
    private static final int COUP_COST = 7;

    private final GameProperties props = new GameProperties(2, 6, 2, 10, COUP_COST, 7, 7, 1500, 3800);
    private final ActionResolver resolver = new ActionResolver(new ActionRules(props));

    // ---------- validações do resolve ----------

    @Test
    void resolve_foraDeTurnStart_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        room.changeState(GameState.CARD_SELECTION);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.resolve(room, actor, ActionType.RENDA, null));
        assertEquals(2, actor.getCredits());
    }

    @Test
    void resolve_comAtorQueNaoEODaVez_lancaExcecaoSemAlterarNada() {
        // Given
        Room room = startedRoom(2);
        Player notCurrent = otherThan(room, room.getCurrentPlayer());

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.resolve(room, notCurrent, ActionType.RENDA, null));
        assertEquals(2, notCurrent.getCredits());
    }

    @Test
    void resolve_comAlvoEmAcaoQueNaoAceitaAlvo_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        Player other = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.RENDA, other));
        assertEquals(2, actor.getCredits());
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void resolve_comDezCreditosEAcaoDiferenteDeGolpe_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(8);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.RENDA, null));
        assertEquals(10, actor.getCredits());
    }

    @Test
    void resolve_comCreditosInsuficientes_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target));
        assertEquals(2, actor.getCredits());
        assertEquals(2, target.getHiddenCards().size());
    }

    @Test
    void resolve_todasAsAcoesDoEnumTemSuporteNoResolver() {
        // Given: cada acao e declarada por um ator com creditos e cartas suficientes
        for (ActionType action : ActionType.values()) {
            Room room = startedRoom(3);
            Player actor = room.getCurrentPlayer();
            actor.addCredits(7);
            Player target = action.requiresTarget() ? otherThan(room, actor) : null;

            // When / Then: nenhuma acao pode cair no "default" do resolve
            assertDoesNotThrow(() -> resolver.resolve(room, actor, action, target), action.toString());
        }
    }

    // ---------- renda e ajuda externa ----------

    @Test
    void resolve_renda_somaUmCreditoEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();

        // When
        resolver.resolve(room, actor, ActionType.RENDA, null);

        // Then
        assertEquals(3, actor.getCredits());
        assertNotCurrent(room, actor);
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void resolve_ajudaExterna_abreAJanelaDeBloqueioSemSomarOsCreditos() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();

        // When
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // Then
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertTrue(room.getPendingAction().isPresent());
        assertSame(actor, room.getPendingAction().get().actor());
        assertEquals(ActionType.AJUDA_EXTERNA, room.getPendingAction().get().action());
        assertEquals(2, actor.getCredits());
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void closeWindow_aposAjudaExterna_somaDoisCreditosLimpaOPedidoEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(4, actor.getCredits());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void closeWindow_aposAjudaExterna_chamadoDuasVezes_naoSomaDeNovo() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.closeWindow(room));
        assertEquals(4, actor.getCredits());
    }

    @Test
    void resolve_ajudaExterna_comAlvo_lancaExcecaoSemAbrirAJanela() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player other = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, other));
        assertEquals(GameState.TURN_START, room.getState());
        assertTrue(room.getPendingAction().isEmpty());
    }

    @Test
    void resolve_ajudaExterna_comDezCreditos_lancaExcecaoPoisOGolpeEObrigatorio() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(8);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void challenge_duranteAJanelaDeBloqueio_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player other = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, other));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
    }

    // ---------- golpe de estado ----------

    @Test
    void golpe_comAlvoComDuasCartas_cobraEEsperaAEscolha() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);

        // When
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertTrue(room.getCardLoss().isPresent());
        assertSame(target, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN, room.getCardLoss().get().outcome());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(2, target.getHiddenCards().size());
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void golpe_comAlvoComUmaCarta_perdeAutomaticamenteEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());

        // When
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertFalse(target.isAlive());
        assertEquals(2, target.getRevealedCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
        assertEquals(2, actor.getCredits());
    }

    @Test
    void golpe_comAlvoComEscudo_consomeOEscudoESemPerderCarta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        target.equipShield();

        // When
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertFalse(target.isShielded());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(target.getRevealedCards().isEmpty());
        assertEquals(2, actor.getCredits());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void golpe_comAlvoComEscudoEUmaCarta_oEscudoTemPrioridade() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());
        target.equipShield();

        // When
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertTrue(target.isAlive());
        assertEquals(1, target.getHiddenCards().size());
        assertFalse(target.isShielded());
    }

    @Test
    void golpe_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, null));
        assertEquals(2 + COUP_COST, actor.getCredits());
    }

    @Test
    void golpe_contraOProprioAtor_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, actor));
        assertEquals(2 + COUP_COST, actor.getCredits());
    }

    @Test
    void golpe_contraAlvoEliminado_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player dead = otherThan(room, actor);
        eliminate(dead);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, dead));
        assertEquals(2 + COUP_COST, actor.getCredits());
    }

    @Test
    void golpe_contraJogadorDeOutraSala_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Room otherRoom = startedRoom(2);
        Player stranger = otherRoom.getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, stranger));
        assertEquals(2 + COUP_COST, actor.getCredits());
    }

    @Test
    void golpe_queEliminaOPenultimoJogador_encerraOJogo() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());

        // When
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertEquals(GameState.GAME_OVER, room.getState());
        assertTrue(room.getWinner().isPresent());
        assertSame(actor, room.getWinner().get());
    }

    @Test
    void golpe_comDezCreditos_eAcaoObrigatoria() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(8);
        Player target = otherThan(room, actor);

        // When
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertEquals(3, actor.getCredits());
        assertEquals(GameState.CARD_SELECTION, room.getState());
    }

    // ---------- chooseCardToLose ----------

    @Test
    void chooseCardToLose_comCartaDaMao_reveleACartaLimpaOPedidoEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);
        Card chosen = target.getHiddenCards().get(0);

        // When
        resolver.chooseCardToLose(room, target, chosen);

        // Then
        assertEquals(1, target.getHiddenCards().size());
        assertEquals(List.of(chosen), target.getRevealedCards());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void chooseCardToLose_porJogadorQueNaoEOAlvo_lancaExcecaoEMantemAPerdaPendente() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);
        Card card = actor.getHiddenCards().get(0);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToLose(room, actor, card));
        assertTrue(room.getCardLoss().isPresent());
        assertEquals(2, actor.getHiddenCards().size());
        assertEquals(GameState.CARD_SELECTION, room.getState());
    }

    @Test
    void chooseCardToLose_comCartaForaDaMao_lancaExcecaoEMantemAPerdaPendente() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);
        Card notInHand = cardMissingFrom(target);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.chooseCardToLose(room, target, notInHand));
        assertTrue(room.getCardLoss().isPresent());
        assertEquals(2, target.getHiddenCards().size());
        assertEquals(GameState.CARD_SELECTION, room.getState());
    }

    @Test
    void chooseCardToLose_aposErroDeCarta_permiteNovaTentativaComCartaValida() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);
        Card notInHand = cardMissingFrom(target);
        assertThrows(IllegalArgumentException.class,
                () -> resolver.chooseCardToLose(room, target, notInHand));
        Card valid = target.getHiddenCards().get(0);

        // When
        resolver.chooseCardToLose(room, target, valid);

        // Then
        assertEquals(1, target.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
    }

    @Test
    void chooseCardToLose_foraDeCardSelection_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        Player player = room.getCurrentPlayer();
        Card card = player.getHiddenCards().get(0);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToLose(room, player, card));
        assertEquals(2, player.getHiddenCards().size());
    }

    @Test
    void chooseCardToLose_semPedidoPendenteEmCardSelection_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        Player player = room.getCurrentPlayer();
        Card card = player.getHiddenCards().get(0);
        room.changeState(GameState.CARD_SELECTION);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToLose(room, player, card));
    }

    @Test
    void chooseCardToLose_queEliminaOAlvoEDeixaUmVivo_encerraOJogo() {
        // Given
        Room room = startedRoom(2);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(COUP_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.GOLPE_DE_ESTADO, target);
        target.loseCard(target.getHiddenCards().get(0));
        Card last = target.getHiddenCards().get(0);

        // When
        resolver.chooseCardToLose(room, target, last);

        // Then
        assertFalse(target.isAlive());
        assertEquals(GameState.GAME_OVER, room.getState());
        assertSame(actor, room.getWinner().get());
    }

    @Test
    void doisGolpesSeguidos_oSegundoNaoEBloqueadoPeloPedidoDoPrimeiro() {
        // Given
        Room room = startedRoom(3);
        Player first = room.getCurrentPlayer();
        first.addCredits(COUP_COST);
        Player target = otherThan(room, first);
        resolver.resolve(room, first, ActionType.GOLPE_DE_ESTADO, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        Player second = room.getCurrentPlayer();
        second.addCredits(COUP_COST);
        Player secondTarget = otherThan(room, second);

        // When / Then
        resolver.resolve(room, second, ActionType.GOLPE_DE_ESTADO, secondTarget);
        assertEquals(GameState.CARD_SELECTION, room.getState());
    }

    // ---------- taxar e janela de contestacao ----------

    @Test
    void taxar_abreAJanelaDeContestacaoSemAplicarOEfeito() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();

        // When
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertTrue(room.getPendingAction().isPresent());
        assertSame(actor, room.getPendingAction().get().actor());
        assertEquals(ActionType.TAXAR, room.getPendingAction().get().action());
        assertEquals(2, actor.getCredits());
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void taxar_comAlvo_lancaExcecaoSemAbrirAJanela() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player other = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.TAXAR, other));
        assertEquals(GameState.TURN_START, room.getState());
        assertTrue(room.getPendingAction().isEmpty());
    }

    @Test
    void taxar_comDezCreditos_lancaExcecaoPoisOGolpeEObrigatorio() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(8);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.TAXAR, null));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void closeWindow_aposTaxar_somaTresCreditosLimpaOPedidoEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(5, actor.getCredits());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void closeWindow_foraDaJanelaDeContestacao_lancaExcecao() {
        // Given
        Room room = startedRoom(2);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.closeWindow(room));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void closeWindow_semPedidoPendente_lancaExcecao() {
        // Given
        Room room = startedRoom(2);
        room.changeState(GameState.CHALLENGE_WINDOW);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.closeWindow(room));
    }

    @Test
    void closeWindow_chamadoDuasVezes_aSegundaLancaExcecaoENaoSomaDeNovo() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.closeWindow(room));
        assertEquals(5, actor.getCredits());
    }

    @Test
    void taxar_duasVezesSeguidas_oSegundoPedidoNaoEBloqueadoPeloPrimeiro() {
        // Given
        Room room = startedRoom(3);
        Player first = room.getCurrentPlayer();
        resolver.resolve(room, first, ActionType.TAXAR, null);
        resolver.closeWindow(room);
        Player second = room.getCurrentPlayer();

        // When
        resolver.resolve(room, second, ActionType.TAXAR, null);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertSame(second, room.getPendingAction().get().actor());
    }

    @Test
    void resolve_comJanelaDeContestacaoAberta_naoAceitaNovaAcao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.resolve(room, actor, ActionType.RENDA, null));
        assertEquals(2, actor.getCredits());
    }

    // ---------- contestacao ----------

    @Test
    void challenge_comAtorQueTemACarta_contestadorPerdeEAAcaoSegue() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When
        resolver.challenge(room, challenger);

        // Then
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(challenger, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.PROCEED_TO_BLOCK, room.getCardLoss().get().outcome());
        assertEquals(2, actor.getHiddenCards().size());
        assertEquals(2, actor.getCredits());
    }

    @Test
    void challenge_comAtorQueTemACarta_trocaACartaComOBaralho() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        int deckSizeBefore = room.getDeck().size();

        // When
        resolver.challenge(room, challenger);

        // Then
        assertEquals(deckSizeBefore, room.getDeck().size());
        assertEquals(2, actor.getHiddenCards().size());
    }

    @Test
    void chooseCardToLose_aposContestacaoFalha_aplicaOEfeitoEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        resolver.challenge(room, challenger);

        // When
        resolver.chooseCardToLose(room, challenger, challenger.getHiddenCards().get(0));

        // Then
        assertEquals(5, actor.getCredits());
        assertEquals(1, challenger.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void challenge_comContestadorComUmaCarta_eliminaOContestadorEAplicaOEfeito() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        challenger.loseCard(challenger.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When
        resolver.challenge(room, challenger);

        // Then
        assertFalse(challenger.isAlive());
        assertEquals(5, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void challenge_comAtorQueBlefou_atorPerdeEAAcaoECancelada() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When
        resolver.challenge(room, challenger);

        // Then
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(actor, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN, room.getCardLoss().get().outcome());
        assertEquals(2, challenger.getHiddenCards().size());
    }

    @Test
    void chooseCardToLose_aposBlefePego_naoAplicaOEfeitoEPassaAVez() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        resolver.challenge(room, challenger);

        // When
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void challenge_comAtorQueBlefouECartaUnica_atorEEliminadoESemEfeito() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        actor.loseCard(actor.getHiddenCards().getFirst());
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When
        resolver.challenge(room, challenger);

        // Then
        assertFalse(actor.isAlive());
        assertEquals(2, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
    }

    // ---------- validacoes da contestacao ----------

    @Test
    void challenge_pelopropriOAtor_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, actor));
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertTrue(room.getPendingAction().isPresent());
    }

    @Test
    void challenge_porJogadorDeOutraSala_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        Player stranger = startedRoom(2).getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, stranger));
    }

    @Test
    void challenge_porJogadorEliminado_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player dead = otherThan(room, actor);
        eliminate(dead);
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, dead));
    }

    @Test
    void challenge_comContestadorNulo_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        resolver.resolve(room, room.getCurrentPlayer(), ActionType.TAXAR, null);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, null));
    }

    @Test
    void challenge_foraDaJanelaDeContestacao_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player challenger = otherThan(room, room.getCurrentPlayer());

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, challenger));
    }

    @Test
    void challenge_semPedidoPendente_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player challenger = otherThan(room, room.getCurrentPlayer());
        room.changeState(GameState.CHALLENGE_WINDOW);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, challenger));
    }

    @Test
    void challenge_depoisDeFecharAJanela_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, challenger));
        assertEquals(5, actor.getCredits());
    }

    @Test
    void closeWindow_depoisDeContestar_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        resolver.challenge(room, otherThan(room, actor));

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.closeWindow(room));
        assertEquals(2, actor.getCredits());
    }

    // ---------- bloqueio ----------

    @Test
    void block_ajudaExternaBloqueadaPorMagnata_guardaOBloqueioEAbreAContestacao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player blocker = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When
        resolver.block(room, blocker, CardType.MAGNATA);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertTrue(room.getBlock().isPresent());
        assertSame(blocker, room.getBlock().get().blocker());
        assertEquals(new Card(CardType.MAGNATA), room.getBlock().get().claimed());
        assertTrue(room.getPendingAction().isPresent());
        assertEquals(2, actor.getCredits());
    }

    @Test
    void block_comQualquerJogadorVivoMenosOAtor_ePermitidoNaAjudaExterna() {
        // Given
        Room room = startedRoom(4);
        Player actor = room.getCurrentPlayer();
        Player blocker = room.getPlayers().stream()
                .filter(player -> player != actor)
                .skip(2)
                .findFirst()
                .orElseThrow();
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When
        resolver.block(room, blocker, CardType.MAGNATA);

        // Then
        assertSame(blocker, room.getBlock().get().blocker());
    }

    @Test
    void block_porQuemNaoTemACarta_eAceitoPoisBloquearPodeSerBlefe() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player blocker = otherThan(room, actor);
        giveHand(blocker, CardType.HACKER, CardType.HACKER);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When / Then
        assertDoesNotThrow(() -> resolver.block(room, blocker, CardType.MAGNATA));
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
    }

    @Test
    void block_comCartaQueNaoBloqueiaAAcao_lancaExcecaoSemAlterarNada() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player blocker = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, blocker, CardType.HACKER));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertTrue(room.getBlock().isEmpty());
    }

    @Test
    void block_peloProprioAtor_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, actor, CardType.MAGNATA));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertTrue(room.getBlock().isEmpty());
    }

    @Test
    void block_porJogadorDeOutraSala_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        resolver.resolve(room, room.getCurrentPlayer(), ActionType.AJUDA_EXTERNA, null);
        Player stranger = startedRoom(2).getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, stranger, CardType.MAGNATA));
        assertTrue(room.getBlock().isEmpty());
    }

    @Test
    void block_porJogadorEliminado_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player dead = otherThan(room, actor);
        eliminate(dead);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, dead, CardType.MAGNATA));
    }

    @Test
    void block_comBloqueadorNulo_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        resolver.resolve(room, room.getCurrentPlayer(), ActionType.AJUDA_EXTERNA, null);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, null, CardType.MAGNATA));
    }

    @Test
    void block_foraDaJanelaDeBloqueio_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player blocker = otherThan(room, room.getCurrentPlayer());

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, blocker, CardType.MAGNATA));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void block_semPedidoPendente_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player blocker = otherThan(room, room.getCurrentPlayer());
        room.changeState(GameState.BLOCK_WINDOW);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, blocker, CardType.MAGNATA));
    }

    @Test
    void block_segundoBloqueio_lancaExcecaoPoisAJanelaJaMudou() {
        // Given
        Room room = startedRoom(4);
        Player actor = room.getCurrentPlayer();
        List<Player> others = room.getPlayers().stream().filter(player -> player != actor).toList();
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);
        resolver.block(room, others.get(0), CardType.MAGNATA);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, others.get(1), CardType.MAGNATA));
        assertSame(others.get(0), room.getBlock().get().blocker());
    }

    @Test
    void block_aposFecharAJanela_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player blocker = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, blocker, CardType.MAGNATA));
        assertEquals(4, actor.getCredits());
    }

    // ---------- contestacao do bloqueio ----------

    /** Ajuda externa do jogador da vez, bloqueada por outro jogador alegando MAGNATA. */
    private Room roomWithBlockedAjudaExterna(int playerCount, CardType blockerHand) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        Player blocker = otherThan(room, actor);
        giveHand(blocker, blockerHand, blockerHand);
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);
        resolver.block(room, blocker, CardType.MAGNATA);
        return room;
    }

    private Player blockerOf(Room room) {
        return room.getBlock().orElseThrow().blocker();
    }

    @Test
    void closeWindow_comBloqueioSemContestacao_cancelaAAcaoEPassaAVez() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getCredits());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void challenge_deBloqueioVerdadeiro_contestadorPerdeEABlocagemVale() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        Player blocker = blockerOf(room);

        // When
        resolver.challenge(room, actor);

        // Then
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(actor, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN, room.getCardLoss().get().outcome());
        assertEquals(2, blocker.getHiddenCards().size());
    }

    @Test
    void chooseCardToLose_aposBloqueioVerdadeiroContestado_naoAplicaOEfeitoELimpaTudo() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        resolver.challenge(room, actor);

        // When
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void challenge_deBloqueioVerdadeiro_trocaACartaDoBloqueadorComOBaralho() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        Player blocker = blockerOf(room);
        int deckSizeBefore = room.getDeck().size();

        // When
        resolver.challenge(room, actor);

        // Then
        assertEquals(deckSizeBefore, room.getDeck().size());
        assertEquals(2, blocker.getHiddenCards().size());
    }

    @Test
    void challenge_deBloqueioBlefado_bloqueadorPerdeEAAcaoSegue() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.HACKER);
        Player actor = room.getPendingAction().get().actor();
        Player blocker = blockerOf(room);

        // When
        resolver.challenge(room, actor);

        // Then
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(blocker, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.APPLY_ACTION, room.getCardLoss().get().outcome());
    }

    @Test
    void chooseCardToLose_aposBloqueioBlefado_aplicaOEfeitoELimpaTudo() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.HACKER);
        Player actor = room.getPendingAction().get().actor();
        Player blocker = blockerOf(room);
        resolver.challenge(room, actor);

        // When
        resolver.chooseCardToLose(room, blocker, blocker.getHiddenCards().get(0));

        // Then
        assertEquals(4, actor.getCredits());
        assertEquals(1, blocker.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void challenge_deBloqueioBlefadoComBloqueadorDeCartaUnica_eliminaEAplicaOEfeito() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player blocker = otherThan(room, actor);
        giveHand(blocker, CardType.HACKER, CardType.HACKER);
        blocker.loseCard(blocker.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.AJUDA_EXTERNA, null);
        resolver.block(room, blocker, CardType.MAGNATA);

        // When
        resolver.challenge(room, actor);

        // Then
        assertFalse(blocker.isAlive());
        assertEquals(4, actor.getCredits());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void challenge_deBloqueioVerdadeiroComContestadorDeCartaUnica_eliminaOContestador() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        actor.loseCard(actor.getHiddenCards().getFirst());

        // When
        resolver.challenge(room, actor);

        // Then
        assertFalse(actor.isAlive());
        assertEquals(2, actor.getCredits());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void challenge_deBloqueioPorTerceiro_naAjudaExternaEPermitido() {
        // Given
        Room room = roomWithBlockedAjudaExterna(4, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        Player blocker = blockerOf(room);
        Player third = room.getPlayers().stream()
                .filter(player -> player != actor && player != blocker)
                .findFirst()
                .orElseThrow();

        // When
        resolver.challenge(room, third);

        // Then
        assertSame(third, room.getCardLoss().get().loser());
    }

    @Test
    void challenge_deBloqueioPeloProprioBloqueador_lancaExcecao() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player blocker = blockerOf(room);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, blocker));
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertTrue(room.getBlock().isPresent());
    }

    @Test
    void challenge_deBloqueioPorJogadorDeOutraSala_lancaExcecao() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player stranger = startedRoom(2).getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, stranger));
    }

    @Test
    void challenge_deBloqueioPorJogadorEliminado_lancaExcecao() {
        // Given
        Room room = roomWithBlockedAjudaExterna(4, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        Player blocker = blockerOf(room);
        Player dead = room.getPlayers().stream()
                .filter(player -> player != actor && player != blocker)
                .findFirst()
                .orElseThrow();
        eliminate(dead);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.challenge(room, dead));
    }

    @Test
    void closeWindow_depoisDeContestarOBloqueio_lancaExcecao() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        Player actor = room.getPendingAction().get().actor();
        resolver.challenge(room, actor);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.closeWindow(room));
    }

    @Test
    void ajudaExterna_aposBloqueioCancelado_proximaAcaoNaoHerdaOBloqueio() {
        // Given
        Room room = roomWithBlockedAjudaExterna(3, CardType.MAGNATA);
        resolver.closeWindow(room);
        Player next = room.getCurrentPlayer();

        // When
        resolver.resolve(room, next, ActionType.AJUDA_EXTERNA, null);
        resolver.closeWindow(room);

        // Then
        assertEquals(4, next.getCredits());
        assertTrue(room.getBlock().isEmpty());
    }

    // ---------- eliminar (ainda sem a janela de bloqueio) ----------

    private static final int ELIMINAR_COST = 3;

    /** Sala com o jogador da vez segurando um SICARIO e creditos para eliminar. */
    private Room roomReadyToEliminate(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.SICARIO, CardType.HACKER);
        actor.addCredits(ELIMINAR_COST);
        return room;
    }

    @Test
    void eliminar_abreAJanelaDeContestacaoECobraOCusto() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);

        // When
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertSame(target, room.getPendingAction().get().target());
        assertEquals(2, actor.getCredits());
        assertEquals(2, target.getHiddenCards().size());
    }

    @Test
    void eliminar_semContestacao_abreAJanelaDeBloqueioSemAplicarOEfeito() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertTrue(room.getPendingAction().isPresent());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(2, target.getHiddenCards().size());
    }

    @Test
    void taxar_semContestacao_naoAbreJanelaDeBloqueioPoisNaoEBloqueavel() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        resolver.resolve(room, actor, ActionType.TAXAR, null);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.TURN_START, room.getState());
        assertEquals(5, actor.getCredits());
    }

    @Test
    void eliminar_semCreditos_lancaExcecaoSemAbrirAJanela() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.ELIMINAR, target));
        assertEquals(GameState.TURN_START, room.getState());
        assertEquals(2, actor.getCredits());
    }

    @Test
    void eliminar_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.ELIMINAR, null));
        assertEquals(2 + ELIMINAR_COST, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void eliminar_semContestacaoNemBloqueio_alvoEscolheACartaEAVezPassaUmaVez() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // When: ninguem contesta e ninguem bloqueia
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(target, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN, room.getCardLoss().get().outcome());

        // When
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then
        assertEquals(1, target.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_semContestacaoNemBloqueioComAlvoDeCartaUnica_eliminaOAlvoEAVezPassaUmaVez() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertFalse(target.isAlive());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_queDerrubaOUltimoOponente_encerraOJogo() {
        // Given
        Room room = roomReadyToEliminate(2);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.GAME_OVER, room.getState());
        assertSame(actor, room.getWinner().get());
    }

    @Test
    void eliminar_contestadoPorQuemNaoEOAlvo_lancaExcecao() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        List<Player> others = room.getPlayers().stream().filter(player -> player != actor).toList();
        resolver.resolve(room, actor, ActionType.ELIMINAR, others.get(0));

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, others.get(1)));
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
    }

    @Test
    void eliminar_contestadoPeloAlvoComAtorTendoSicario_alvoAindaPodeBloquearDepois() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);
        resolver.challenge(room, target);
        assertSame(target, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.PROCEED_TO_BLOCK, room.getCardLoss().get().outcome());

        // When: o alvo escolhe a carta perdida na contestacao
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then: a acao ainda nao foi aplicada, o alvo pode bloquear
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertEquals(1, target.getHiddenCards().size());
        assertTrue(room.getPendingAction().isPresent());
        assertTrue(room.getCardLoss().isEmpty());
    }

    @Test
    void eliminar_contestacaoFalhaENinguemBloqueia_alvoPerdeAsDuasCartas() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // When: a janela de bloqueio fecha e o efeito tira a ultima carta
        resolver.closeWindow(room);

        // Then
        assertFalse(target.isAlive());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_contestadoPeloAlvoDeCartaUnicaComAtorTendoSicario_encerraSemTravarASala() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // When: o alvo erra a contestacao e perde a ultima carta
        resolver.challenge(room, target);

        // Then: o alvo ja morreu, entao a acao nao abre bloqueio nem trava a sala
        assertFalse(target.isAlive());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_contestadoPeloAlvoComAtorBlefando_atorPerdeECustoEDevolvido() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        actor.addCredits(ELIMINAR_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(2 + ELIMINAR_COST, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, target.getHiddenCards().size());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    // ---------- eliminar bloqueado pela guardia ----------

    /** ELIMINAR do jogador da vez, ja na janela de bloqueio (ninguem contestou). */
    private Room roomEliminarInBlockWindow(int playerCount, CardType targetHand) {
        Room room = roomReadyToEliminate(playerCount);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        giveHand(target, targetHand, targetHand);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);
        resolver.closeWindow(room);
        return room;
    }

    @Test
    void eliminar_alvoBloqueiaComGuardia_abreAContestacaoDoBloqueio() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.GUARDIA);
        Player target = room.getPendingAction().get().target();

        // When
        resolver.block(room, target, CardType.GUARDIA);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertSame(target, room.getBlock().get().blocker());
        assertEquals(2, target.getHiddenCards().size());
    }

    @Test
    void eliminar_bloqueioSemContestacao_cancelaAAcaoEOCustoNaoVolta() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.block(room, target, CardType.GUARDIA);

        // When: ninguem contesta o bloqueio
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_soOAlvoPodeBloquear() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        List<Player> others = room.getPlayers().stream().filter(player -> player != actor).toList();
        resolver.resolve(room, actor, ActionType.ELIMINAR, others.get(0));
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, others.get(1), CardType.GUARDIA));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
    }

    @Test
    void eliminar_bloqueioComCartaQueNaoBloqueia_lancaExcecao() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.GUARDIA);
        Player target = room.getPendingAction().get().target();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, target, CardType.MAGNATA));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
    }

    @Test
    void eliminar_bloqueioVerdadeiroContestadoPeloAtor_atorPerdeEAcaoCancelada() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.block(room, target, CardType.GUARDIA);

        // When
        resolver.challenge(room, actor);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_bloqueioBlefadoContestadoPeloAtor_bloqueadorPerdeEAAcaoSegue() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.HACKER);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.block(room, target, CardType.GUARDIA);

        // When: o alvo blefou, perde uma carta, e o efeito tira a outra
        resolver.challenge(room, actor);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then
        assertFalse(target.isAlive());
        assertTrue(room.getBlock().isEmpty());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void eliminar_apenasOAtorPodeContestarOBloqueio() {
        // Given
        Room room = roomEliminarInBlockWindow(4, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Player third = room.getPlayers().stream()
                .filter(player -> player != actor && player != target)
                .findFirst()
                .orElseThrow();
        resolver.block(room, target, CardType.GUARDIA);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, third));
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
    }

    @Test
    void eliminar_naoBloqueadoDepoisDaContestacaoFalha_aindaPodeSerBloqueado() {
        // Given
        Room room = roomReadyToEliminate(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        giveHand(target, CardType.GUARDIA, CardType.HACKER);
        resolver.resolve(room, actor, ActionType.ELIMINAR, target);
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(1));

        // When: o alvo perdeu a carta na contestacao e ainda bloqueia
        resolver.block(room, target, CardType.GUARDIA);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertSame(target, room.getBlock().get().blocker());
    }

    @Test
    void sobrecargaNaoBloqueavel_aposContestacaoFalha_aplicaDireto() {
        // Given: TAXAR nao e bloqueavel, entao o fluxo nao abre BLOCK_WINDOW
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.TAXAR, null);
        resolver.challenge(room, challenger);

        // When
        resolver.chooseCardToLose(room, challenger, challenger.getHiddenCards().get(0));

        // Then
        assertEquals(GameState.TURN_START, room.getState());
        assertEquals(5, actor.getCredits());
    }

    // ---------- extorquir ----------

    /** Sala em que o jogador da vez tem MERCENARIO e declara EXTORQUIR contra outro jogador. */
    private Room roomWithExtorquirDeclared(int playerCount, int targetCredits) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MERCENARIO, CardType.HACKER);
        Player target = otherThan(room, actor);
        target.removeCredits(target.getCredits());
        target.addCredits(targetCredits);
        resolver.resolve(room, actor, ActionType.EXTORQUIR, target);
        return room;
    }

    @Test
    void extorquir_abreAJanelaDeContestacaoSemMoverCreditos() {
        // Given / When
        Room room = roomWithExtorquirDeclared(3, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2, actor.getCredits());
        assertEquals(5, target.getCredits());
    }

    @Test
    void extorquir_semAlvo_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.EXTORQUIR, null));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void extorquir_semContestacaoNemBloqueio_roubaDoisCreditos() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.closeWindow(room);
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        resolver.closeWindow(room);

        // Then
        assertEquals(4, actor.getCredits());
        assertEquals(3, target.getCredits());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void extorquir_comAlvoComUmCredito_roubaApenasUm() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 1);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertEquals(3, actor.getCredits());
        assertEquals(0, target.getCredits());
    }

    @Test
    void extorquir_comAlvoSemCreditos_naoRoubaENaoTravaASala() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 0);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(0, target.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void extorquir_bloqueadoPeloAlvoComAgenteDuplo_naoRouba() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When
        resolver.block(room, target, CardType.AGENTE_DUPLO);
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(5, target.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void extorquir_bloqueadoPeloAlvoComMercenario_naoRouba() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When
        resolver.block(room, target, CardType.MERCENARIO);
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(5, target.getCredits());
    }

    @Test
    void extorquir_bloqueioComCartaQueNaoBloqueia_lancaExcecao() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, target, CardType.MAGNATA));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
    }

    @Test
    void extorquir_soOAlvoPodeBloquear() {
        // Given
        Room room = roomWithExtorquirDeclared(4, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Player third = room.getPlayers().stream()
                .filter(player -> player != actor && player != target)
                .findFirst()
                .orElseThrow();
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, third, CardType.AGENTE_DUPLO));
    }

    @Test
    void extorquir_contestadoPeloAlvoQuandoAtorBlefa_atorPerdeECustoVolta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.EXTORQUIR, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, actor.getCredits());
        assertEquals(2, target.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void extorquir_alvoContestaEErraEMorre_naoRoubaDeJogadorEliminado() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        target.loseCard(target.getHiddenCards().getFirst());

        // When: o alvo erra a contestacao e perde a ultima carta
        resolver.challenge(room, target);

        // Then
        assertFalse(target.isAlive());
        assertEquals(2, actor.getCredits());
        assertEquals(5, target.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void extorquir_bloqueioContestadoEPerdido_roubaMesmoAssim() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        giveHand(target, CardType.HACKER, CardType.HACKER);
        resolver.closeWindow(room);
        resolver.block(room, target, CardType.AGENTE_DUPLO);

        // When: o ator contesta o bloqueio, o alvo blefou e perde uma carta
        resolver.challenge(room, actor);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then: o bloqueio caiu e o roubo acontece
        assertEquals(4, actor.getCredits());
        assertEquals(3, target.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
    }

    // ---------- espionar ----------

    /** Sala em que o jogador da vez tem HACKER e declara ESPIONAR contra outro jogador. */
    private Room roomWithEspionarDeclared(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.MAGNATA);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ESPIONAR, target);
        return room;
    }

    @Test
    void espionar_abreAJanelaDeContestacaoCobraUmCreditoESemRevelar() {
        // Given / When
        Room room = roomWithEspionarDeclared(3);
        Player actor = room.getPendingAction().get().actor();

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(1, actor.getCredits());
        assertTrue(room.getPrivateReveal().isEmpty());
    }

    @Test
    void espionar_semCreditos_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.removeCredits(actor.getCredits());
        Player target = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.ESPIONAR, target));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void espionar_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.ESPIONAR, null));
        assertEquals(2, actor.getCredits());
    }

    @Test
    void espionar_semContestacaoNemBloqueio_atorVeUmaCartaDoAlvo() {
        // Given
        Room room = roomWithEspionarDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        List<Card> targetHand = target.getHiddenCards();

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        PrivateReveal reveal = room.getPrivateReveal().orElseThrow();
        assertSame(actor, reveal.viewer());
        assertSame(target, reveal.owner());
        assertTrue(targetHand.contains(reveal.card()));
        assertEquals(2, target.getHiddenCards().size());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void espionar_naoAlteraAMaoDoAlvo() {
        // Given
        Room room = roomWithEspionarDeclared(3);
        Player target = room.getPendingAction().get().target();
        List<Card> before = target.getHiddenCards();

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertEquals(before, target.getHiddenCards());
        assertTrue(target.getRevealedCards().isEmpty());
    }

    @Test
    void espionar_comAlvoDeCartaUnica_veAUnicaCarta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.MAGNATA);
        Player target = otherThan(room, actor);
        giveHand(target, CardType.SICARIO, CardType.SICARIO);
        target.loseCard(target.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.ESPIONAR, target);

        // When
        resolver.closeWindow(room);
        resolver.closeWindow(room);

        // Then
        assertEquals(new Card(CardType.SICARIO), room.getPrivateReveal().get().card());
    }

    @Test
    void espionar_bloqueadoPeloAlvoComHacker_naoRevelaNada() {
        // Given
        Room room = roomWithEspionarDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When
        resolver.block(room, target, CardType.HACKER);
        resolver.closeWindow(room);

        // Then
        assertTrue(room.getPrivateReveal().isEmpty());
        assertEquals(1, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void espionar_bloqueioComCartaQueNaoBloqueia_lancaExcecao() {
        // Given
        Room room = roomWithEspionarDeclared(3);
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.block(room, target, CardType.GUARDIA));
        assertTrue(room.getPrivateReveal().isEmpty());
    }

    @Test
    void espionar_soOAlvoPodeBloquear() {
        // Given
        Room room = roomWithEspionarDeclared(4);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Player third = room.getPlayers().stream()
                .filter(player -> player != actor && player != target)
                .findFirst()
                .orElseThrow();
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, third, CardType.HACKER));
    }

    @Test
    void espionar_atorBlefaEAlvoContesta_atorPerdeCustoVoltaENaoRevelaNada() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.MAGNATA);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ESPIONAR, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertTrue(room.getPrivateReveal().isEmpty());
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertNotCurrent(room, actor);
    }

    @Test
    void espionar_alvoContestaEErraEMorre_naoRevelaCartaDeJogadorEliminado() {
        // Given
        Room room = roomWithEspionarDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        target.loseCard(target.getHiddenCards().getFirst());

        // When
        resolver.challenge(room, target);

        // Then
        assertFalse(target.isAlive());
        assertTrue(room.getPrivateReveal().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void espionar_bloqueioBlefadoContestadoPeloAtor_aAcaoSegueERevela() {
        // Given
        Room room = roomWithEspionarDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        giveHand(target, CardType.MAGNATA, CardType.MAGNATA);
        resolver.closeWindow(room);
        resolver.block(room, target, CardType.HACKER);

        // When: o alvo blefou, perde uma carta e a espionagem acontece sobre a restante
        resolver.challenge(room, actor);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then
        PrivateReveal reveal = room.getPrivateReveal().orElseThrow();
        assertSame(actor, reveal.viewer());
        assertSame(target, reveal.owner());
        assertEquals(new Card(CardType.MAGNATA), reveal.card());
        assertEquals(1, target.getHiddenCards().size());
    }

    // ---------- infiltrar ----------

    /** Sala em que o jogador da vez tem AGENTE_DUPLO e declara INFILTRAR. */
    private Room roomWithInfiltrarDeclared(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.AGENTE_DUPLO, CardType.HACKER);
        resolver.resolve(room, actor, ActionType.INFILTRAR, null);
        return room;
    }

    /** Declara INFILTRAR e fecha a contestacao: o ator ja comprou as duas cartas. */
    private Room roomInCardExchange(int playerCount) {
        Room room = roomWithInfiltrarDeclared(playerCount);
        resolver.closeWindow(room);
        return room;
    }

    @Test
    void infiltrar_abreAJanelaDeContestacaoSemComprarCartas() {
        // Given / When
        Room room = roomWithInfiltrarDeclared(3);
        Player actor = room.getPendingAction().get().actor();

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2, actor.getHiddenCards().size());
        assertEquals(18 - 3 * 2, room.getDeck().size());
    }

    @Test
    void infiltrar_comAlvo_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player other = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.INFILTRAR, other));
    }

    @Test
    void infiltrar_semContestacao_naoAbreJanelaDeBloqueioEAtorCompraDuasCartas() {
        // Given
        Room room = roomWithInfiltrarDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        int deckBefore = room.getDeck().size();

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.CARD_EXCHANGE, room.getState());
        assertEquals(4, actor.getHiddenCards().size());
        assertEquals(deckBefore - 2, room.getDeck().size());
        assertSame(actor, room.getCardExchange().get().player());
        assertEquals(2, room.getCardExchange().get().keep());
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void chooseCardToKeep_mantendoDuasCartas_devolveAsOutrasAoBaralhoEPassaAVez() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();
        List<Card> hand = actor.getHiddenCards();
        List<Card> keep = List.of(hand.get(0), hand.get(1));
        int deckBefore = room.getDeck().size();

        // When
        resolver.chooseCardToKeep(room, actor, keep);

        // Then
        assertEquals(2, actor.getHiddenCards().size());
        assertTrue(actor.getHiddenCards().containsAll(keep));
        assertEquals(deckBefore + 2, room.getDeck().size());
        assertTrue(actor.getRevealedCards().isEmpty());
        assertTrue(room.getCardExchange().isEmpty());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void chooseCardToKeep_comAtorDeCartaUnica_mantemApenasUma() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.AGENTE_DUPLO, CardType.HACKER);
        actor.loseCard(actor.getHiddenCards().get(1));
        resolver.resolve(room, actor, ActionType.INFILTRAR, null);
        resolver.closeWindow(room);
        assertEquals(1, room.getCardExchange().get().keep());
        assertEquals(3, actor.getHiddenCards().size());
        List<Card> keep = List.of(actor.getHiddenCards().get(0));

        // When
        resolver.chooseCardToKeep(room, actor, keep);

        // Then
        assertEquals(1, actor.getHiddenCards().size());
        assertTrue(actor.isAlive());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void chooseCardToKeep_porJogadorQueNaoEOAtor_lancaExcecaoEMantemATroca() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();
        Player other = otherThan(room, actor);
        List<Card> keep = other.getHiddenCards();

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.chooseCardToKeep(room, other, keep));
        assertTrue(room.getCardExchange().isPresent());
        assertEquals(4, actor.getHiddenCards().size());
    }

    @Test
    void chooseCardToKeep_comQuantidadeErrada_lancaExcecaoSemAlterarNada() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();
        List<Card> tooFew = List.of(actor.getHiddenCards().get(0));
        List<Card> tooMany = actor.getHiddenCards();
        int deckBefore = room.getDeck().size();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.chooseCardToKeep(room, actor, tooFew));
        assertThrows(IllegalArgumentException.class, () -> resolver.chooseCardToKeep(room, actor, tooMany));
        assertEquals(4, actor.getHiddenCards().size());
        assertEquals(deckBefore, room.getDeck().size());
        assertTrue(room.getCardExchange().isPresent());
    }

    @Test
    void chooseCardToKeep_comCartaForaDaMao_lancaExcecaoSemAlterarNada() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();
        Card notInHand = cardMissingFrom(actor);
        List<Card> keep = List.of(actor.getHiddenCards().get(0), notInHand);
        int deckBefore = room.getDeck().size();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.chooseCardToKeep(room, actor, keep));
        assertEquals(4, actor.getHiddenCards().size());
        assertEquals(deckBefore, room.getDeck().size());
        assertEquals(GameState.CARD_EXCHANGE, room.getState());
    }

    @Test
    void chooseCardToKeep_comMesmaCartaDuasVezesMasSoUmaNaMao_lancaExcecao() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();
        Card single = actor.getHiddenCards().get(0);
        long copies = actor.getHiddenCards().stream().filter(single::equals).count();
        // so faz sentido testar o caso quando a mao nao tem duas copias desta carta
        if (copies >= 2) {
            return;
        }
        List<Card> keep = List.of(single, single);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.chooseCardToKeep(room, actor, keep));
        assertEquals(4, actor.getHiddenCards().size());
    }

    @Test
    void chooseCardToKeep_comListaNula_lancaExcecao() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.chooseCardToKeep(room, actor, null));
    }

    @Test
    void chooseCardToKeep_foraDaFaseDeTroca_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        List<Card> keep = actor.getHiddenCards();

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.chooseCardToKeep(room, actor, keep));
    }

    @Test
    void chooseCardToKeep_semTrocaPendenteEmCardExchange_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        List<Card> keep = actor.getHiddenCards();
        room.changeState(GameState.CARD_EXCHANGE);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.chooseCardToKeep(room, actor, keep));
    }

    @Test
    void chooseCardToKeep_chamadoDuasVezes_aSegundaLancaExcecao() {
        // Given
        Room room = roomInCardExchange(3);
        Player actor = room.getCardExchange().get().player();
        List<Card> keep = List.of(actor.getHiddenCards().get(0), actor.getHiddenCards().get(1));
        resolver.chooseCardToKeep(room, actor, keep);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.chooseCardToKeep(room, actor, keep));
    }

    @Test
    void infiltrar_atorBlefaEAlguemContesta_atorPerdeCartaESemComprar() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.MAGNATA);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.INFILTRAR, null);
        int deckBefore = room.getDeck().size();

        // When
        resolver.challenge(room, challenger);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(deckBefore, room.getDeck().size());
        assertTrue(room.getCardExchange().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void infiltrar_contestacaoFalhaENinguemMais_atorAindaTrocaAsCartas() {
        // Given
        Room room = roomWithInfiltrarDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player challenger = otherThan(room, actor);

        // When: o contestador erra, perde uma carta e a acao segue
        resolver.challenge(room, challenger);
        resolver.chooseCardToLose(room, challenger, challenger.getHiddenCards().get(0));

        // Then
        assertEquals(GameState.CARD_EXCHANGE, room.getState());
        assertEquals(4, actor.getHiddenCards().size());
    }

    @Test
    void infiltrar_naoPodeSerBloqueada() {
        // Given
        Room room = roomWithInfiltrarDeclared(3);
        Player blocker = otherThan(room, room.getPendingAction().get().actor());

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, blocker, CardType.MAGNATA));
    }

    // ---------- monopolio (sobrecarga do magnata) ----------

    private static final int MONOPOLIO_COST = 2;

    /** Sala em que o jogador da vez tem MAGNATA e declara MONOPOLIO. Todos comecam com 2 creditos. */
    private Room roomWithMonopolioDeclared(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        resolver.resolve(room, actor, ActionType.MONOPOLIO, null);
        return room;
    }

    private Player actorOf(Room room) {
        return room.getPendingAction().orElseThrow().actor();
    }

    @Test
    void monopolio_abreAJanelaDeContestacaoECobraODoisSemAplicarOEfeito() {
        // Given / When
        Room room = roomWithMonopolioDeclared(3);
        Player actor = actorOf(room);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2 - MONOPOLIO_COST, actor.getCredits());
        room.getPlayers().stream()
                .filter(player -> player != actor)
                .forEach(player -> assertEquals(2, player.getCredits()));
    }

    @Test
    void monopolio_semCreditosSuficientes_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.removeCredits(actor.getCredits() - 1);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.MONOPOLIO, null));
        assertEquals(GameState.TURN_START, room.getState());
        assertEquals(1, actor.getCredits());
    }

    @Test
    void monopolio_comAlvo_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player other = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.MONOPOLIO, other));
    }

    @Test
    void monopolio_semContestacao_naoAbreBloqueioPoisNaoEBloqueavel() {
        // Given
        Room room = roomWithMonopolioDeclared(3);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.TURN_START, room.getState());
        assertTrue(room.getPendingAction().isEmpty());
    }

    @Test
    void monopolio_semContestacao_somaQuatroERoubaUmDeCadaOponente() {
        // Given
        Room room = roomWithMonopolioDeclared(4);
        Player actor = actorOf(room);

        // When
        resolver.closeWindow(room);

        // Then: 2 - 2 (custo) + 4 (banco) + 3 oponentes x 1 = 7
        assertEquals(7, actor.getCredits());
        room.getPlayers().stream()
                .filter(player -> player != actor)
                .forEach(player -> assertEquals(1, player.getCredits()));
        assertNotCurrent(room, actor);
    }

    @Test
    void monopolio_ignoraOponenteSemCreditos() {
        // Given
        Room room = roomWithMonopolioDeclared(3);
        Player actor = actorOf(room);
        List<Player> opponents = room.getPlayers().stream().filter(player -> player != actor).toList();
        opponents.get(0).removeCredits(opponents.get(0).getCredits());

        // When
        resolver.closeWindow(room);

        // Then: 0 + 4 + 1 (so o segundo oponente tinha credito)
        assertEquals(5, actor.getCredits());
        assertEquals(0, opponents.get(0).getCredits());
        assertEquals(1, opponents.get(1).getCredits());
    }

    @Test
    void monopolio_naoRoubaDeOponenteEliminado() {
        // Given
        Room room = roomWithMonopolioDeclared(4);
        Player actor = actorOf(room);
        List<Player> opponents = room.getPlayers().stream().filter(player -> player != actor).toList();
        Player dead = opponents.get(0);
        eliminate(dead);

        // When
        resolver.closeWindow(room);

        // Then: 0 + 4 + 2 oponentes vivos
        assertEquals(6, actor.getCredits());
        assertEquals(2, dead.getCredits());
    }

    @Test
    void monopolio_permiteAtorPassarDoLimiteDeCreditos() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.HACKER);
        actor.addCredits(7);
        resolver.resolve(room, actor, ActionType.MONOPOLIO, null);

        // When: 9 - 2 = 7, depois +4 +2 = 13
        resolver.closeWindow(room);

        // Then
        assertEquals(13, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void monopolio_naoPodeSerBloqueada() {
        // Given
        Room room = roomWithMonopolioDeclared(3);
        Player blocker = otherThan(room, actorOf(room));

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, blocker, CardType.MAGNATA));
    }

    @Test
    void monopolio_atorBlefaEAlguemContesta_perdeACartaEOCustoNaoVolta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        Player challenger = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.MONOPOLIO, null);

        // When
        resolver.challenge(room, challenger);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then: sobrecarga pega no blefe perde os creditos pagos
        assertEquals(0, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, challenger.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void monopolio_contestacaoFalha_contestadorPerdeEAAcaoAindaSegue() {
        // Given
        Room room = roomWithMonopolioDeclared(3);
        Player actor = actorOf(room);
        Player challenger = otherThan(room, actor);

        // When
        resolver.challenge(room, challenger);
        resolver.chooseCardToLose(room, challenger, challenger.getHiddenCards().get(0));

        // Then: 0 + 4 + 2 oponentes x 1 (o contestador tambem perde 1)
        assertEquals(6, actor.getCredits());
        assertEquals(1, challenger.getHiddenCards().size());
        assertEquals(1, challenger.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void monopolio_contestacaoFalhaComContestadorDeCartaUnica_eliminaEAindaRouba() {
        // Given
        Room room = roomWithMonopolioDeclared(4);
        Player actor = actorOf(room);
        Player challenger = otherThan(room, actor);
        challenger.loseCard(challenger.getHiddenCards().getFirst());

        // When
        resolver.challenge(room, challenger);

        // Then: o contestador morre e nao e mais roubado
        assertFalse(challenger.isAlive());
        assertEquals(2, challenger.getCredits());
        assertEquals(0 + 4 + 2, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
    }

    // ---------- ataque orbital (sobrecarga do sicario) ----------

    private static final int ATAQUE_ORBITAL_COST = 6;

    /** Sala em que o jogador da vez tem SICARIO e creditos para o ataque orbital. */
    private Room roomReadyForOrbitalStrike(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.SICARIO, CardType.HACKER);
        actor.addCredits(ATAQUE_ORBITAL_COST);
        return room;
    }

    @Test
    void ataqueOrbital_abreAJanelaDeContestacaoECobraSeis() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);

        // When
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2, actor.getCredits());
        assertEquals(2, target.getHiddenCards().size());
    }

    @Test
    void ataqueOrbital_semCreditosSuficientes_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(ATAQUE_ORBITAL_COST - 3);
        Player target = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void ataqueOrbital_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, null));
        assertEquals(2 + ATAQUE_ORBITAL_COST, actor.getCredits());
    }

    @Test
    void ataqueOrbital_semContestacao_naoAbreJanelaDeBloqueioEAlvoEscolheACarta() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);

        // When
        resolver.closeWindow(room);

        // Then: vai direto para a perda de carta, sem janela de bloqueio
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(target, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN, room.getCardLoss().get().outcome());
    }

    @Test
    void ataqueOrbital_alvoEscolheACartaEAVezPassaUmaVez() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);
        resolver.closeWindow(room);

        // When
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then
        assertEquals(1, target.getHiddenCards().size());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void ataqueOrbital_guardiaNaoConsegueBloquear() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        giveHand(target, CardType.GUARDIA, CardType.GUARDIA);
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);
        resolver.closeWindow(room);

        // When / Then: a janela de bloqueio nunca abre, entao nao ha o que bloquear
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, target, CardType.GUARDIA));
    }

    @Test
    void ataqueOrbital_comAlvoDeCartaUnica_eliminaOAlvoDireto() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);

        // When
        resolver.closeWindow(room);

        // Then
        assertFalse(target.isAlive());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void ataqueOrbital_queDerrubaOUltimoOponente_encerraOJogo() {
        // Given
        Room room = roomReadyForOrbitalStrike(2);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        target.loseCard(target.getHiddenCards().getFirst());
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.GAME_OVER, room.getState());
        assertSame(actor, room.getWinner().get());
    }

    @Test
    void ataqueOrbital_contestadoPorQuemNaoEOAlvo_lancaExcecao() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        List<Player> others = room.getPlayers().stream().filter(player -> player != actor).toList();
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, others.get(0));

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, others.get(1)));
    }

    @Test
    void ataqueOrbital_atorBlefaEAlvoContesta_atorPerdeAsDuasCoisasECustoNaoVolta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        actor.addCredits(ATAQUE_ORBITAL_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then: sobrecarga pega no blefe perde os 6 creditos pagos e uma carta
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, target.getHiddenCards().size());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void ataqueOrbital_alvoContestaEErra_perdeUmaCartaNaContestacaoEOutraNoAtaque() {
        // Given
        Room room = roomReadyForOrbitalStrike(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.ATAQUE_ORBITAL, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then: sem janela de bloqueio, o efeito aplica logo e o alvo morre
        assertFalse(target.isAlive());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    // ---------- drenagem total (sobrecarga do mercenario) ----------

    private static final int DRENAGEM_TOTAL_COST = 2;

    /** Sala em que o jogador da vez tem MERCENARIO e declara DRENAGEM_TOTAL contra um alvo com os creditos informados. */
    private Room roomWithDrenagemDeclared(int playerCount, int targetCredits) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MERCENARIO, CardType.HACKER);
        actor.addCredits(DRENAGEM_TOTAL_COST);
        Player target = otherThan(room, actor);
        target.removeCredits(target.getCredits());
        target.addCredits(targetCredits);
        resolver.resolve(room, actor, ActionType.DRENAGEM_TOTAL, target);
        return room;
    }

    /** Declara, fecha a contestacao e devolve o saldo final do alvo e do ator. */
    private int[] drainAndGetBalances(int targetCredits) {
        Room room = roomWithDrenagemDeclared(3, targetCredits);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);
        return new int[]{actor.getCredits(), target.getCredits()};
    }

    @Test
    void drenagemTotal_abreAJanelaDeContestacaoECobraDoisSemMoverCreditos() {
        // Given / When
        Room room = roomWithDrenagemDeclared(3, 6);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2, actor.getCredits());
        assertEquals(6, target.getCredits());
    }

    @Test
    void drenagemTotal_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(DRENAGEM_TOTAL_COST);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.DRENAGEM_TOTAL, null));
        assertEquals(2 + DRENAGEM_TOTAL_COST, actor.getCredits());
    }

    @Test
    void drenagemTotal_roubaAMetadeDoSaldoDoAlvo() {
        // Given / When: ator 2 - 0 (custo ja pago na sala acima) e alvo com 6
        int[] balances = drainAndGetBalances(6);

        // Then: ator 2 + 3, alvo 6 - 3
        assertEquals(2 + 3, balances[0]);
        assertEquals(3, balances[1]);
    }

    @Test
    void drenagemTotal_arredondaParaBaixoComSaldoImpar() {
        // Given / When
        int[] balances = drainAndGetBalances(5);

        // Then: metade de 5 arredondada para baixo e 2
        assertEquals(2 + 2, balances[0]);
        assertEquals(3, balances[1]);
    }

    @Test
    void drenagemTotal_comAlvoDeUmCredito_naoRouba() {
        // Given / When
        int[] balances = drainAndGetBalances(1);

        // Then: metade de 1 arredondada para baixo e 0
        assertEquals(2, balances[0]);
        assertEquals(1, balances[1]);
    }

    @Test
    void drenagemTotal_comAlvoSemCreditos_naoRoubaENaoTravaASala() {
        // Given
        Room room = roomWithDrenagemDeclared(3, 0);
        Player actor = room.getPendingAction().get().actor();

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void drenagemTotal_semContestacao_naoAbreBloqueioNemMesmoParaCartasQueBloqueiamExtorquir() {
        // Given
        Room room = roomWithDrenagemDeclared(3, 6);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        giveHand(target, CardType.AGENTE_DUPLO, CardType.MERCENARIO);

        // When
        resolver.closeWindow(room);

        // Then: sem janela de bloqueio, o efeito aplicou direto
        assertEquals(GameState.TURN_START, room.getState());
        assertEquals(3, target.getCredits());
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, target, CardType.AGENTE_DUPLO));
        assertNotCurrent(room, actor);
    }

    @Test
    void drenagemTotal_alvoContestaEErraEMorre_naoRoubaDeJogadorEliminado() {
        // Given
        Room room = roomWithDrenagemDeclared(3, 6);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        target.loseCard(target.getHiddenCards().getFirst());

        // When
        resolver.challenge(room, target);

        // Then
        assertFalse(target.isAlive());
        assertEquals(6, target.getCredits());
        assertEquals(2, actor.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void drenagemTotal_alvoContestaEErra_perdeUmaCartaEAindaESaqueado() {
        // Given
        Room room = roomWithDrenagemDeclared(3, 6);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then
        assertEquals(1, target.getHiddenCards().size());
        assertEquals(3, target.getCredits());
        assertEquals(5, actor.getCredits());
    }

    @Test
    void drenagemTotal_atorBlefaEAlvoContesta_perdeCartaECustoNaoVolta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.HACKER);
        actor.addCredits(DRENAGEM_TOTAL_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.DRENAGEM_TOTAL, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then: sobrecarga pega no blefe perde os 2 creditos pagos e uma carta
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, target.getCredits());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void drenagemTotal_contestadaPorQuemNaoEOAlvo_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MERCENARIO, CardType.HACKER);
        actor.addCredits(DRENAGEM_TOTAL_COST);
        List<Player> others = room.getPlayers().stream().filter(player -> player != actor).toList();
        resolver.resolve(room, actor, ActionType.DRENAGEM_TOTAL, others.get(0));

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.challenge(room, others.get(1)));
    }

    // ---------- vazamento publico (sobrecarga do hacker) ----------

    private static final int VAZAMENTO_PUBLICO_COST = 3;

    /** Sala em que o jogador da vez tem HACKER e declara VAZAMENTO_PUBLICO contra outro jogador. */
    private Room roomWithVazamentoDeclared(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.HACKER, CardType.MAGNATA);
        actor.addCredits(VAZAMENTO_PUBLICO_COST);
        Player target = otherThan(room, actor);
        giveHand(target, CardType.SICARIO, CardType.GUARDIA);
        resolver.resolve(room, actor, ActionType.VAZAMENTO_PUBLICO, target);
        return room;
    }

    /** Declara e fecha a contestacao: o ator ja viu a carta e a sala espera a decisao. */
    private Room roomWaitingRevealDecision(int playerCount) {
        Room room = roomWithVazamentoDeclared(playerCount);
        resolver.closeWindow(room);
        return room;
    }

    @Test
    void vazamentoPublico_abreAJanelaDeContestacaoECobraTresSemRevelarNada() {
        // Given / When
        Room room = roomWithVazamentoDeclared(3);
        Player actor = room.getPendingAction().get().actor();

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2, actor.getCredits());
        assertTrue(room.getPrivateReveal().isEmpty());
        assertTrue(room.getPublicReveal().isEmpty());
    }

    @Test
    void vazamentoPublico_semCreditosSuficientes_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.VAZAMENTO_PUBLICO, target));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void vazamentoPublico_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(VAZAMENTO_PUBLICO_COST);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.VAZAMENTO_PUBLICO, null));
        assertEquals(2 + VAZAMENTO_PUBLICO_COST, actor.getCredits());
    }

    @Test
    void vazamentoPublico_semContestacao_naoAbreBloqueioEEsperaADecisaoDoAtor() {
        // Given
        Room room = roomWithVazamentoDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.REVEAL_DECISION, room.getState());
        PrivateReveal seen = room.getPrivateReveal().orElseThrow();
        assertSame(actor, seen.viewer());
        assertSame(target, seen.owner());
        assertTrue(target.getHiddenCards().contains(seen.card()));
        assertTrue(room.getPublicReveal().isEmpty());
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void decideForcedReveal_naoForcando_apenasEncerraSemMexerNasCartas() {
        // Given
        Room room = roomWaitingRevealDecision(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        List<Card> targetBefore = target.getHiddenCards();
        int deckBefore = room.getDeck().size();

        // When
        resolver.decideForcedReveal(room, actor, false);

        // Then
        assertEquals(targetBefore, target.getHiddenCards());
        assertEquals(deckBefore, room.getDeck().size());
        assertTrue(room.getPublicReveal().isEmpty());
        assertTrue(room.getPrivateReveal().isEmpty());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void decideForcedReveal_forcando_revelaParaTodosETrocaACartaDoAlvo() {
        // Given
        Room room = roomWaitingRevealDecision(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Card seen = room.getPrivateReveal().get().card();
        int deckBefore = room.getDeck().size();

        // When
        resolver.decideForcedReveal(room, actor, true);

        // Then
        PublicReveal revealed = room.getPublicReveal().orElseThrow();
        assertSame(target, revealed.owner());
        assertEquals(seen, revealed.card());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(target.getRevealedCards().isEmpty());
        assertEquals(deckBefore, room.getDeck().size());
        assertTrue(room.getPrivateReveal().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void decideForcedReveal_forcando_naoFazOAlvoPerderVida() {
        // Given
        Room room = roomWaitingRevealDecision(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.decideForcedReveal(room, actor, true);

        // Then
        assertTrue(target.isAlive());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(target.getRevealedCards().isEmpty());
    }

    @Test
    void decideForcedReveal_porQuemNaoEOAtor_lancaExcecaoEMantemAFase() {
        // Given
        Room room = roomWaitingRevealDecision(3);
        Player target = room.getPendingAction().get().target();

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.decideForcedReveal(room, target, true));
        assertEquals(GameState.REVEAL_DECISION, room.getState());
        assertTrue(room.getPrivateReveal().isPresent());
        assertTrue(room.getPublicReveal().isEmpty());
    }

    @Test
    void decideForcedReveal_foraDaFaseDeDecisao_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.decideForcedReveal(room, actor, true));
    }

    @Test
    void decideForcedReveal_semPedidoOuRevelacao_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        room.changeState(GameState.REVEAL_DECISION);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.decideForcedReveal(room, actor, true));
    }

    @Test
    void decideForcedReveal_chamadoDuasVezes_aSegundaLancaExcecao() {
        // Given
        Room room = roomWaitingRevealDecision(3);
        Player actor = room.getPendingAction().get().actor();
        resolver.decideForcedReveal(room, actor, false);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.decideForcedReveal(room, actor, true));
    }

    @Test
    void decideForcedReveal_comCartaQueSaiuDaMaoDoAlvo_lancaExcecaoSemAlterarOBaralho() {
        // Given
        Room room = roomWaitingRevealDecision(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Card seen = room.getPrivateReveal().get().card();
        target.replaceCard(seen, new Card(CardType.AGENTE_DUPLO));
        int deckBefore = room.getDeck().size();

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.decideForcedReveal(room, actor, true));
        assertEquals(deckBefore, room.getDeck().size());
        assertTrue(room.getPublicReveal().isEmpty());
    }

    @Test
    void vazamentoPublico_naoPodeSerBloqueado() {
        // Given
        Room room = roomWithVazamentoDeclared(3);
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When / Then: a janela de bloqueio nunca abriu
        assertEquals(GameState.REVEAL_DECISION, room.getState());
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, target, CardType.HACKER));
    }

    @Test
    void vazamentoPublico_alvoContestaEErraEMorre_naoRevelaNadaENaoTravaASala() {
        // Given
        Room room = roomWithVazamentoDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        target.loseCard(target.getHiddenCards().getFirst());

        // When
        resolver.challenge(room, target);

        // Then
        assertFalse(target.isAlive());
        assertTrue(room.getPrivateReveal().isEmpty());
        assertTrue(room.getPublicReveal().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void vazamentoPublico_alvoContestaEErraEFicaVivo_aindaEspionadoDepois() {
        // Given
        Room room = roomWithVazamentoDeclared(3);
        Player target = room.getPendingAction().get().target();

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then: a acao segue e espera a decisao do ator sobre a carta que restou
        assertEquals(GameState.REVEAL_DECISION, room.getState());
        assertEquals(1, target.getHiddenCards().size());
        assertEquals(target.getHiddenCards().get(0), room.getPrivateReveal().get().card());
    }

    @Test
    void vazamentoPublico_atorBlefaEAlvoContesta_atorPerdeCartaECustoNaoVolta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.MAGNATA);
        actor.addCredits(VAZAMENTO_PUBLICO_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.VAZAMENTO_PUBLICO, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then: sobrecarga pega no blefe perde os 3 creditos pagos e uma carta
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertTrue(room.getPrivateReveal().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    // ---------- sabotagem de dados (sobrecarga do agente duplo) ----------

    private static final int SABOTAGEM_COST = 3;

    /** Sala em que o jogador da vez tem AGENTE_DUPLO e declara SABOTAGEM_DE_DADOS contra outro jogador. */
    private Room roomWithSabotagemDeclared(int playerCount) {
        Room room = startedRoom(playerCount);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.AGENTE_DUPLO, CardType.MAGNATA);
        actor.addCredits(SABOTAGEM_COST);
        Player target = otherThan(room, actor);
        giveHand(target, CardType.SICARIO, CardType.GUARDIA);
        resolver.resolve(room, actor, ActionType.SABOTAGEM_DE_DADOS, target);
        return room;
    }

    /** Declara e fecha a contestacao: o ator ja viu as maos e a sala espera a escolha. */
    private Room roomWaitingCardSwap(int playerCount) {
        Room room = roomWithSabotagemDeclared(playerCount);
        resolver.closeWindow(room);
        return room;
    }

    @Test
    void sabotagem_abreAJanelaDeContestacaoECobraTresSemRevelarNada() {
        // Given / When
        Room room = roomWithSabotagemDeclared(3);
        Player actor = room.getPendingAction().get().actor();

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertEquals(2, actor.getCredits());
        assertTrue(room.getHandsReveal().isEmpty());
    }

    @Test
    void sabotagem_semCreditosSuficientes_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Player target = otherThan(room, actor);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.SABOTAGEM_DE_DADOS, target));
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void sabotagem_semAlvo_lancaExcecaoSemCobrar() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        actor.addCredits(SABOTAGEM_COST);

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(room, actor, ActionType.SABOTAGEM_DE_DADOS, null));
        assertEquals(2 + SABOTAGEM_COST, actor.getCredits());
    }

    @Test
    void sabotagem_semContestacao_naoAbreBloqueioEAtorVeAsMaosDeTodosMenosAsDele() {
        // Given
        Room room = roomWithSabotagemDeclared(4);
        Player actor = room.getPendingAction().get().actor();

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.CARD_SWAP, room.getState());
        HandsReveal reveal = room.getHandsReveal().orElseThrow();
        assertSame(actor, reveal.viewer());
        assertEquals(3, reveal.hands().size());
        assertFalse(reveal.hands().containsKey(actor));
        for (Player player : room.getPlayers()) {
            if (player != actor) {
                assertEquals(player.getHiddenCards(), reveal.hands().get(player));
            }
        }
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void sabotagem_naoIncluiJogadoresEliminadosNasMaosReveladas() {
        // Given
        Room room = roomWithSabotagemDeclared(4);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Player dead = room.getPlayers().stream()
                .filter(player -> player != actor && player != target)
                .findFirst()
                .orElseThrow();
        eliminate(dead);

        // When
        resolver.closeWindow(room);

        // Then
        HandsReveal reveal = room.getHandsReveal().orElseThrow();
        assertFalse(reveal.hands().containsKey(dead));
        assertTrue(reveal.hands().containsKey(target));
    }

    @Test
    void chooseCardToSwap_trocaACartaEscolhidaDoAlvoPorOutraDoBaralho() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Card chosen = target.getHiddenCards().get(0);
        Card untouched = target.getHiddenCards().get(1);
        int deckBefore = room.getDeck().size();

        // When
        resolver.chooseCardToSwap(room, actor, chosen);

        // Then
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(target.getHiddenCards().contains(untouched));
        assertTrue(target.getRevealedCards().isEmpty());
        assertEquals(deckBefore, room.getDeck().size());
        assertTrue(room.getHandsReveal().isEmpty());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void chooseCardToSwap_naoFazOAlvoPerderVida() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.chooseCardToSwap(room, actor, target.getHiddenCards().get(0));

        // Then
        assertTrue(target.isAlive());
        assertEquals(2, target.getHiddenCards().size());
    }

    @Test
    void chooseCardToSwap_limpaAsMaosReveladasLogoDepoisDeUsar() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.chooseCardToSwap(room, actor, target.getHiddenCards().get(0));

        // Then: o dado mais sensivel nao fica parado na sala
        assertTrue(room.getHandsReveal().isEmpty());
    }

    @Test
    void chooseCardToSwap_porQuemNaoEOAtor_lancaExcecaoEMantemAFase() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player target = room.getPendingAction().get().target();
        Card chosen = target.getHiddenCards().get(0);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToSwap(room, target, chosen));
        assertEquals(GameState.CARD_SWAP, room.getState());
        assertTrue(room.getHandsReveal().isPresent());
    }

    @Test
    void chooseCardToSwap_comCartaForaDaMaoDoAlvo_lancaExcecaoSemAlterarOBaralho() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Card notInHand = cardMissingFrom(target);
        int deckBefore = room.getDeck().size();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.chooseCardToSwap(room, actor, notInHand));
        assertEquals(deckBefore, room.getDeck().size());
        assertEquals(GameState.CARD_SWAP, room.getState());
        assertTrue(room.getHandsReveal().isPresent());
    }

    @Test
    void chooseCardToSwap_comCartaDeOutroJogadorQueNaoEOAlvo_lancaExcecao() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Player third = room.getPlayers().stream()
                .filter(player -> player != actor && player != target)
                .findFirst()
                .orElseThrow();
        giveHand(third, CardType.HACKER, CardType.HACKER);
        giveHand(target, CardType.SICARIO, CardType.GUARDIA);

        // When / Then: o ator viu a mao do terceiro, mas so o alvo pode ser afetado
        assertThrows(IllegalArgumentException.class,
                () -> resolver.chooseCardToSwap(room, actor, new Card(CardType.HACKER)));
    }

    @Test
    void chooseCardToSwap_comCartaNula_lancaExcecao() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();

        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> resolver.chooseCardToSwap(room, actor, null));
    }

    @Test
    void chooseCardToSwap_foraDaFaseDeTroca_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Card card = otherThan(room, actor).getHiddenCards().get(0);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToSwap(room, actor, card));
    }

    @Test
    void chooseCardToSwap_semPedidoOuMaosReveladas_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        Card card = otherThan(room, actor).getHiddenCards().get(0);
        room.changeState(GameState.CARD_SWAP);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToSwap(room, actor, card));
    }

    @Test
    void chooseCardToSwap_chamadoDuasVezes_aSegundaLancaExcecao() {
        // Given
        Room room = roomWaitingCardSwap(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.chooseCardToSwap(room, actor, target.getHiddenCards().get(0));
        Card another = target.getHiddenCards().get(0);

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> resolver.chooseCardToSwap(room, actor, another));
    }

    @Test
    void sabotagem_naoPodeSerBloqueada() {
        // Given
        Room room = roomWithSabotagemDeclared(3);
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When / Then
        assertEquals(GameState.CARD_SWAP, room.getState());
        assertThrows(IllegalStateException.class,
                () -> resolver.block(room, target, CardType.MAGNATA));
    }

    @Test
    void sabotagem_alvoContestaEErraEMorre_naoRevelaMaosENaoTravaASala() {
        // Given
        Room room = roomWithSabotagemDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        target.loseCard(target.getHiddenCards().getFirst());

        // When
        resolver.challenge(room, target);

        // Then
        assertFalse(target.isAlive());
        assertTrue(room.getHandsReveal().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void sabotagem_alvoContestaEErraEFicaVivo_aAcaoSegueEOAtorAindaEscolhe() {
        // Given
        Room room = roomWithSabotagemDeclared(3);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then
        assertEquals(GameState.CARD_SWAP, room.getState());
        assertEquals(1, target.getHiddenCards().size());
        assertEquals(target.getHiddenCards(), room.getHandsReveal().get().hands().get(target));
        assertSame(actor, room.getCurrentPlayer());
    }

    @Test
    void sabotagem_atorBlefaEAlvoContesta_atorPerdeCartaECustoNaoVolta() {
        // Given
        Room room = startedRoom(3);
        Player actor = room.getCurrentPlayer();
        giveHand(actor, CardType.MAGNATA, CardType.MAGNATA);
        actor.addCredits(SABOTAGEM_COST);
        Player target = otherThan(room, actor);
        resolver.resolve(room, actor, ActionType.SABOTAGEM_DE_DADOS, target);

        // When
        resolver.challenge(room, target);
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then: sobrecarga pega no blefe perde os 3 creditos pagos e uma carta
        assertEquals(2, actor.getCredits());
        assertEquals(1, actor.getHiddenCards().size());
        assertTrue(room.getHandsReveal().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    // ---------- protocolo aegis (sobrecarga da guardia no bloqueio) ----------

    private static final int AEGIS_COST = 3;

    /** ELIMINAR na janela de bloqueio, com o alvo segurando as cartas pedidas e creditos para o Aegis. */
    private Room roomReadyForAegis(int playerCount, CardType targetHand) {
        Room room = roomEliminarInBlockWindow(playerCount, targetHand);
        Player target = room.getPendingAction().get().target();
        target.addCredits(AEGIS_COST - target.getCredits());
        return room;
    }

    @Test
    void blockWithAegis_cobraTresEGuardaUmBloqueioAegis() {
        // Given
        Room room = roomReadyForAegis(3, CardType.GUARDIA);
        Player target = room.getPendingAction().get().target();

        // When
        resolver.blockWithAegis(room, target);

        // Then
        assertEquals(GameState.CHALLENGE_WINDOW, room.getState());
        assertSame(target, room.getBlock().get().blocker());
        assertTrue(room.getBlock().get().aegis());
        assertEquals(new Card(CardType.GUARDIA), room.getBlock().get().claimed());
        assertEquals(0, target.getCredits());
    }

    @Test
    void blockWithAegis_semCreditosSuficientes_lancaExcecaoSemAlterarNada() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.GUARDIA);
        Player target = room.getPendingAction().get().target();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.blockWithAegis(room, target));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(2, target.getCredits());
    }

    @Test
    void blockWithAegis_emAcaoQueNaoEEliminar_lancaExcecao() {
        // Given
        Room room = roomWithExtorquirDeclared(3, 5);
        Player target = room.getPendingAction().get().target();
        resolver.closeWindow(room);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> resolver.blockWithAegis(room, target));
        assertEquals(GameState.BLOCK_WINDOW, room.getState());
        assertEquals(5, target.getCredits());
    }

    @Test
    void blockWithAegis_porQuemNaoEOAlvo_lancaExcecao() {
        // Given
        Room room = roomReadyForAegis(4, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        Player third = room.getPlayers().stream()
                .filter(player -> player != actor && player != target)
                .findFirst()
                .orElseThrow();
        third.addCredits(AEGIS_COST);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.blockWithAegis(room, third));
        assertTrue(room.getBlock().isEmpty());
    }

    @Test
    void blockWithAegis_foraDaJanelaDeBloqueio_lancaExcecao() {
        // Given
        Room room = startedRoom(3);
        Player blocker = otherThan(room, room.getCurrentPlayer());
        blocker.addCredits(AEGIS_COST);

        // When / Then
        assertThrows(IllegalStateException.class, () -> resolver.blockWithAegis(room, blocker));
    }

    @Test
    void aegis_semContestacao_atacanteEscolheUmaCartaParaPerder() {
        // Given
        Room room = roomReadyForAegis(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.blockWithAegis(room, target);

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(GameState.CARD_SELECTION, room.getState());
        assertSame(actor, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN, room.getCardLoss().get().outcome());

        // When
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertEquals(1, actor.getHiddenCards().size());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(room.getBlock().isEmpty());
        assertTrue(room.getPendingAction().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void aegis_semContestacaoComAtacanteDeCartaUnica_eliminaOAtacante() {
        // Given
        Room room = roomReadyForAegis(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        actor.loseCard(actor.getHiddenCards().get(1));
        resolver.blockWithAegis(room, target);

        // When
        resolver.closeWindow(room);

        // Then
        assertFalse(actor.isAlive());
        assertTrue(target.isAlive());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void aegis_contestadoEGuardiaVerdadeira_atacantePerdeAsDuasCartas() {
        // Given
        Room room = roomReadyForAegis(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.blockWithAegis(room, target);

        // When: o ator contesta, erra e perde uma carta; o Aegis tira a outra
        resolver.challenge(room, actor);
        assertSame(actor, room.getCardLoss().get().loser());
        assertEquals(CardLoss.Outcome.END_TURN_THEN_AEGIS, room.getCardLoss().get().outcome());
        resolver.chooseCardToLose(room, actor, actor.getHiddenCards().get(0));

        // Then
        assertFalse(actor.isAlive());
        assertEquals(2, target.getHiddenCards().size());
        assertTrue(room.getBlock().isEmpty());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void aegis_contestadoComAtacanteDeCartaUnica_morreNaContestacaoSemTravarASala() {
        // Given
        Room room = roomReadyForAegis(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        actor.loseCard(actor.getHiddenCards().get(1));
        resolver.blockWithAegis(room, target);

        // When
        resolver.challenge(room, actor);

        // Then
        assertFalse(actor.isAlive());
        assertTrue(room.getCardLoss().isEmpty());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
    }

    @Test
    void aegis_guardiaBlefouEFoiContestada_eliminarSegueECustoFicaPerdido() {
        // Given
        Room room = roomReadyForAegis(3, CardType.HACKER);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.blockWithAegis(room, target);

        // When: o alvo perde uma carta pelo blefe e o ELIMINAR tira a outra
        resolver.challenge(room, actor);
        resolver.chooseCardToLose(room, target, target.getHiddenCards().get(0));

        // Then: o Aegis nao pune o atacante
        assertFalse(target.isAlive());
        assertEquals(2, actor.getHiddenCards().size());
        assertEquals(0, target.getCredits());
        assertTrue(room.getBlock().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
        assertNotCurrent(room, actor);
    }

    @Test
    void bloqueioComumDaGuardia_naoPuneOAtacante() {
        // Given
        Room room = roomEliminarInBlockWindow(3, CardType.GUARDIA);
        Player actor = room.getPendingAction().get().actor();
        Player target = room.getPendingAction().get().target();
        resolver.block(room, target, CardType.GUARDIA);
        assertFalse(room.getBlock().get().aegis());

        // When
        resolver.closeWindow(room);

        // Then
        assertEquals(2, actor.getHiddenCards().size());
        assertTrue(room.getCardLoss().isEmpty());
        assertEquals(GameState.TURN_START, room.getState());
    }

    // ---------- auxiliares ----------

    private Room startedRoom(int playerCount) {
        Room room = new Room("r" + System.nanoTime());
        for (int i = 0; i < playerCount; i++) {
            room.addPlayer(Player.human("p" + i, "Jogador" + i, 2), MAX_PLAYERS);
        }
        room.startGame(MIN_PLAYERS);
        return room;
    }

    private Player otherThan(Room room, Player player) {
        return room.getPlayers().stream()
                .filter(candidate -> candidate != player)
                .findFirst()
                .orElseThrow();
    }

    /**
     * Confere que a vez passou exatamente para o proximo jogador vivo depois de {@code player},
     * na ordem da sala. Um avanco de turno duplicado faz este assert falhar.
     */
    private void assertNotCurrent(Room room, Player player) {
        List<Player> order = room.getPlayers();
        int index = order.indexOf(player);
        Player expected = null;
        for (int step = 1; step <= order.size(); step++) {
            Player candidate = order.get((index + step) % order.size());
            if (candidate.isAlive()) {
                expected = candidate;
                break;
            }
        }
        assertSame(expected, room.getCurrentPlayer(),
                "A vez deveria ter passado para o proximo jogador vivo");
    }

    private void eliminate(Player player) {
        for (Card card : player.getHiddenCards()) {
            player.loseCard(card);
        }
    }

    /**
     * Define a mao oculta do jogador com exatamente as duas cartas pedidas.
     * Troca carta a carta, sem alterar o baralho, o que basta para o teste
     * porque so a mao do jogador e consultada.
     */
    private void giveHand(Player player, CardType first, CardType second) {
        List<Card> current = player.getHiddenCards();
        player.replaceCard(current.get(0), new Card(first));
        player.replaceCard(current.get(1), new Card(second));
    }

    private Card cardMissingFrom(Player player) {
        for (CardType type : CardType.values()) {
            Card candidate = new Card(type);
            if (!player.getHiddenCards().contains(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Todas as classes estao na mao do jogador");
    }
}
