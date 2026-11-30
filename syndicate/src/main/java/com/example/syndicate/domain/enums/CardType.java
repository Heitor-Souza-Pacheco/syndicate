package com.example.syndicate.domain.enums;

public enum CardType {
    MAGNATA,
    SICARIO,
    AGENTE_DUPLO,
    MERCENARIO,
    GUARDIA,
    HACKER;

    public boolean canBlock(ActionType action){
        return switch (this){

            case MAGNATA -> action == ActionType.AJUDA_EXTERNA;
            case GUARDIA -> action == ActionType.ELIMINAR;
            case HACKER -> action == ActionType.ESPIONAR;
            case AGENTE_DUPLO -> action == ActionType.EXTORQUIR;
            case MERCENARIO -> action == ActionType.EXTORQUIR;
            case SICARIO -> false;
        };
    }
}
