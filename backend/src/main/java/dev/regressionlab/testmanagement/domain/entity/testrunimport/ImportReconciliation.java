package dev.regressionlab.testmanagement.domain.entity.testrunimport;

import static dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry.Disposition.AMBIGUOUS;
import static dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry.Disposition.APPLIED;
import static dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry.Disposition.CONFLICT;
import static dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry.Disposition.INVALID_IDENTITY;
import static dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry.Disposition.SKIPPED;
import static dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry.Disposition.UNMATCHED;

import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunAttempt;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunItem;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ImportReconciliation(TestRun run, List<TestRunAttempt> attempts, List<TestRunImportEntry> entries) {
    public static ImportReconciliation apply(TestRun run, UUID importId, Map<UUID, Integer> revisions,
                                             List<JunitTestResult> report, Instant now) {
        var reported = new HashMap<AutomationReference, Integer>();
        for (JunitTestResult test : report) {
            var reference = test.reference();
            if (test.status() != JunitTestResult.Status.SKIPPED && reference != null) {
                reported.merge(reference, 1, Integer::sum);
            }
        }
        var itemsByReference = new HashMap<AutomationReference, List<TestRunItem>>();
        for (TestRunItem item : run.items()) {
            if (item.automationRef() != null) {
                itemsByReference.computeIfAbsent(item.automationRef(), ignored -> new ArrayList<>()).add(item);
            }
        }

        TestRun updated = run;
        var attempts = new ArrayList<TestRunAttempt>();
        var entries = new ArrayList<TestRunImportEntry>(report.size());
        for (JunitTestResult test : report) {
            var reference = test.reference();
            if (test.status() == JunitTestResult.Status.SKIPPED) {
                entries.add(TestRunImportEntry.from(test, SKIPPED, null, null));
                continue;
            }
            if (reference == null) {
                entries.add(TestRunImportEntry.from(test, INVALID_IDENTITY, null, null));
                continue;
            }

            var matching = itemsByReference.getOrDefault(reference, List.of());
            if (reported.get(reference) > 1 || matching.size() > 1) {
                entries.add(TestRunImportEntry.from(test, AMBIGUOUS, null, null));
                continue;
            }
            if (matching.isEmpty()) {
                entries.add(TestRunImportEntry.from(test, UNMATCHED, null, null));
                continue;
            }

            var item = matching.getFirst();
            Integer revision = revisions.get(item.id());
            if (revision == null || revision != item.attemptCount()) {
                entries.add(TestRunImportEntry.from(test, CONFLICT, item.id(), null));
                continue;
            }
            var result = ExecutionStatus.valueOf(test.status().name());
            var recorded = updated.recordImportedResult(item.id(), revision, result, test.failureNote(), importId, now);
            attempts.add(recorded.attempt());
            entries.add(TestRunImportEntry.from(test, APPLIED, item.id(), recorded.attempt().id()));
            updated = recorded.run();
        }
        return new ImportReconciliation(updated, List.copyOf(attempts), List.copyOf(entries));
    }
}
