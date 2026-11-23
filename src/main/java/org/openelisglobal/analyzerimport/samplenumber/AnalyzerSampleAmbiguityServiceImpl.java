package org.openelisglobal.analyzerimport.samplenumber;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.commons.validator.GenericValidator;
import org.openelisglobal.analysis.service.AnalysisService;
import org.openelisglobal.analysis.valueholder.Analysis;
import org.openelisglobal.analyzer.service.AnalyzerService;
import org.openelisglobal.analyzer.valueholder.Analyzer;
import org.openelisglobal.analyzerresults.service.AnalyzerResultsService;
import org.openelisglobal.analyzerresults.valueholder.AnalyzerResults;
import org.openelisglobal.common.log.LogEvent;
import org.openelisglobal.common.util.DateUtil;
import org.openelisglobal.common.util.StringUtil;
import org.openelisglobal.patient.valueholder.Patient;
import org.openelisglobal.sample.service.SampleService;
import org.openelisglobal.sample.util.SampleNumberUtil;
import org.openelisglobal.sample.valueholder.Sample;
import org.openelisglobal.samplehuman.service.SampleHumanService;
import org.openelisglobal.test.service.TestService;
import org.openelisglobal.test.valueholder.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Governing queue for 4-digit sample number ambiguity.
 *
 * <p>
 * When the analyzer resolver finds ≥2 candidates for a 4-digit identifier it
 * calls {@link #parkIncoming} instead of writing to {@code analyzer_results}. A
 * user then resolves via the governing UI (calls {@link #promoteToHolding} or
 * {@link #discard}).
 *
 * <p>
 * Parking and read methods are fail-closed: any exception → log + return safe
 * default. {@link #promoteToHolding} and {@link #discard} return {@code false}
 * for invalid requests but let write failures propagate so the transaction
 * rolls back as a whole.
 */
@Service
@Transactional
public class AnalyzerSampleAmbiguityServiceImpl implements AnalyzerSampleAmbiguityService {

    /**
     * Upper bound for one page of pending cards; each card loads its candidates.
     */
    static final int MAX_PAGE_SIZE = 200;

    @Autowired
    private AnalyzerSampleAmbiguityDAO ambiguityDAO;

    @Autowired
    private SampleService sampleService;

    @Autowired
    private AnalyzerResultsService analyzerResultsService;

    @Autowired
    private AnalysisService analysisService;

    @Autowired
    private SampleHumanService sampleHumanService;

    @Autowired
    private AnalyzerService analyzerService;

    @Autowired
    private TestService testService;

    @Autowired
    private SampleNumberCandidateFilter candidateFilter;

    // ── Park ──────────────────────────────────────────────────────────────────

    @Override
    public void parkIncoming(String incomingIdentifier, String analyzerId, String analyzerTestCode, String testId,
            String testName, String resultValue, String resultUnits, String resultType, Timestamp completeDate,
            List<Sample> candidates) {
        try {
            resultValue = StringUtil.capDecimalPlaces(resultValue, StringUtil.MAX_ANALYZER_DECIMAL_PLACES);
            if (GenericValidator.isBlankOrNull(incomingIdentifier) || candidates == null || candidates.size() < 2) {
                LogEvent.logWarn(this.getClass().getSimpleName(), "parkIncoming", "invalid args — identifier="
                        + incomingIdentifier + " candidates=" + (candidates == null ? "null" : candidates.size()));
                return;
            }
            // Unknown analyzer: park under the raw identifier; promoteToHolding refuses it.
            String resolvedAnalyzerId = resolveNumericAnalyzerId(analyzerId);
            String numericAnalyzerId = resolvedAnalyzerId != null ? resolvedAnalyzerId : analyzerId;
            Timestamp effectiveCompleteDate = completeDate != null ? completeDate
                    : new Timestamp(System.currentTimeMillis());

            // Build candidate IDs string
            StringBuilder ids = new StringBuilder();
            for (Sample s : candidates) {
                if (s != null && !GenericValidator.isBlankOrNull(s.getId())) {
                    if (ids.length() > 0)
                        ids.append(",");
                    ids.append(s.getId());
                }
            }
            String candidateIds = ids.toString();

            // Deduplication: Check if an identical PENDING record already exists on the
            // same incoming date
            List<AnalyzerSampleAmbiguity> existingPending = ambiguityDAO
                    .findPendingByIdentifierAndTest(incomingIdentifier, numericAnalyzerId, analyzerTestCode);
            String incomingDateStr = "";
            try {
                incomingDateStr = DateUtil.convertTimestampToStringDate(effectiveCompleteDate);
            } catch (Exception ignored) {
            }

            for (AnalyzerSampleAmbiguity existing : existingPending) {
                String existingDateStr = "";
                try {
                    if (existing.getCompleteDate() != null) {
                        existingDateStr = DateUtil.convertTimestampToStringDate(existing.getCompleteDate());
                    }
                } catch (Exception ignored) {
                }
                if (!GenericValidator.isBlankOrNull(incomingDateStr) && incomingDateStr.equals(existingDateStr)) {
                    // Update existing record in-place with latest result value, timestamp, and
                    // candidates
                    existing.setResultValue(resultValue);
                    existing.setResultUnits(resultUnits);
                    existing.setResultType(resultType);
                    existing.setCompleteDate(effectiveCompleteDate);
                    existing.setCandidateSampleIds(candidateIds);
                    ambiguityDAO.update(existing);
                    LogEvent.logInfo(this.getClass().getSimpleName(), "parkIncoming",
                            "Refreshed existing PENDING ambiguous result identifier=" + incomingIdentifier + " test="
                                    + analyzerTestCode + " rowId=" + existing.getId() + " newValue=" + resultValue);
                    return;
                }
            }

            AnalyzerSampleAmbiguity row = new AnalyzerSampleAmbiguity();
            row.setIncomingIdentifier(incomingIdentifier);
            row.setAnalyzerId(numericAnalyzerId);
            row.setAnalyzerTestCode(analyzerTestCode);
            row.setTestId(testId);
            row.setTestName(resolveFullTestName(testId, testName));
            row.setResultValue(resultValue);
            row.setResultUnits(resultUnits);
            row.setResultType(resultType);
            row.setCompleteDate(effectiveCompleteDate);
            row.setStatus(AnalyzerSampleAmbiguity.STATUS_PENDING);
            row.setCandidateSampleIds(candidateIds);

            ambiguityDAO.insert(row);
            LogEvent.logInfo(this.getClass().getSimpleName(), "parkIncoming", "Parked ambiguous result identifier="
                    + incomingIdentifier + " candidates=" + candidates.size() + " rowId=" + row.getId());
        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "parkIncoming", e.toString());
            // Fail-closed: drop — never write holding with a guessed accession.
        }
    }

    // ── List / count ──────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AnalyzerSampleAmbiguityCard> listPending() {
        return listPending(0, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalyzerSampleAmbiguityCard> listPending(int offset, int limit) {
        try {
            int pageSize = limit <= 0 ? MAX_PAGE_SIZE : Math.min(limit, MAX_PAGE_SIZE);
            List<AnalyzerSampleAmbiguity> rows = ambiguityDAO.findByStatus(AnalyzerSampleAmbiguity.STATUS_PENDING,
                    Math.max(offset, 0), pageSize);
            List<AnalyzerSampleAmbiguityCard> cards = new ArrayList<>();
            for (AnalyzerSampleAmbiguity row : rows) {
                AnalyzerSampleAmbiguityCard card = toCard(row);
                if (card != null)
                    cards.add(card);
            }
            return cards;
        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "listPending", e.toString());
            return Collections.emptyList();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countPending() {
        try {
            return ambiguityDAO.countByStatus(AnalyzerSampleAmbiguity.STATUS_PENDING);
        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "countPending", e.toString());
            return 0L;
        }
    }

    // ── Promote to holding ────────────────────────────────────────────────────

    /**
     * User chose {@code sampleId} for pending row {@code pendingId}. Returns
     * {@code false} without writing anything when the request is not valid (row not
     * PENDING, sample not a candidate or no longer eligible, analyzer unknown).
     * Once writing starts, failures propagate so the holding insert, the row update
     * and the peer pruning commit or roll back together. A concurrent resolve of
     * the same row fails on the {@code last_updated} version check.
     */
    @Override
    public boolean promoteToHolding(Integer pendingId, String sampleId, String sysUserId) {
        if (pendingId == null || GenericValidator.isBlankOrNull(sampleId)) {
            LogEvent.logWarn(this.getClass().getSimpleName(), "promoteToHolding", "null pendingId or blank sampleId");
            return false;
        }
        AnalyzerSampleAmbiguity row = ambiguityDAO.get(pendingId).orElse(null);
        if (row == null) {
            LogEvent.logWarn(this.getClass().getSimpleName(), "promoteToHolding",
                    "no row found for pendingId=" + pendingId);
            return false;
        }
        if (!AnalyzerSampleAmbiguity.STATUS_PENDING.equals(row.getStatus())) {
            LogEvent.logWarn(this.getClass().getSimpleName(), "promoteToHolding",
                    "row " + pendingId + " not PENDING status=" + row.getStatus());
            return false;
        }
        if (!isCandidateId(row.getCandidateSampleIds(), sampleId)) {
            LogEvent.logError(this.getClass().getSimpleName(), "promoteToHolding",
                    "sampleId=" + sampleId + " not in candidates for pendingId=" + pendingId);
            return false;
        }
        Sample sample = sampleService.get(sampleId);
        if (sample == null || GenericValidator.isBlankOrNull(sample.getAccessionNumber())) {
            LogEvent.logError(this.getClass().getSimpleName(), "promoteToHolding",
                    "cannot load sample or blank accession for sampleId=" + sampleId);
            return false;
        }
        // Same eligibility rule the pending list applies: the sample may have been
        // finalized, accepted or claimed since the card was shown.
        if (!GenericValidator.isBlankOrNull(row.getTestId()) && !candidateFilter.isEligible(sample, row.getTestId())) {
            LogEvent.logWarn(this.getClass().getSimpleName(), "promoteToHolding", "sampleId=" + sampleId
                    + " no longer eligible for test " + row.getTestId() + " on pendingId=" + pendingId);
            return false;
        }
        String numericAnalyzerId = resolveNumericAnalyzerId(row.getAnalyzerId());
        if (numericAnalyzerId == null) {
            LogEvent.logError(this.getClass().getSimpleName(), "promoteToHolding",
                    "unknown analyzer '" + row.getAnalyzerId() + "' on pendingId=" + pendingId);
            return false;
        }
        String fullTestName = resolveFullTestName(row.getTestId(), row.getTestName());

        AnalyzerResults ar = new AnalyzerResults();
        ar.setAnalyzerId(numericAnalyzerId);
        ar.setAccessionNumber(sample.getAccessionNumber());
        ar.setTestName(fullTestName);
        ar.setTestId(row.getTestId());
        ar.setResult(StringUtil.capDecimalPlaces(row.getResultValue(), StringUtil.MAX_ANALYZER_DECIMAL_PLACES));
        ar.setUnits(row.getResultUnits());
        ar.setResultType(row.getResultType() != null ? row.getResultType() : "N");
        ar.setCompleteDate(row.getCompleteDate());
        ar.setIsControl(false);
        ar.setReadOnly(false);

        List<AnalyzerResults> toInsert = new ArrayList<>();
        toInsert.add(ar);
        analyzerResultsService.insertAnalyzerResults(toInsert, sysUserId);

        row.setStatus(AnalyzerSampleAmbiguity.STATUS_RESOLVED);
        row.setChosenSampleId(sampleId);
        row.setAnalyzerId(numericAnalyzerId);
        row.setSysUserId(sysUserId);
        ambiguityDAO.update(row);

        LogEvent.logInfo(this.getClass().getSimpleName(), "promoteToHolding",
                "Promoted pendingId=" + pendingId + " sampleId=" + sampleId + " accession="
                        + sample.getAccessionNumber() + " analyzerId=" + numericAnalyzerId + " testName="
                        + fullTestName);

        // Reactive Prune Cascade: Eject claimed sampleId from all other PENDING
        // ambiguity cards for this test
        pruneClaimedCandidateFromPeerCards(pendingId, sampleId, row.getTestId(), row.getAnalyzerTestCode());

        return true;
    }

    private void pruneClaimedCandidateFromPeerCards(Integer resolvedPendingId, String chosenSampleId, String testId,
            String analyzerTestCode) {
        if (GenericValidator.isBlankOrNull(chosenSampleId)) {
            return;
        }
        List<AnalyzerSampleAmbiguity> allPending = ambiguityDAO.findByStatus(AnalyzerSampleAmbiguity.STATUS_PENDING);
        for (AnalyzerSampleAmbiguity peer : allPending) {
            if (peer == null || peer.getId() == null || peer.getId().equals(resolvedPendingId)) {
                continue;
            }
            // Match test by testId or analyzerTestCode
            boolean testMatches = false;
            if (!GenericValidator.isBlankOrNull(testId) && testId.equals(peer.getTestId())) {
                testMatches = true;
            } else if (!GenericValidator.isBlankOrNull(analyzerTestCode)
                    && analyzerTestCode.equals(peer.getAnalyzerTestCode())) {
                testMatches = true;
            }
            if (!testMatches) {
                continue;
            }

            if (!isCandidateId(peer.getCandidateSampleIds(), chosenSampleId)) {
                continue;
            }

            // Token-safe pruning of chosenSampleId
            String[] tokens = peer.getCandidateSampleIds().split(",");
            List<String> remainingIds = new ArrayList<>();
            for (String tok : tokens) {
                String trimmed = tok.trim();
                if (!trimmed.isEmpty() && !trimmed.equals(chosenSampleId)) {
                    remainingIds.add(trimmed);
                }
            }

            peer.setCandidateSampleIds(String.join(",", remainingIds));
            ambiguityDAO.update(peer);

            LogEvent.logInfo(this.getClass().getSimpleName(), "pruneClaimedCandidateFromPeerCards",
                    "Pruned claimed sampleId=" + chosenSampleId + " from peer pendingId=" + peer.getId()
                            + " remaining candidate count=" + remainingIds.size());
        }
    }

    // ── Discard ───────────────────────────────────────────────────────────────

    @Override
    public boolean discard(Integer pendingId, String sysUserId) {
        if (pendingId == null)
            return false;
        AnalyzerSampleAmbiguity row = ambiguityDAO.get(pendingId).orElse(null);
        if (row == null) {
            LogEvent.logWarn(this.getClass().getSimpleName(), "discard", "no row for pendingId=" + pendingId);
            return false;
        }
        if (!AnalyzerSampleAmbiguity.STATUS_PENDING.equals(row.getStatus())) {
            LogEvent.logWarn(this.getClass().getSimpleName(), "discard",
                    "row " + pendingId + " is not PENDING — status=" + row.getStatus());
            return false;
        }
        row.setStatus(AnalyzerSampleAmbiguity.STATUS_DISCARDED);
        row.setSysUserId(sysUserId);
        ambiguityDAO.update(row);
        LogEvent.logInfo(this.getClass().getSimpleName(), "discard", "Discarded pendingId=" + pendingId);
        return true;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private AnalyzerSampleAmbiguityCard toCard(AnalyzerSampleAmbiguity row) {
        try {
            AnalyzerSampleAmbiguityCard card = new AnalyzerSampleAmbiguityCard();
            card.setId(row.getId());
            card.setIncomingIdentifier(row.getIncomingIdentifier());
            card.setAnalyzerId(resolveAnalyzerDisplayName(row.getAnalyzerId()));
            card.setAnalyzerTestCode(row.getAnalyzerTestCode());
            card.setTestId(row.getTestId());
            card.setTestName(resolveFullTestName(row.getTestId(), row.getTestName()));
            card.setResultValue(row.getResultValue());
            card.setResultUnits(row.getResultUnits());
            String resDate = "";
            try {
                if (row.getCompleteDate() != null) {
                    resDate = DateUtil.convertTimestampToStringDate(row.getCompleteDate());
                } else {
                    resDate = DateUtil.convertSqlDateToStringDate(DateUtil.getNowAsSqlDate());
                }
            } catch (Exception e) {
                LogEvent.logWarn(this.getClass().getSimpleName(), "toCard",
                        "failed formatting resultDate: " + e.getMessage());
            }
            card.setResultDate(resDate);
            card.setCandidates(buildCandidateList(row.getCandidateSampleIds(), row.getTestId()));
            return card;
        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "toCard", e.toString());
            return null;
        }
    }

    /**
     * Maps a parked analyzer identifier to an existing analyzer id: exact id first,
     * then exact name ignoring case and punctuation. Returns {@code null} when
     * nothing matches, so a result is never attributed to a guessed instrument.
     */
    private String resolveNumericAnalyzerId(String rawAnalyzerId) {
        if (GenericValidator.isBlankOrNull(rawAnalyzerId)) {
            return null;
        }
        String trimmed = rawAnalyzerId.trim();
        List<Analyzer> analyzers = analyzerService.getAll();
        if (analyzers == null) {
            return null;
        }
        for (Analyzer a : analyzers) {
            if (trimmed.equals(a.getId())) {
                return a.getId();
            }
        }
        String normTarget = normalize(trimmed);
        if (normTarget.isEmpty()) {
            return null;
        }
        for (Analyzer a : analyzers) {
            if (a.getName() != null && normalize(a.getName()).equals(normTarget)) {
                return a.getId();
            }
        }
        return null;
    }

    private String normalize(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private String resolveAnalyzerDisplayName(String rawAnalyzerId) {
        if (!GenericValidator.isBlankOrNull(rawAnalyzerId)) {
            String trimmed = rawAnalyzerId.trim();
            if (trimmed.matches("^\\d+$")) {
                try {
                    Analyzer a = analyzerService.get(trimmed);
                    if (a != null && !GenericValidator.isBlankOrNull(a.getName())) {
                        return a.getName();
                    }
                } catch (Exception ignored) {
                }
            }
            return trimmed;
        }
        return "";
    }

    private String resolveFullTestName(String testId, String fallbackName) {
        if (!GenericValidator.isBlankOrNull(testId)) {
            try {
                String localized = org.openelisglobal.test.service.TestServiceImpl.getUserLocalizedTestName(testId);
                if (!GenericValidator.isBlankOrNull(localized)) {
                    return localized;
                }
                Test test = new Test();
                test.setId(testId);
                testService.getData(test);
                if (test.getLocalizedTestName() != null
                        && !GenericValidator.isBlankOrNull(test.getLocalizedTestName().getLocalizedValue())) {
                    return test.getLocalizedTestName().getLocalizedValue();
                }
                if (!GenericValidator.isBlankOrNull(test.getName())) {
                    return test.getName();
                }
            } catch (Exception ignored) {
            }
        }
        return fallbackName;
    }

    private List<AnalyzerSampleAmbiguityCandidate> buildCandidateList(String ids, String testId) {
        List<AnalyzerSampleAmbiguityCandidate> list = new ArrayList<>();
        if (GenericValidator.isBlankOrNull(ids))
            return list;
        for (String id : ids.split(",")) {
            String trimmed = id.trim();
            if (trimmed.isEmpty())
                continue;
            try {
                Sample sample = sampleService.get(trimmed);
                if (sample == null)
                    continue;
                // Live safety filter: verify candidate is still eligible (not already in
                // holding or finalized)
                if (candidateFilter != null && !GenericValidator.isBlankOrNull(testId)
                        && !candidateFilter.isEligible(sample, testId)) {
                    LogEvent.logInfo(this.getClass().getSimpleName(), "buildCandidateList",
                            "Filtered out ineligible sample " + sample.getAccessionNumber() + " for test " + testId);
                    continue;
                }
                AnalyzerSampleAmbiguityCandidate c = new AnalyzerSampleAmbiguityCandidate();
                c.setSampleId(sample.getId());
                c.setAccessionNumber(sample.getAccessionNumber());
                c.setSampleNumber(SampleNumberUtil.toDisplay(sample.getSampleNumber()));
                // Order date matching Dashboard backlog
                String orderDate = sample.getEnteredDateForDisplay();
                if (GenericValidator.isBlankOrNull(orderDate) && sample.getEnteredDate() != null) {
                    try {
                        orderDate = DateUtil.convertSqlDateToStringDate(sample.getEnteredDate());
                    } catch (Exception ignored) {
                    }
                }
                c.setOrderDate(orderDate != null ? orderDate : "");
                // Patient
                try {
                    Patient patient = sampleHumanService.getPatientForSample(sample);
                    if (patient != null) {
                        c.setPatientId(patient.getNationalId());
                        if (patient.getPerson() != null) {
                            String name = (nvl(patient.getPerson().getFirstName()) + " "
                                    + nvl(patient.getPerson().getLastName())).trim();
                            c.setPatientName(name);
                        }
                    }
                } catch (Exception pe) {
                    LogEvent.logWarn(this.getClass().getSimpleName(), "buildCandidateList",
                            "patient load failed for " + trimmed + ": " + pe.getMessage());
                }
                // Ordered tests
                try {
                    List<Analysis> analyses = analysisService.getAnalysesBySampleId(trimmed);
                    List<String> testNames = new ArrayList<>();
                    if (analyses != null) {
                        for (Analysis a : analyses) {
                            if (a != null && a.getTest() != null
                                    && !GenericValidator.isBlankOrNull(a.getTest().getName())) {
                                testNames.add(a.getTest().getName());
                            }
                        }
                    }
                    c.setOrderedTests(testNames);
                } catch (Exception ae) {
                    LogEvent.logWarn(this.getClass().getSimpleName(), "buildCandidateList",
                            "analysis load failed for " + trimmed + ": " + ae.getMessage());
                }
                list.add(c);
            } catch (Exception e) {
                LogEvent.logWarn(this.getClass().getSimpleName(), "buildCandidateList",
                        "skipping candidate id=" + trimmed + ": " + e.getMessage());
            }
        }
        return list;
    }

    private boolean isCandidateId(String candidateSampleIds, String sampleId) {
        if (GenericValidator.isBlankOrNull(candidateSampleIds) || GenericValidator.isBlankOrNull(sampleId))
            return false;
        for (String id : candidateSampleIds.split(",")) {
            if (sampleId.trim().equals(id.trim()))
                return true;
        }
        return false;
    }

    private String nvl(String s) {
        return s != null ? s : "";
    }
}
