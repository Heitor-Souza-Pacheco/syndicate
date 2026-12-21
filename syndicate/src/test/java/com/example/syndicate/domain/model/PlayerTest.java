package com.example.syndicate.domain.model;

import com.example.syndicate.domain.enums.BotArchetype;
import com.example.syndicate.domain.enums.CardType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlayerTest {

    private static final Card MAGNATA = new Card(CardType.MAGNATA);
    private static final Card HACKER = new Card(CardType.HACKER);
    private static final Card SICARIO = new Card(CardType.SICARIO);

    @Test
    void human_naoEBot() {
        // When
        Player player = Player.human("p1", "Ana", 2);

        // Then
        assertFalse(player.isBot());
    }

    @Test
    void bot_comArquetipo_eBot() {
        // When
        Player player = Player.bot("b1", "Bot", 2, BotArchetype.CHAOTIC);

        // Then
        assertTrue(player.isBot());
        assertEquals(BotArchetype.CHAOTIC, player.getBotArchetype());
    }

    @Test
    void bot_semArquetipo_lancaExcecao() {
        // When / Then
        assertThrows(NullPointerException.class, () -> Player.bot("b1", "Bot", 2, null));
    }

    @Test
    void addCredits_somaAoSaldo() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When
        player.addCredits(3);

        // Then
        assertEquals(5, player.getCredits());
    }

    @Test
    void addCredits_comValorNegativo_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.addCredits(-1));
        assertEquals(2, player.getCredits());
    }

    @Test
    void removeCredits_subtraiDoSaldo() {
        // Given
        Player player = Player.human("p1", "Ana", 5);

        // When
        player.removeCredits(2);

        // Then
        assertEquals(3, player.getCredits());
    }

    @Test
    void removeCredits_comSaldoExato_zeraOSaldo() {
        // Given
        Player player = Player.human("p1", "Ana", 3);

        // When
        player.removeCredits(3);

        // Then
        assertEquals(0, player.getCredits());
    }

    @Test
    void removeCredits_acimaDoSaldo_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.removeCredits(3));
        assertEquals(2, player.getCredits());
    }

    @Test
    void removeCredits_comValorNegativo_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.removeCredits(-1));
        assertEquals(2, player.getCredits());
    }

    @Test
    void receiveCards_adicionaAsCartasOcultas() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When
        player.receiveCards(List.of(MAGNATA, HACKER));

        // Then
        assertEquals(2, player.getHiddenCards().size());
        assertTrue(player.isAlive());
    }

    @Test
    void receiveCards_comListaNulaOuVazia_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.receiveCards(null));
        assertThrows(IllegalArgumentException.class, () -> player.receiveCards(List.of()));
    }

    @Test
    void loseCard_moveACartaParaAsReveladas() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When
        player.loseCard(MAGNATA);

        // Then
        assertEquals(List.of(HACKER), player.getHiddenCards());
        assertEquals(List.of(MAGNATA), player.getRevealedCards());
        assertTrue(player.isAlive());
    }

    @Test
    void loseCard_comCartaForaDaMao_lancaExcecaoSemAlterarEstado() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.loseCard(SICARIO));
        assertEquals(2, player.getHiddenCards().size());
        assertTrue(player.getRevealedCards().isEmpty());
    }

    @Test
    void loseCard_comDuasCopiasIguais_removeApenasUma() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, MAGNATA));

        // When
        player.loseCard(MAGNATA);

        // Then
        assertEquals(1, player.getHiddenCards().size());
        assertEquals(1, player.getRevealedCards().size());
    }

    @Test
    void isAlive_semCartasOcultas_retornaFalse() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When
        player.loseCard(MAGNATA);
        player.loseCard(HACKER);

        // Then
        assertFalse(player.isAlive());
    }

    @Test
    void replaceCard_trocaUmaCartaOcultaPorOutra() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When
        player.replaceCard(MAGNATA, SICARIO);

        // Then
        assertEquals(2, player.getHiddenCards().size());
        assertTrue(player.getHiddenCards().contains(SICARIO));
        assertFalse(player.getHiddenCards().contains(MAGNATA));
        assertTrue(player.getRevealedCards().isEmpty());
    }

    @Test
    void replaceCard_comCartaForaDaMao_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.replaceCard(SICARIO, MAGNATA));
        assertEquals(2, player.getHiddenCards().size());
    }

    @Test
    void giveBack_removeACartaDaMaoSemRevelar() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER, SICARIO));

        // When
        player.giveBack(HACKER);

        // Then
        assertEquals(List.of(MAGNATA, SICARIO), player.getHiddenCards());
        assertTrue(player.getRevealedCards().isEmpty());
    }

    @Test
    void giveBack_comCartaForaDaMao_lancaExcecaoSemAlterarAMao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> player.giveBack(SICARIO));
        assertEquals(2, player.getHiddenCards().size());
    }

    @Test
    void giveBack_daUltimaCarta_lancaExcecaoEMantemOJogadorVivo() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA));

        // When / Then
        assertThrows(IllegalStateException.class, () -> player.giveBack(MAGNATA));
        assertTrue(player.isAlive());
        assertEquals(1, player.getHiddenCards().size());
    }

    @Test
    void giveBack_semCartas_lancaExcecao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertThrows(IllegalStateException.class, () -> player.giveBack(MAGNATA));
    }

    @Test
    void getHiddenCards_devolveCopiaQueNaoAlteraAMao() {
        // Given
        Player player = Player.human("p1", "Ana", 2);
        player.receiveCards(List.of(MAGNATA, HACKER));

        // When / Then
        assertThrows(UnsupportedOperationException.class, () -> player.getHiddenCards().clear());
        assertEquals(2, player.getHiddenCards().size());
    }

    @Test
    void escudo_podeSerEquipadoEConsumido() {
        // Given
        Player player = Player.human("p1", "Ana", 2);

        // When / Then
        assertFalse(player.isShielded());
        player.equipShield();
        assertTrue(player.isShielded());
        player.consumeShield();
        assertFalse(player.isShielded());
    }
}
