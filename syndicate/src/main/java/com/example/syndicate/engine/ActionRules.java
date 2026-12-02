package com.example.syndicate.engine;

import com.example.syndicate.config.GameProperties;
import com.example.syndicate.domain.enums.ActionType;
import com.example.syndicate.domain.model.Player;

import static com.example.syndicate.domain.enums.ActionType.GOLPE_DE_ESTADO;

public class ActionRules {

    private final GameProperties properties;

    public ActionRules(GameProperties properties){
        this.properties = properties;
    }

    public int costOf(ActionType action){

        if(action == GOLPE_DE_ESTADO){
            return properties.coupCost();
        }
        return action.getCost();
    }

    public boolean canAfford(Player player, ActionType action){
        return player.getCredits() >= costOf(action);
    }

    public boolean mustCoup(Player player){
        return player.getCredits() >= properties.maxCredits();
    }

    public void validateAction(Player player, ActionType action) {
        if (mustCoup(player)) {
            if (action != GOLPE_DE_ESTADO) {
                throw new IllegalArgumentException("A acao deve ser golpe de estado");
            }
            return;
        }
        if (!canAfford(player, action)) {
            throw new IllegalArgumentException("O jogador nao pode bancar a acao");
        }
    }

}
