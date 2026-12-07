package com.example.syndicate.domain.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

public class ActionTypeTest {

    @Test
    void acoesBasicas_naoReivindicamCartaENaoSaoContestaveis() {
        for (ActionType action : new ActionType[]{
                ActionType.RENDA, ActionType.AJUDA_EXTERNA, ActionType.GOLPE_DE_ESTADO}) {
            assertFalse(action.claimsCard(), action.toString());
            assertFalse(action.isChallengeable(), action.toString());
            assertFalse(action.isOverclock(), action.toString());
        }
    }

    @Test
    void acoesDeCarta_reivindicamCartaESaoContestaveis() {
        for (ActionType action : new ActionType[]{
                ActionType.TAXAR, ActionType.ELIMINAR, ActionType.INFILTRAR,
                ActionType.EXTORQUIR, ActionType.ESPIONAR}) {
            assertTrue(action.claimsCard(), action.toString());
            assertTrue(action.isChallengeable(), action.toString());
            assertFalse(action.isOverclock(), action.toString());
        }
    }

    @Test
    void sobrecargas_saoSempreContestaveis() {
        for (ActionType action : ActionType.values()) {
            if (action.isOverclock()) {
                assertTrue(action.isChallengeable(), action.toString());
            }
        }
    }

    @Test
    void requiredCard_devolveACartaReivindicada() {
        assertEquals(CardType.SICARIO, ActionType.ELIMINAR.requiredCard());
        assertEquals(CardType.SICARIO, ActionType.ATAQUE_ORBITAL.requiredCard());
        assertEquals(CardType.MAGNATA, ActionType.TAXAR.requiredCard());
        assertEquals(CardType.HACKER, ActionType.VAZAMENTO_PUBLICO.requiredCard());
    }

    @Test
    void requiredCard_emAcaoBasica_lancaExcecao() {
        assertThrows(IllegalStateException.class, ActionType.RENDA::requiredCard);
    }

    @Test
    void custos_batemComODesignDoJogo() {
        assertEquals(3, ActionType.ELIMINAR.getCost());
        assertEquals(1, ActionType.ESPIONAR.getCost());
        assertEquals(2, ActionType.MONOPOLIO.getCost());
        assertEquals(6, ActionType.ATAQUE_ORBITAL.getCost());
        assertEquals(3, ActionType.SABOTAGEM_DE_DADOS.getCost());
        assertEquals(2, ActionType.DRENAGEM_TOTAL.getCost());
        assertEquals(3, ActionType.VAZAMENTO_PUBLICO.getCost());
    }

    @Test
    void alvo_soEExigidoQuandoAAcaoAfetaOutroJogador() {
        assertTrue(ActionType.GOLPE_DE_ESTADO.requiresTarget());
        assertTrue(ActionType.ELIMINAR.requiresTarget());
        assertFalse(ActionType.RENDA.requiresTarget());
        assertFalse(ActionType.TAXAR.requiresTarget());
        assertFalse(ActionType.MONOPOLIO.requiresTarget());
    }
}
