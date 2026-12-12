package dev.regressionlab.testmanagement.domain.entity.testrunimport;

import java.util.EnumMap;
import java.util.List;

public record ImportTotals(int total, int applied, int skipped, int invalidIdentity, int ambiguous, int unmatched,
                           int conflicts) {
    public static ImportTotals from(List<TestRunImportEntry> entries) {
        var counts = new EnumMap<TestRunImportEntry.Disposition, Integer>(TestRunImportEntry.Disposition.class);
        entries.forEach(entry -> counts.merge(entry.disposition(), 1, Integer::sum));
        return new ImportTotals(entries.size(), count(counts, TestRunImportEntry.Disposition.APPLIED),
                count(counts, TestRunImportEntry.Disposition.SKIPPED),
                count(counts, TestRunImportEntry.Disposition.INVALID_IDENTITY),
                count(counts, TestRunImportEntry.Disposition.AMBIGUOUS),
                count(counts, TestRunImportEntry.Disposition.UNMATCHED),
                count(counts, TestRunImportEntry.Disposition.CONFLICT));
    }

    private static int count(EnumMap<TestRunImportEntry.Disposition, Integer> counts,
                             TestRunImportEntry.Disposition disposition) {
        return counts.getOrDefault(disposition, 0);
    }
}
