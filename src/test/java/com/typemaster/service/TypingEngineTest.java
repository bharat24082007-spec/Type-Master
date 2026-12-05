package com.typemaster.service;

import com.typemaster.model.TypingResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TypingEngineTest {

    private final TypingEngine engine = new TypingEngine();

    @Test
    void evaluatePerfectTypingAtOneMinute() {
        String passage = "Hello world from TypeMaster!"; // 28 chars
        String typed = "Hello world from TypeMaster!";
        // 28 chars / 5 = 5.6 words in 1.0 min -> 5.6 WPM
        // Let's test 250 chars in 60s -> 50.0 WPM
        String longPassage = "a".repeat(250);
        String longTyped = "a".repeat(250);

        TypingResult result = engine.evaluate(longPassage, longTyped, 60.0, 60);
        assertEquals(50.0, result.getWpm(), 0.01);
        assertEquals(50.0, result.getNetWpm(), 0.01);
        assertEquals(100.0, result.getAccuracy(), 0.01);
        assertEquals(0.0, result.getErrorPercentage(), 0.01);
        assertEquals(250, result.getTotalCharsTyped());
        assertEquals(250, result.getCorrectChars());
        assertEquals(0, result.getIncorrectChars());
        assertEquals(100.0, result.getCompletionPercentage(), 0.01);
        assertEquals("Proficient", result.getPerformanceRating());

        TypingResult shortResult = engine.evaluate(passage, typed, 30.0, 30);
        assertEquals(11.2, shortResult.getWpm(), 0.01);
        assertEquals(100.0, shortResult.getAccuracy(), 0.01);
    }

    @Test
    void evaluateWithErrorsAndClamping() {
        String passage = "The quick brown fox"; // 19 chars
        // Change 4 chars ('q'->'x', 'b'->'x', 'f'->'x', 'x'->'z') -> 15 correct, 4 incorrect
        String typed = "The xuick xrown xozEXTRA"; // extra chars beyond passage length should be clamped

        TypingResult result = engine.evaluate(passage, typed, 30.0, 60);
        assertEquals(19, result.getTotalCharsTyped());
        assertEquals(15, result.getCorrectChars());
        assertEquals(4, result.getIncorrectChars());
        // WPM = (15 / 5) / 0.5 = 6.0
        assertEquals(6.0, result.getWpm(), 0.01);
        // Accuracy = 15 / 19 * 100 = 78.95
        assertEquals(78.95, result.getAccuracy(), 0.01);
        assertEquals(21.05, result.getErrorPercentage(), 0.01);
        assertEquals(100.0, result.getCompletionPercentage(), 0.01);
        assertEquals(4, result.getMistypedCharCounts().values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void evaluateZeroValuesWithoutDivisionByZero() {
        TypingResult emptyAll = engine.evaluate("Sample passage", "", 0.0, 60);
        assertEquals(0.0, emptyAll.getWpm());
        assertEquals(0.0, emptyAll.getNetWpm());
        assertEquals(0.0, emptyAll.getAccuracy());
        assertEquals(0.0, emptyAll.getErrorPercentage());
        assertEquals(0, emptyAll.getTotalCharsTyped());
        assertEquals("Incomplete", emptyAll.getPerformanceRating());

        TypingResult zeroTime = engine.evaluate("Sample", "Sample", 0.0, 60);
        assertEquals(0.0, zeroTime.getWpm());
        assertEquals(100.0, zeroTime.getAccuracy());

        TypingResult nullInputs = engine.evaluate(null, null, -5.0, 60);
        assertEquals(0.0, nullInputs.getWpm());
        assertEquals(0.0, nullInputs.getCompletionPercentage());
    }

    @Test
    void evaluateBackspaceCorrectionReflectsUpdatedText() {
        String passage = "hello world";
        TypingResult beforeFix = engine.evaluate(passage, "heklo", 10.0, 60);
        assertEquals(4, beforeFix.getCorrectChars());
        assertEquals(1, beforeFix.getIncorrectChars());

        TypingResult afterFix = engine.evaluate(passage, "hello", 12.0, 60);
        assertEquals(5, afterFix.getCorrectChars());
        assertEquals(0, afterFix.getIncorrectChars());
        assertEquals(100.0, afterFix.getAccuracy());
    }
}
