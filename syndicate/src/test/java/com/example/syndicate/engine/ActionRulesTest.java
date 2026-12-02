package com.example.syndicate.engine;

import com.example.syndicate.config.GameProperties;
import com.example.syndicate.domain.enums.ActionType;
import com.example.syndicate.domain.model.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ActionRulesTest {

    GameProperties props = new GameProperties(2, 6, 2, 10, 7, 7, 7, 1500, 3800);
    ActionRules rules = new ActionRules(props);

    @Test
    void costOf_golpeDeEstado_usaValorDasProperties() {

        int cost = rules.costOf(ActionType.GOLPE_DE_ESTADO);
        assertEquals(7, cost);
    }

    @Test
    void costOf_atqueOrbital_usaValorDasProperties(){

        int cost = rules.costOf(ActionType.ATAQUE_ORBITAL);
        assertEquals(6, cost);
    }

    @Test
    void canAfford_comCreditosInsuficientes_retornaFalse(){

        Player player = playerWithCredits(2);
        assertFalse(rules.canAfford(player, ActionType.ELIMINAR));
    }

    @Test
    void canAfford_comCreditosSuficientes_retornaTrue(){

        Player player = playerWithCredits(3);
        assertTrue(rules.canAfford(player, ActionType.ELIMINAR));
    }

    @Test
    void mustCoup_9_usaValorDasProperties(){

        Player player = playerWithCredits(9);
        assertFalse(rules.mustCoup(player));
    }

    @Test
    void mustCoup_10_usaValorDasProperties(){

        Player player = playerWithCredits(10);
        assertTrue(rules.mustCoup(player));
    }

    @Test
    void mustCoup_12_usaValorDasProperties(){

        Player player = playerWithCredits(12);
        assertTrue(rules.mustCoup(player));
    }

    @Test
    void validateAction_renda_comDezCreditos_lancaExcecao() {
        Player player = playerWithCredits(10);
        assertThrows(IllegalArgumentException.class,
                () -> rules.validateAction(player, ActionType.RENDA));
    }

    @Test
    void validateAction_eliminar_semCreditos_lancaExcecao() {
        Player player = playerWithCredits(2);
        assertThrows(IllegalArgumentException.class,
                () -> rules.validateAction(player, ActionType.ELIMINAR));
    }

    @Test
    void validateAction_golpe_comDezCreditos_naoLanca() {
        Player player = playerWithCredits(10);
        assertDoesNotThrow(() -> rules.validateAction(player, ActionType.GOLPE_DE_ESTADO));
    }


    private Player playerWithCredits(int credits) {
        return Player.human("p1", "Ana", credits);
    }


}
