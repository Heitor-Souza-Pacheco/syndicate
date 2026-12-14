package com.example.syndicate.domain.enums;

public enum ActionType {

    RENDA(0, false, null, false),
    AJUDA_EXTERNA(0,false, null, false),
    GOLPE_DE_ESTADO(0, true, null, false), //seu custo vem do GameProperties

    TAXAR(0, false, CardType.MAGNATA, false),
    ELIMINAR(3, true, CardType.SICARIO, false),
    INFILTRAR(0, false, CardType.AGENTE_DUPLO, false),
    EXTORQUIR(0, true, CardType.MERCENARIO, false),
    ESPIONAR(1, true, CardType.HACKER, false),

    MONOPOLIO(2, false, CardType.MAGNATA, true),
    ATAQUE_ORBITAL(6, true, CardType.SICARIO, true),
    SABOTAGEM_DE_DADOS(3, true, CardType.AGENTE_DUPLO, true),
    DRENAGEM_TOTAL(2, true, CardType.MERCENARIO, true),
    VAZAMENTO_PUBLICO(3, true, CardType.HACKER, true);

    private final int cost;
    private final boolean requiresTarget;
    private final CardType requiredCard;
    private final boolean overclock;

    ActionType(int cost, boolean requiresTarget, CardType requiredCard, boolean overclock) {
        this.cost = cost;
        this.requiresTarget = requiresTarget;
        this.requiredCard = requiredCard;
        this.overclock = overclock;
    }

    public int getCost() {
        return cost;
    }

    public boolean requiresTarget() {
        return requiresTarget;
    }

    public boolean isOverclock() {
        return overclock;
    }

    public boolean claimsCard(){
        return requiredCard != null;
    }

    public boolean isChallengeable() {
        return claimsCard();
    }

    public boolean isBlockable() {
        for (CardType card : CardType.values()) {
            if (card.canBlock(this)) {
                return true;
            }
        }
        return false;
    }

    public CardType requiredCard() {
        if (!claimsCard()) {
            throw new IllegalStateException("A acao " + this + " nao reivindica nenhuma carta");
        }
        return requiredCard;
    }
}
