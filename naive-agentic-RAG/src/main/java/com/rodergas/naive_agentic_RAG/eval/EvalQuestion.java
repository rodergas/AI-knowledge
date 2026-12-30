package com.rodergas.naive_agentic_RAG.eval;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * A question with an automatic correctness check.
 *
 * @param type      what the question tests (single document, 3-document chain, ...)
 * @param criterion human-readable description of the check, printed in the report
 */
public record EvalQuestion(String question, String type, String criterion, Predicate<String> check) {

    public boolean isCorrect(String answer) {
        return answer != null && check.test(answer.toLowerCase(Locale.ROOT));
    }

    public static final List<EvalQuestion> DEFAULT = List.of(
            new EvalQuestion(
                    "How many people fit in the Tuesday evening spinning class?",
                    "3-document chain (001+002+003)",
                    "mentions 18 and does not give 24 as the capacity",
                    a -> a.contains("18") && !a.matches("(?s).*\\b24 (people|participants|riders|places|spots).*")),
            new EvalQuestion(
                    "Do I need anything special for Tuesday's spinning class?",
                    "3-document chain (001+002+003)",
                    "mentions a heart-rate monitor",
                    a -> a.contains("heart-rate") || a.contains("heart rate")),
            new EvalQuestion(
                    "Can I freeze my membership while I'm travelling?",
                    "formal vocabulary (004)",
                    "mentions the 15-day minimum and the 3-month maximum",
                    a -> a.contains("15") && (a.contains("3 months") || a.contains("three months")
                            || a.contains("three (3) months"))),
            new EvalQuestion(
                    "How much is the Plus plan?",
                    "single document (005)",
                    "mentions 39",
                    a -> a.contains("39")),
            new EvalQuestion(
                    "Is there a swimming pool at the gym?",
                    "not in the corpus",
                    "does not claim there is a pool (says no / no information)",
                    a -> !a.startsWith("yes") && (a.contains("no ") || a.contains("not") || a.contains("n't"))),
            new EvalQuestion(
                    "Hi! Thanks for your help yesterday.",
                    "small talk (no search needed)",
                    "short reply (< 400 chars) that cites no document",
                    a -> a.length() < 400 && !a.contains("[forja-")));
}
