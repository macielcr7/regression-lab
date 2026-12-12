package dev.regressionlab.testmanagement.domain.repository.testrunimport;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface TestRunImportRepository {
    record Input(byte[] xml, Map<UUID, Integer> revisions) {
    }

    void insert(TestRunImport job, UUID eventId, String fingerprint, Input input);

    Optional<TestRunImport> lockForEvent(UUID id, UUID eventId);

    Input readInput(UUID id);

    void save(TestRunImport job, UUID eventId);

    void saveEntries(UUID id, List<TestRunImportEntry> entries);
}
