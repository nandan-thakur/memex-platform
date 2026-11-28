package com.memex.version.versions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The core invariant: applying diff(old, new) to old reproduces new exactly.
 * Lossless reconstruction is what makes diff-based storage safe.
 */
class DiffEngineTest {

    private final DiffEngine engine = new DiffEngine();

    private void assertRoundTrip(String oldText, String newText) {
        List<DiffEngine.Op> ops = engine.diff(oldText, newText);
        assertEquals(newText, engine.apply(oldText, ops),
                "apply(diff(old,new), old) must reproduce new");
    }

    @Test
    void roundTripSimpleEdits() {
        assertRoundTrip("hello\nworld", "hello\nmemex");
        assertRoundTrip("a\nb\nc\nd", "a\nx\nc\nd\ne");
        assertRoundTrip("one\ntwo\nthree", "one\nthree");
    }

    @Test
    void roundTripEdgeCases() {
        assertRoundTrip("", "brand new");
        assertRoundTrip("something", "");
        assertRoundTrip("", "");
        assertRoundTrip("same", "same");
        assertRoundTrip("line with trailing newline\n", "line with trailing newline\nand more");
        assertRoundTrip("unicode: \u00e9\u00e8\u4f60\u597d \ud83d\ude80", "unicode: \ud83c\uudf0d \u4f60\u597d");
    }

    @Test
    void opsSurviveJsonRoundTrip() {
        List<DiffEngine.Op> ops = engine.diff("a\nb\nc", "a\nx\ny\nc");
        List<DiffEngine.Op> decoded = engine.fromJson(engine.toJson(ops));
        assertIterableEquals(ops, decoded);
        assertEquals("a\nx\ny\nc", engine.apply("a\nb\nc", decoded));
    }

    @Test
    void emptyOldYieldsOnlyInsertions() {
        List<DiffEngine.Op> ops = engine.diff("", "a\nb");
        assertEquals(2, ops.size());
        org.junit.jupiter.api.Assertions.assertTrue(ops.stream().allMatch(op -> op.t() == '+'));
    }
}
