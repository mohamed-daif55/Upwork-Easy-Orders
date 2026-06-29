package com.easy.order.audit;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Accumulates field-level changes for an update so each modified field can be
 * written as its own audit row. Only fields whose value actually changed are
 * recorded, and values are normalized to fit the audit columns.
 */
public class AuditChangeSet {

    /** Matches the length of audit_logs.old_value / new_value. */
    private static final int MAX_VALUE_LENGTH = 100;

    public record FieldChange(String field, String oldValue, String newValue) {
    }

    private final List<FieldChange> changes = new ArrayList<>();

    /**
     * Records a change for {@code field} only when {@code oldValue} and
     * {@code newValue} differ. BigDecimal values are compared by numeric value
     * so that e.g. 19.99 and 19.990 are treated as equal.
     */
    public void compare(String field, Object oldValue, Object newValue) {
        if (!valuesEqual(oldValue, newValue)) {
            changes.add(new FieldChange(field, normalize(oldValue), normalize(newValue)));
        }
    }

    public List<FieldChange> changes() {
        return Collections.unmodifiableList(changes);
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    private boolean valuesEqual(Object a, Object b) {
        if (a instanceof BigDecimal first && b instanceof BigDecimal second) {
            return first.compareTo(second) == 0;
        }
        return Objects.equals(a, b);
    }

    private String normalize(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.length() > MAX_VALUE_LENGTH ? text.substring(0, MAX_VALUE_LENGTH) : text;
    }
}
