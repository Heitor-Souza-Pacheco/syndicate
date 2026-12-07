package com.example.syndicate.engine;

import com.example.syndicate.domain.enums.ActionType;
import com.example.syndicate.domain.enums.GameState;
import com.example.syndicate.domain.model.Card;
import com.example.syndicate.domain.model.PendingAction;
import com.example.syndicate.domain.model.Player;
import com.example.syndicate.domain.model.Room;

public class ActionResolver {

    private static final int RENDA_GAIN = 1;
    private static final int AJUDA_EXTERNA_GAIN = 2;

    private final ActionRules rules;

    public ActionResolver(ActionRules rules) {
        this.rules = rules;
    }

    public void resolve(Room room, Player actor, ActionType action, Player target){

        if(room.getState() != GameState.TURN_START){
            throw new IllegalStateException("A sala nao esta na fase de comeco de turno");
        }

        if (!action.requiresTarget() && target != null) {
            throw new IllegalArgumentException("A acao nao aceita alvo");
        }

        if (actor != room.getCurrentPlayer()) {
            throw new IllegalStateException("O dono da acao nao e o jogador atual");
        }

        rules.validateAction(actor, action);

        switch (action){

            case RENDA -> {
                actor.addCredits(RENDA_GAIN);
                room.advanceTurn();
            }

            case AJUDA_EXTERNA -> {
                actor.addCredits(AJUDA_EXTERNA_GAIN);
                room.advanceTurn();
            }

            case GOLPE_DE_ESTADO -> {resolveCoup(room, actor, target);}

            default -> throw new UnsupportedOperationException("Acao ainda nao suportada pelo resolver: " + action);
        }
    }

    private void resolveCoup(Room room, Player actor, Player target){

        if (target == null || !room.getPlayers().contains(target) || !target.isAlive()) {
            throw new IllegalArgumentException("O golpe precisa ter um alvo vivo");
        }

        PendingAction pendingAction = new PendingAction(actor, ActionType.GOLPE_DE_ESTADO, target);
        actor.removeCredits(rules.costOf(ActionType.GOLPE_DE_ESTADO));

        if(target.isShielded()){
            target.consumeShield();
            room.advanceTurn();
            return;
        }

        if(target.getHiddenCards().size() == 1){
            target.loseCard(target.getHiddenCards().getFirst());
            room.advanceTurn();
            return;
        }

        room.setPendingAction(pendingAction);
        room.changeState(GameState.CARD_SELECTION);
    }

    public void chooseCardToLose(Room room, Player chooser, Card card) {

        if (room.getState() != GameState.CARD_SELECTION) {
            throw new IllegalStateException("A sala nao esta na fase de selecao de carta");
        }

        PendingAction pending = room.getPendingAction()
                .orElseThrow(() -> new IllegalStateException("Nao temos uma acao pendente na sala"));

        if (chooser != pending.target()) {
            throw new IllegalStateException("O jogador escolhido nao e o alvo da acao pendente");
        }

        chooser.loseCard(card);
        room.clearPendingAction();
        room.advanceTurn();
    }
}


