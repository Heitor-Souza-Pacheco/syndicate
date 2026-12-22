package com.example.syndicate.engine;

import com.example.syndicate.domain.enums.ActionType;
import com.example.syndicate.domain.enums.CardType;
import com.example.syndicate.domain.enums.GameState;
import com.example.syndicate.domain.model.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public class ActionResolver {

    private static final int RENDA_GAIN = 1;
    private static final int AJUDA_EXTERNA_GAIN = 2;
    private static final int TAXAR_GAIN = 3;
    private static final int EXTORQUIR_AMOUNT = 2;
    private static final int MONOPOLIO_GAIN = 4;
    private static final int AEGIS_COST = 3;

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

            case AJUDA_EXTERNA -> openBlockWindow(room, actor, action);

            case GOLPE_DE_ESTADO -> {resolveCoup(room, actor, target);}

            case TAXAR -> openChallengeWindow(room, actor, action, target);

            case ELIMINAR -> openChallengeWindow(room, actor, action, target);

            case EXTORQUIR -> openChallengeWindow(room, actor, action, target);

            case ESPIONAR -> openChallengeWindow(room, actor, action, target);

            case INFILTRAR -> openChallengeWindow(room, actor, action, target);

            case MONOPOLIO -> openChallengeWindow(room, actor, action, target);

            case ATAQUE_ORBITAL -> openChallengeWindow(room, actor, action, target);

            case DRENAGEM_TOTAL -> openChallengeWindow(room, actor, action, target);

            case VAZAMENTO_PUBLICO -> openChallengeWindow(room, actor, action, target);

            case SABOTAGEM_DE_DADOS -> openChallengeWindow(room, actor, action, target);

            default -> throw new UnsupportedOperationException("Acao ainda nao suportada pelo resolver: " + action);
        }
    }

    private void resolveCoup(Room room, Player actor, Player target) {

        if (target == null || target == actor
                || !room.getPlayers().contains(target) || !target.isAlive()) {
            throw new IllegalArgumentException("O golpe precisa ter um alvo vivo");
        }

        actor.removeCredits(rules.costOf(ActionType.GOLPE_DE_ESTADO));

        if (target.isShielded()) {
            target.consumeShield();
            room.advanceTurn();
            return;
        }

        startCardLoss(room, target, CardLoss.Outcome.END_TURN);
    }


    public void chooseCardToLose(Room room, Player chooser, Card card) {

        if (room.getState() != GameState.CARD_SELECTION) {
            throw new IllegalStateException("A sala nao esta na fase de selecao de carta");
        }

        CardLoss loss = room.getCardLoss()
                .orElseThrow(() -> new IllegalStateException("Nao ha perda de carta pendente"));
        if (chooser != loss.loser()) { throw new IllegalStateException("O jogador nao pode se escolher"); }
        chooser.loseCard(card);
        room.clearCardLoss();
        finishCardLoss(room, loss.outcome());

    }

    private void openChallengeWindow(Room room, Player actor, ActionType action, Player target) {
        PendingAction pending = new PendingAction(actor, action, target);
        actor.removeCredits(rules.costOf(action));
        room.setPendingAction(pending);
        room.changeState(GameState.CHALLENGE_WINDOW);
    }

    public void closeWindow(Room room) {
        if (room.getState() == GameState.BLOCK_WINDOW) {
            closeBlockWindow(room);
        } else {
            closeChallengeWindow(room);
        }
    }

    public void closeChallengeWindow(Room room){

        if(room.getState() != GameState.CHALLENGE_WINDOW){
            throw new IllegalStateException("O jogo nao esta na janela de contestacao");
        }

        PendingAction pending = room.getPendingAction()
                .orElseThrow(() -> new IllegalStateException("Nao existe nenhuma acao pendente no momento"));

        Optional<Block> block = room.getBlock();
        if (block.isPresent()) {
            endBlockedAction(room, block.get(), pending);   // ninguem contestou o bloqueio, ele vale
        } else {
            proceedAfterChallenge(room, pending);            // ninguem contestou a acao, ela segue
        }
    }

    public void closeBlockWindow(Room room){

        if (room.getState() != GameState.BLOCK_WINDOW) {
            throw new IllegalStateException("O jogo nao esta na janela de bloqueio");
        }

        PendingAction pending = room.getPendingAction()
                .orElseThrow(() -> new IllegalStateException("Nao existe nenhuma acao pendente no momento"));

        applyEffect(room, pending);
    }

    public void challenge(Room room, Player challenger) {
        if (room.getState() != GameState.CHALLENGE_WINDOW) {
            throw new IllegalStateException("O jogo nao esta na fase de contestacao");
        }

        PendingAction pending = room.getPendingAction()
                .orElseThrow(() -> new IllegalStateException("O jogo nao possui nenhuma acao pendente"));

        if (room.getBlock().isPresent()) {
            challengeBlock(room, pending, challenger);
        } else {
            challengeAction(room, pending, challenger);
        }
    }

    private void challengeAction(Room room, PendingAction pending, Player challenger) {
        validateChallenger(room, pending, challenger);

        Card claimed = new Card(pending.action().requiredCard());
        boolean actorHasCard = pending.actor().getHiddenCards().contains(claimed);

        if (actorHasCard) {
            resolveFailedChallenge(room, pending, challenger, claimed);
        } else {
            resolveSuccessfulChallenge(room, pending);
        }
    }

    private void challengeBlock(Room room, PendingAction pending, Player challenger) {

        Block block = room.getBlock().orElseThrow();
        validateBlockChallenge(room, pending, block, challenger);
        
        Card claimed = block.claimed();
        boolean blockerHasCard = block.blocker().getHiddenCards().contains(claimed);

        if (blockerHasCard) {
            resolveFailedBlockChallenge(room, block, challenger, claimed);
        } else {
            resolveSuccessfulBlockChallenge(room, block);
        }
    }

    /**
     * O bloqueador tinha a carta: o contestador perde uma carta e o bloqueio vale,
     * entao a acao e cancelada (o custo pago nao e devolvido).
     */
    private void resolveFailedBlockChallenge(Room room, Block block, Player challenger, Card claimed) {
        room.getDeck().returnCards(List.of(claimed));
        block.blocker().replaceCard(claimed, room.getDeck().draw());

        CardLoss.Outcome outcome = block.aegis()
                ? CardLoss.Outcome.END_TURN_THEN_AEGIS
                : CardLoss.Outcome.END_TURN;
        startCardLoss(room, challenger, outcome);
    }

    /**
     * O bloqueador blefou: ele perde uma carta e o bloqueio cai, entao a acao segue.
     */
    private void resolveSuccessfulBlockChallenge(Room room, Block block) {
        startCardLoss(room, block.blocker(), CardLoss.Outcome.APPLY_ACTION);
    }

    private void validateBlockChallenge(Room room, PendingAction pending, Block block, Player challenger) {

        if (challenger == null || !room.getPlayers().contains(challenger) || !challenger.isAlive()) {
            throw new IllegalArgumentException("O contestador precisa ser um jogador vivo da sala");
        }

        if (challenger == block.blocker()) {
            throw new IllegalArgumentException("O bloqueador nao pode contestar o proprio bloqueio");
        }

        if (pending.action().requiresTarget() && challenger != pending.actor()) {
            throw new IllegalStateException("Apenas o ator pode contestar este bloqueio");
        }
    }

    public void block(Room room, Player player, CardType cardType){

        if(room.getState() != GameState.BLOCK_WINDOW){
            throw new IllegalStateException("O estado do jogo nao permite bloqueios");
        }

        PendingAction pendingAction = room.getPendingAction().orElseThrow(() -> new IllegalStateException("Nao encontramos uma acao pendente"));

        validateBlock(room, player, pendingAction);

        if(!cardType.canBlock(pendingAction.action())){
            throw new IllegalArgumentException("A carta nao pode bloquear esta acao");
        }

        room.setBlock(new Block(player, new Card(cardType)));
        room.changeState(GameState.CHALLENGE_WINDOW);
    }

    private void validateBlock(Room room, Player blocker, PendingAction pending) {

        if (blocker == null || !room.getPlayers().contains(blocker) || !blocker.isAlive()) {
            throw new IllegalArgumentException("O bloqueador precisa ser um jogador vivo da sala");
        }

        if (blocker == pending.actor()) {
            throw new IllegalArgumentException("O ator nao pode bloquear a propria acao");
        }

        if (pending.action().requiresTarget() && blocker != pending.target()) {
            throw new IllegalStateException("Apenas o alvo pode bloquear esta acao");
        }
    }

    private void validateChallenger(Room room, PendingAction pending, Player challenger) {
        if (challenger == null || !room.getPlayers().contains(challenger) || !challenger.isAlive()) {
            throw new IllegalArgumentException("O contestador precisa ser um jogador vivo da sala");
        }
        if (challenger == pending.actor()) {
            throw new IllegalArgumentException("O ator nao pode contestar a propria acao");
        }
        if (pending.action().requiresTarget() && challenger != pending.target()) {
            throw new IllegalStateException("Apenas o alvo pode contestar esta acao");
        }
    }

    private void startCardLoss(Room room, Player loser, CardLoss.Outcome outcome) {
        if (loser.getHiddenCards().size() == 1) {
            loser.loseCard(loser.getHiddenCards().getFirst());
            finishCardLoss(room, outcome);
            return;
        }
        room.setCardLoss(new CardLoss(loser, outcome));
        room.changeState(GameState.CARD_SELECTION);
    }

    private void finishCardLoss(Room room, CardLoss.Outcome outcome) {
        PendingAction pending = room.getPendingAction().orElse(null);
        switch(outcome){
            case END_TURN -> endAction(room);
            case APPLY_ACTION -> applyEffect(room, pending);
            case PROCEED_TO_BLOCK -> proceedAfterChallenge(room, pending);
            case END_TURN_THEN_AEGIS -> {
                Player attacker = pending.actor();
                if (attacker.isAlive()) {
                    startCardLoss(room, attacker, CardLoss.Outcome.END_TURN);
                } else {
                    endAction(room);
                }
            }
        }

    }

    private void applyEffect(Room room, PendingAction pending) {
        switch (pending.action()) {
            case TAXAR -> {
                pending.actor().addCredits(TAXAR_GAIN);
                endAction(room);
            }
            case AJUDA_EXTERNA -> {
                pending.actor().addCredits(AJUDA_EXTERNA_GAIN);
                endAction(room);
            }
            case ELIMINAR, ATAQUE_ORBITAL -> {
                if(!pending.target().isAlive()){
                    endAction(room);
                    return;
                }
                startCardLoss(room, pending.target(), CardLoss.Outcome.END_TURN);
            }
            case EXTORQUIR -> applyExtorquir(room, pending);

            case ESPIONAR -> applyEspionar(room, pending);

            case INFILTRAR -> applyInfiltrar(room, pending);

            case MONOPOLIO -> applyMonopolio(room, pending);

            case DRENAGEM_TOTAL -> applyDrenagemTotal(room, pending);

            case VAZAMENTO_PUBLICO -> applyVazamentoPublico(room, pending);

            case SABOTAGEM_DE_DADOS -> applySabotagemDeDados(room, pending);

            default -> throw new UnsupportedOperationException("Efeito ainda nao suportado: " + pending.action());
        }
    }

    private void resolveFailedChallenge(Room room, PendingAction pending, Player challenger, Card claimed) {
        room.getDeck().returnCards(List.of(claimed));
        pending.actor().replaceCard(claimed, room.getDeck().draw());
        startCardLoss(room, challenger, CardLoss.Outcome.PROCEED_TO_BLOCK);
    }

    private void resolveSuccessfulChallenge(Room room, PendingAction pending) {
        ActionType action = pending.action();
        if (!action.isOverclock()) {
            pending.actor().addCredits(rules.costOf(action));
        }
        startCardLoss(room, pending.actor(), CardLoss.Outcome.END_TURN);
    }

    private void openBlockWindow(Room room, Player actor, ActionType action){
        PendingAction pending = new PendingAction(actor, action, null);
        actor.removeCredits(rules.costOf(action));
        room.setPendingAction(pending);
        room.changeState(GameState.BLOCK_WINDOW);
    }

    private void endAction(Room room){
        room.clearPendingAction();
        room.clearBlock();
        room.advanceTurn();
    }

    private void proceedAfterChallenge(Room room, PendingAction pending) {
        if (pending.action().isBlockable() && canStillBeBlocked(pending)) {
            room.changeState(GameState.BLOCK_WINDOW);
        } else {
            applyEffect(room, pending);
        }
    }

    private boolean canStillBeBlocked(PendingAction pending) {
        // ação com alvo: só o alvo bloqueia, e ele precisa estar vivo
        return !pending.action().requiresTarget() || pending.target().isAlive();
    }

    private void applyExtorquir(Room room, PendingAction pending) {
        Player target = pending.target();
        if (target.isAlive()) {
            int stolen = Math.min(EXTORQUIR_AMOUNT, target.getCredits());
            target.removeCredits(stolen);
            pending.actor().addCredits(stolen);
        }
        endAction(room);
    }

    private void applyEspionar(Room room, PendingAction pending) {
        Player target = pending.target();
        if (target.isAlive()) {
            List<Card> hidden = target.getHiddenCards();
            Card seen = hidden.get(ThreadLocalRandom.current().nextInt(hidden.size()));
            room.setPrivateReveal(new PrivateReveal(pending.actor(), target, seen));
        }
        endAction(room);
    }

    private void applyInfiltrar(Room room, PendingAction pending){

        Player actor = pending.actor();
        int keep = actor.getHiddenCards().size();
        actor.receiveCards(room.getDeck().draw(2));
        room.setCardExchange(new CardExchange(actor, keep));
        room.changeState(GameState.CARD_EXCHANGE);
    }

    public void chooseCardToKeep(Room room, Player chooser, List<Card> keep){

        if(keep == null){
            throw new IllegalArgumentException("A cartas mantidas nao podem ser nulas");
        }

        if(room.getState() != GameState.CARD_EXCHANGE){
            throw new IllegalStateException("O estado da sala nao permite troca");
        }

        CardExchange exchange = room.getCardExchange().orElseThrow(() -> new IllegalStateException("Nao existe uma troca pendente"));

        if(chooser != exchange.player()){
            throw new IllegalStateException("O chooser nao e o mesmo jogador da troca");
        }

        if(keep.size() != exchange.keep()){
            throw new IllegalArgumentException("O tamanho das cartas a serem mantidas precisam ser o mesmo tamanho das trocas");
        }

        List<Card> remaining = new ArrayList<>(chooser.getHiddenCards());
        for (Card card : keep) {
            if (!remaining.remove(card)) {
                throw new IllegalArgumentException("A carta nao esta na mao do jogador");
            }
        }

        for (Card discarded : remaining) {
            chooser.giveBack(discarded);
        }
        room.getDeck().returnCards(remaining);
        room.clearCardExchange();
        endAction(room);
    }

    public void decideForcedReveal(Room room, Player decider, boolean force) {

        if (room.getState() != GameState.REVEAL_DECISION) {
            throw new IllegalStateException("O estado da sala nao permite a acao");
        }

        PendingAction pending = room.getPendingAction()
                .orElseThrow(() -> new IllegalStateException("Nao existe uma acao pendente"));
        PrivateReveal reveal = room.getPrivateReveal()
                .orElseThrow(() -> new IllegalStateException("Nao existe uma carta revelada"));

        if (decider != pending.actor()) {
            throw new IllegalStateException("Apenas o autor da acao decide");
        }

        if (!force) {
            room.clearPrivateReveal();
            endAction(room);
            return;
        }

        Player owner = reveal.owner();
        Card seen = reveal.card();

        if (!owner.isAlive() || !owner.getHiddenCards().contains(seen)) {
            throw new IllegalStateException("A carta revelada nao esta mais na mao do alvo");
        }

        room.setPublicReveal(new PublicReveal(owner, seen));
        room.getDeck().returnCards(List.of(seen));
        owner.replaceCard(seen, room.getDeck().draw());
        room.clearPrivateReveal();
        endAction(room);
    }

    public void chooseCardToSwap(Room room, Player chooser, Card card) {

        if (room.getState() != GameState.CARD_SWAP) {
            throw new IllegalStateException("O estado da sala nao permite a acao");
        }

        PendingAction pending = room.getPendingAction()
                .orElseThrow(() -> new IllegalStateException("Nao existe uma acao pendente"));
        room.getHandsReveal()
                .orElseThrow(() -> new IllegalStateException("Nao existem maos reveladas"));

        if (chooser != pending.actor()) {
            throw new IllegalStateException("Apenas o autor da acao escolhe a carta");
        }

        Player target = pending.target();
        if (!target.isAlive()) {
            throw new IllegalStateException("O alvo nao esta mais vivo");
        }
        if (card == null || !target.getHiddenCards().contains(card)) {
            throw new IllegalArgumentException("A carta nao esta na mao do alvo");
        }

        room.getDeck().returnCards(List.of(card));
        target.replaceCard(card, room.getDeck().draw());
        room.clearHandsReveal();
        endAction(room);
    }

    private void applyMonopolio(Room room, PendingAction pendingAction){

        Player actor = pendingAction.actor();

        if(!actor.isAlive()){
            endAction(room);
            return;
        }

        actor.addCredits(MONOPOLIO_GAIN);

        for (Player opponent : room.getAlivePlayers()){
            if(opponent != actor && opponent.getCredits() > 0){
                opponent.removeCredits(1);
                actor.addCredits(1);
            }
        }

        endAction(room);
    }

    private void applyDrenagemTotal(Room room, PendingAction pending) {
        Player target = pending.target();
        if (target.isAlive()) {
            int stolen = target.getCredits() / 2;
            target.removeCredits(stolen);
            pending.actor().addCredits(stolen);
        }
        endAction(room);
    }

    private void applyVazamentoPublico(Room room, PendingAction pending){

        Player target = pending.target();

        if(!target.isAlive()){
            endAction(room);
            return;
        }

        List<Card> hidden = target.getHiddenCards();
        Card seen = hidden.get(ThreadLocalRandom.current().nextInt(hidden.size()));
        room.setPrivateReveal(new PrivateReveal(pending.actor(), target, seen));

        room.changeState(GameState.REVEAL_DECISION);
    }

    private void applySabotagemDeDados(Room room, PendingAction pending){

        Player target = pending.target();
        Player actor = pending.actor();

        if(!target.isAlive()){
            endAction(room);
            return;
        }

        Map<Player, List<Card>> hands = new HashMap<>();
        for (Player player : room.getAlivePlayers()) {
            if (player != actor) {
                hands.put(player, player.getHiddenCards());
            }
        }

        room.setHandsReveal(new HandsReveal(actor, hands));
        room.changeState(GameState.CARD_SWAP);
    }

    public void blockWithAegis(Room room, Player blocker){

        if(room.getState() != GameState.BLOCK_WINDOW || room.getPendingAction().isEmpty()){
            throw new IllegalStateException("O estado da sala nao permite a acao ou nao possui acao pendente");
        }

        PendingAction pendingAction = room.getPendingAction().orElseThrow(() -> new IllegalStateException("Sem acao pendente"));

        validateBlock(room, blocker, pendingAction);

        if (pendingAction.action() != ActionType.ELIMINAR) {
            throw new IllegalArgumentException("O Protocolo Aegis so bloqueia a acao Eliminar");
        }

        if(blocker.getCredits() < AEGIS_COST){
            throw new IllegalArgumentException("O bloqueador nao possui creditos suficiente");
        }

        blocker.removeCredits(AEGIS_COST);
        room.setBlock(new Block(blocker, new Card(CardType.GUARDIA), true));
        room.changeState(GameState.CHALLENGE_WINDOW);
    }

    private void endBlockedAction(Room room, Block block, PendingAction pending) {
        if (block.aegis() && pending.actor().isAlive()) {
            startCardLoss(room, pending.actor(), CardLoss.Outcome.END_TURN);
        } else {
            endAction(room);
        }
    }
}