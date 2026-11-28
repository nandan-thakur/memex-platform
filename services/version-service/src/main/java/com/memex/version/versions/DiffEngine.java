package com.memex.version.versions;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.github.difflib.DiffUtils;
import com.github.difflib.patch.AbstractDelta;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Line-level diffs as a compact op list: '=' keeps the next line of the old
 * text, '-' drops it, '+' inserts a new line. Applying the ops to the old text
 * reproduces the new text exactly, which is what makes diff-based storage
 * lossless without storing unified-diff text.
 */
@Component
public class DiffEngine {

    public record Op(char t, String s) {}

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<Op>> OP_LIST = new TypeReference<>() {};

    public List<Op> diff(String oldText, String newText) {
        List<String> oldLines = lines(oldText);
        List<String> newLines = lines(newText);
        var patch = DiffUtils.diff(oldLines, newLines);
        List<Op> ops = new ArrayList<>();
        int cursor = 0;
        for (AbstractDelta<String> delta : patch.getDeltas()) {
            int pos = delta.getSource().getPosition();
            while (cursor < pos) {
                ops.add(new Op('=', oldLines.get(cursor++)));
            }
            for (String removed : delta.getSource().getLines()) {
                ops.add(new Op('-', removed));
                cursor++;
            }
            for (String added : delta.getTarget().getLines()) {
                ops.add(new Op('+', added));
            }
        }
        while (cursor < oldLines.size()) {
            ops.add(new Op('=', oldLines.get(cursor++)));
        }
        return ops;
    }

    public String apply(String base, List<Op> ops) {
        Deque<String> oldLines = new ArrayDeque<>(lines(base));
        List<String> out = new ArrayList<>();
        for (Op op : ops) {
            switch (op.t()) {
                case '=' -> out.add(oldLines.isEmpty() ? "" : oldLines.poll());
                case '-' -> { if (!oldLines.isEmpty()) oldLines.poll(); }
                case '+' -> out.add(op.s());
                default -> throw new IllegalArgumentException("unknown op " + op.t());
            }
        }
        return String.join("\n", out);
    }

    public String toJson(List<Op> ops) {
        try {
            return MAPPER.writeValueAsString(ops);
        } catch (Exception e) {
            throw new IllegalStateException("cannot encode ops", e);
        }
    }

    public List<Op> fromJson(String json) {
        try {
            return MAPPER.readValue(json, OP_LIST);
        } catch (Exception e) {
            throw new IllegalStateException("cannot decode ops", e);
        }
    }

    private static List<String> lines(String text) {
        return text == null || text.isEmpty() ? List.of() : Arrays.asList(text.split("\n", -1));
    }
}
