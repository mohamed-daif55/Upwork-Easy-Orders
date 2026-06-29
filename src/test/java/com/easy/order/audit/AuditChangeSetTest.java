package com.easy.order.audit;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AuditChangeSetTest {

    @Test
    void compare_shouldRecordChange_whenValuesDiffer() {
        AuditChangeSet changeSet = new AuditChangeSet();

        changeSet.compare("name", "Old Name", "New Name");

        assertThat(changeSet.changes()).hasSize(1);
        assertThat(changeSet.changes().get(0).field()).isEqualTo("name");
        assertThat(changeSet.changes().get(0).oldValue()).isEqualTo("Old Name");
        assertThat(changeSet.changes().get(0).newValue()).isEqualTo("New Name");
    }

    @Test
    void compare_shouldNotRecordChange_whenValuesAreEqual() {
        AuditChangeSet changeSet = new AuditChangeSet();

        changeSet.compare("price", new BigDecimal("19.99"), new BigDecimal("19.99"));

        assertThat(changeSet.isEmpty()).isTrue();
    }

    @Test
    void compare_shouldTreatBigDecimalScaleAsEqual() {
        AuditChangeSet changeSet = new AuditChangeSet();

        changeSet.compare("price", new BigDecimal("19.99"), new BigDecimal("19.990"));

        assertThat(changeSet.isEmpty()).isTrue();
    }

    @Test
    void compare_shouldTruncateValuesLongerThanColumnLimit() {
        AuditChangeSet changeSet = new AuditChangeSet();
        String longValue = "x".repeat(150);

        changeSet.compare("description", longValue, "short");

        assertThat(changeSet.changes().get(0).oldValue()).hasSize(100);
    }
}
