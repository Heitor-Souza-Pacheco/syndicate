package com.example.syndicate.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.example.syndicate.domain.enums.ActionType;

public class PendingActionTest {

    private final Player actor = Player.human("p1", "Ana", 2);
    private final Player target = Player.human("p2", "Bruno", 2);

    @Test
    void new_comAcaoQueExigeAlvoEAlvoValido_criaOPedido() {
        // When
        PendingAction pending = new PendingAction(actor, ActionType.GOLPE_DE_ESTADO, target);

        // Then
        assertSame(actor, pending.actor());
        assertEquals(ActionType.GOLPE_DE_ESTADO, pending.action());
        assertSame(target, pending.target());
    }

    @Test
    void new_comAcaoSemAlvoESemAlvoInformado_criaOPedido() {
        // When / Then
        assertDoesNotThrow(() -> new PendingAction(actor, ActionType.TAXAR, null));
    }

    @Test
    void new_comAtorNulo_lancaExcecao() {
        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new PendingAction(null, ActionType.GOLPE_DE_ESTADO, target));
    }

    @Test
    void new_comAcaoNula_lancaExcecao() {
        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new PendingAction(actor, null, target));
    }

    @Test
    void new_comAcaoQueExigeAlvoESemAlvo_lancaExcecao() {
        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new PendingAction(actor, ActionType.ELIMINAR, null));
    }

    @Test
    void new_comAcaoQueNaoAceitaAlvoEComAlvo_lancaExcecao() {
        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new PendingAction(actor, ActionType.TAXAR, target));
    }

    @Test
    void new_comAlvoIgualAoAtor_lancaExcecao() {
        // When / Then
        assertThrows(IllegalArgumentException.class,
                () -> new PendingAction(actor, ActionType.GOLPE_DE_ESTADO, actor));
    }

    @Test
    void new_comAcaoSemCartaEAlvoDispensado_criaOPedido() {
        // When / Then
        assertDoesNotThrow(() -> new PendingAction(actor, ActionType.AJUDA_EXTERNA, null));
    }
}
