package com.must.secondhand.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextSimilarityTest {

    @Test
    @DisplayName("Identical text scores 1.0")
    void identicalText() {
        assertThat(TextSimilarity.similarity("24 inch monitor hdmi", "24 inch monitor hdmi")).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Unrelated text scores 0")
    void unrelatedText() {
        assertThat(TextSimilarity.similarity("calculus textbook", "yoga mat")).isZero();
    }

    @Test
    @DisplayName("Partial token match has exact coverage and precision weights")
    void partialMatch() {
        double score = TextSimilarity.similarity(
                "Logitech MX Master 3 Wireless Mouse",
                "mouse wireless logitech");
        assertThat(score).isEqualTo(0.9);
    }

    @Test
    @DisplayName("Stop words and punctuation are ignored")
    void stopWordsIgnored() {
        assertThat(TextSimilarity.tokenize("I want to buy the monitor, please!"))
                .containsExactly("monitor");
    }

    @Test
    @DisplayName("Singular and plural forms receive half credit")
    void pluralTolerance() {
        double score = TextSimilarity.similarity(
                "Introduction to Algorithms 3rd Edition (CLRS)",
                "algorithm textbook clrs");
        assertThat(score).isEqualTo(0.45);
    }

    @Test
    @DisplayName("Null and blank inputs on either side are safe")
    void emptyInput() {
        assertThat(TextSimilarity.similarity(null, "monitor")).isZero();
        assertThat(TextSimilarity.similarity(" \t\n", "monitor")).isZero();
        assertThat(TextSimilarity.similarity("monitor", null)).isZero();
        assertThat(TextSimilarity.similarity("monitor", " \t\n")).isZero();
        assertThat(TextSimilarity.similarity("", "")).isZero();
        assertThat(TextSimilarity.tokenize(null)).isEmpty();
        assertThat(TextSimilarity.tokenize(" \t\n")).isEmpty();
    }

    @Test
    @DisplayName("Tokens keep first-seen order and remove duplicates and single characters")
    void tokenizeNormalizesAndDeduplicates() {
        assertThat(TextSimilarity.tokenize("Monitor A b MONITOR 24 24, HDMI!"))
                .containsExactly("monitor", "24", "hdmi");
    }

    @Test
    @DisplayName("Substring matching works in both directions")
    void substringMatchInBothDirections() {
        assertThat(TextSimilarity.similarity("algorithms", "algorithm")).isEqualTo(0.5);
        assertThat(TextSimilarity.similarity("algorithm", "algorithms")).isEqualTo(0.5);
    }

    @Test
    @DisplayName("Repeated text and keyword tokens do not inflate the score")
    void duplicateTokensDoNotChangeSimilarity() {
        assertThat(TextSimilarity.similarity("Monitor monitor MONITOR", "monitor monitor monitor"))
                .isEqualTo(1.0);
    }

    @Test
    @DisplayName("Coverage contributes 75 percent and precision contributes 25 percent")
    void coverageAndPrecisionUseExactWeights() {
        assertThat(TextSimilarity.similarity("alpha beta gamma", "alpha delta"))
                .isEqualTo(0.4583333333333333);
    }

    @Test
    @DisplayName("Similarity never exceeds one")
    void similarityIsCappedAtOne() {
        assertThat(TextSimilarity.similarity("cat", "cat cats category")).isEqualTo(1.0);
    }
}
