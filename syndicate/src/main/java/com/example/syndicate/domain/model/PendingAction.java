package com.example.syndicate.domain.model;

import com.example.syndicate.domain.enums.ActionType;

public record PendingAction(Player actor, ActionType action, Player target) {

    public PendingAction{

        if(actor == null || action == null){
            throw new IllegalArgumentException("Ator e acao sao obrigatorios");
        }

        if(action.requiresTarget() && target == null){
            throw new IllegalArgumentException("A acao exige um alvo");
        }

        if(!action.requiresTarget() && target != null){
            throw new IllegalArgumentException("A acao nao aceita um alvo");
        }

        if(target == actor){
            throw new IllegalArgumentException("O alvo nao pode ser o proprio ator");
        }
    }
}
