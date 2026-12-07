package com.example.syndicate.domain.model;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.example.syndicate.domain.enums.CardType;

public class DeckTest {

    private static final int DECK_SIZE = 18;
    private static final int COPIES_PER_TYPE = 3;

    @Test
    void novoDeck_temDezoitoCartas() {
        // When
        Deck deck = new Deck();

        // Then
        assertEquals(DECK_SIZE, deck.size());
    }

    @Test
    void novoDeck_temTresCopiasDeCadaClasse() {
        // Given
        Deck deck = new Deck();

        // When
        List<Card> all = deck.draw(DECK_SIZE);

        // Then
        for (CardType type : CardType.values()) {
            long copies = all.stream().filter(card -> card.cardType() == type).count();
            assertEquals(COPIES_PER_TYPE, copies, "Copias de " + type);
        }
    }

    @Test
    void draw_removeUmaCartaDoBaralho() {
        // Given
        Deck deck = new Deck();

        // When
        deck.draw();

        // Then
        assertEquals(DECK_SIZE - 1, deck.size());
    }

    @Test
    void draw_comBaralhoVazio_lancaExcecao() {
        // Given
        Deck deck = new Deck();
        deck.draw(DECK_SIZE);

        // When / Then
        assertThrows(IllegalStateException.class, deck::draw);
    }

    @Test
    void drawComQuantidade_devolveACartasPedidasERemoveDoBaralho() {
        // Given
        Deck deck = new Deck();

        // When
        List<Card> drawn = deck.draw(2);

        // Then
        assertEquals(2, drawn.size());
        assertEquals(DECK_SIZE - 2, deck.size());
    }

    @Test
    void drawComQuantidadeInvalida_lancaExcecaoSemAlterarOBaralho() {
        // Given
        Deck deck = new Deck();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> deck.draw(0));
        assertThrows(IllegalStateException.class, () -> deck.draw(DECK_SIZE + 1));
        assertEquals(DECK_SIZE, deck.size());
    }

    @Test
    void returnCards_devolveAsCartasAoBaralho() {
        // Given
        Deck deck = new Deck();
        List<Card> drawn = deck.draw(3);

        // When
        deck.returnCards(drawn);

        // Then
        assertEquals(DECK_SIZE, deck.size());
    }

    @Test
    void returnCards_comListaNulaOuVazia_lancaExcecao() {
        // Given
        Deck deck = new Deck();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> deck.returnCards(null));
        assertThrows(IllegalArgumentException.class, () -> deck.returnCards(new ArrayList<>()));
    }
}
