package dev.regressionlab.testmanagement.domain.entity.qualitygate;

import dev.regressionlab.testmanagement.domain.DomainException;

public record QualityGatePolicy(long revision, int minPassPercent, int maxBlocked, int maxRegressions,
                                boolean requireBaseline) {
    public QualityGatePolicy {
        if (revision < 1) throw DomainException.invalid("revision", "Invalid revision.");
        if (minPassPercent < 1 || minPassPercent > 100) {
            throw DomainException.invalid("minPassPercent", "Use a percentage between 1 and 100.");
        }
        if (maxBlocked < 0 || maxBlocked > 50) throw DomainException.invalid("maxBlocked", "Use 0 to 50.");
        if (maxRegressions < 0 || maxRegressions > 50) throw DomainException.invalid("maxRegressions", "Use 0 to 50.");
    }

    public QualityGatePolicy next() {
        return new QualityGatePolicy(revision + 1, minPassPercent, maxBlocked, maxRegressions, requireBaseline);
    }
}
