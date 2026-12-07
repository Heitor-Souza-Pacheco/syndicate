package com.example.syndicate.domain.enums;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CardTypeTest {

    private static final Map<CardType, Set<ActionType>> EXPECTED_BLOCKS = Map.of(
            CardType.MAGNATA, Set.of(ActionType.AJUDA_EXTERNA),
            CardType.GUARDIA, Set.of(ActionType.ELIMINAR),
            CardType.AGENTE_DUPLO, Set.of(ActionType.EXTORQUIR),
            CardType.MERCENARIO, Set.of(ActionType.EXTORQUIR),
            CardType.HACKER, Set.of(ActionType.ESPIONAR),
            CardType.SICARIO, Set.of()
    );

    @Test
    void canBlock_bloqueiaApenasAsAcoesPrevistasParaCadaCarta() {
        for (CardType card : CardType.values()) {
            for (ActionType action : ActionType.values()) {
                boolean expected = EXPECTED_BLOCKS.get(card).contains(action);
                assertEquals(expected, card.canBlock(action),
                        card + " bloqueando " + action);
            }
        }
    }

    @Test
    void canBlock_nenhumaSobrecargaPodeSerBloqueada() {
        for (CardType card : CardType.values()) {
            for (ActionType action : ActionType.values()) {
                if (action.isOverclock()) {
                    assertFalse(card.canBlock(action), card + " bloqueando " + action);
                }
            }
        }
    }

    @Test
    void canBlock_golpeDeEstadoNaoPodeSerBloqueadoPorCarta() {
        for (CardType card : CardType.values()) {
            assertFalse(card.canBlock(ActionType.GOLPE_DE_ESTADO), card.toString());
        }
    }

    @Test
    void canBlock_hackerBloqueiaOutroHacker() {
        assertTrue(CardType.HACKER.canBlock(ActionType.ESPIONAR));
    }
}
