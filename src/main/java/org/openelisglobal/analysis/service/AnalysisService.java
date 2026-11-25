package org.openelisglobal.analysis.service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.openelisglobal.analysis.valueholder.Analysis;
import org.openelisglobal.common.service.BaseObjectService;
import org.openelisglobal.panel.valueholder.Panel;
import org.openelisglobal.result.valueholder.Result;
import org.openelisglobal.sample.valueholder.OrderPriority;
import org.openelisglobal.sample.valueholder.Sample;
import org.openelisglobal.sampleitem.valueholder.SampleItem;
import org.openelisglobal.test.valueholder.Test;
import org.openelisglobal.test.valueholder.TestSection;
import org.openelisglobal.typeofsample.valueholder.TypeOfSample;

public interface AnalysisService extends BaseObjectService<Analysis, String> {
    void getData(Analysis analysis);

    Analysis getAnalysisById(String analysisId);

    List<Analysis> getAnalysisByTestDescriptionAndCompletedDateRange(List<String> descriptions, Date sqlDayOne,
            Date sqlDayTwo);

    List<Analysis> getMaxRevisionPendingAnalysesReadyForReportPreviewBySample(Sample sample);

    List<Analysis> getMaxRevisionAnalysesReadyForReportPreviewBySample(List<String> accessionNumbers);

    List<Analysis> getMaxRevisionPendingAnalysesReadyToBeReportedBySample(Sample sample);

    List<Analysis> getAnalysesBySampleIdExcludedByStatusId(String id, Set<Integer> statusIds);

    List<Analysis> getAnalysisStartedOrCompletedInDateRange(Date lowDate, Date highDate);

    List<Analysis> getAnalysisByTestIdAndTestSectionIdsAndStartedInDateRange(Date lowDate, Date highDate, String testId,
            List<Integer> testScectionIds);

    List<Analysis> getAllAnalysisByTestSectionAndStatus(String testSectionId, List<Integer> analysisStatusList,
            List<Integer> sampleStatusList);

    List<Analysis> getAllAnalysisByTestSectionAndStatus(String testSectionId, List<Integer> statusIdList,
            boolean sortedByDateAndAccession);

    List<Analysis> getMaxRevisionAnalysesBySampleIncludeCanceled(SampleItem sampleItem);

    List<Analysis> getAnalysisByTestNamesAndCompletedDateRange(List<String> testNames, Date lowDate, Date highDate);

    List<Analysis> getAnalysesBySampleIdTestIdAndStatusId(List<Integer> sampleIdList, List<Integer> testIdList,
            List<Integer> statusIdList);

    List<Analysis> getMaxRevisionParentTestAnalysesBySample(SampleItem sampleItem);

    List<Analysis> getAnalysesBySampleItemsExcludingByStatusIds(SampleItem sampleItem, Set<Integer> statusIds);

    List<Analysis> getAnalysisStartedOnRangeByStatusId(Date lowDate, Date highDate, String statusID);

    List<Analysis> getRevisionHistoryOfAnalysesBySample(SampleItem sampleItem);

    List<Analysis> getAnalysisCollectedOnExcludedByStatusId(Date collectionDate, Set<Integer> statusIds);

    Analysis getPreviousAnalysisForAmendedAnalysis(Analysis analysis);

    List<Analysis> getAllAnalysisByTestSectionAndExcludedStatus(String testSectionId, List<Integer> statusIdList);

    List<Analysis> getAnalysesBySampleStatusIdExcludingByStatusId(String statusId, Set<Integer> statusIds);

    List<Analysis> getAnalysesBySampleItemIdAndStatusId(String sampleItemId, String statusId);

    List<Analysis> getAnalysisStartedOnExcludedByStatusId(Date collectionDate, Set<Integer> statusIds);

    int getCountOfAnalysisStartedOnExcludedByStatusId(Date collectionDate, Set<Integer> statusIds);

    List<Analysis> getAnalysisByTestSectionAndCompletedDateRange(String sectionID, Date lowDate, Date highDate);

    List<Analysis> getMaxRevisionAnalysesReadyToBeReported();

    void getMaxRevisionAnalysisBySampleAndTest(Analysis analysis);

    List<Analysis> getAllAnalysisByTestAndExcludedStatus(String testId, List<Integer> statusIdList);

    List<Analysis> getAnalysesAlreadyReportedBySample(Sample sample);

    List<Analysis> getRevisionHistoryOfAnalysesBySampleAndTest(SampleItem sampleItem, Test test,
            boolean includeLatestRevision);

    List<Analysis> getAnalysesBySampleStatusId(String statusId);

    List<Analysis> getAnalysisEnteredAfterDate(Timestamp latestCollectionDate);

    List<Analysis> getAnalysesBySampleIdAndStatusId(String id, Set<Integer> analysisStatusIds);

    List<Analysis> getAnalysesByPriorityAndStatusId(OrderPriority priority, List<Integer> analysisStatusIds);

    List<Analysis> getAnalysisStartedOn(Date collectionDate);

    List<Analysis> getMaxRevisionAnalysesBySample(SampleItem sampleItem);

    List<Analysis> getAllChildAnalysesByResult(Result result);

    List<Analysis> getAnalysesBySampleId(String id);

    List<Analysis> getAnalysesReadyToBeReported();

    List<Analysis> getAnalysisBySampleAndTestIds(String sampleKey, List<Integer> testIds);

    List<Analysis> getAnalysisCompleteInRange(Timestamp lowDate, Timestamp highDate);

    List<Analysis> getAnalysesForStatusId(String statusId);

    List<Analysis> getAnalysesForStatusIds(List<String> statusIds);

    int getCountOfAnalysesForStatusIds(List<Integer> statusIdList);

    List<Analysis> getAllMaxRevisionAnalysesPerTest(Test test);

    List<Analysis> getAnalysisByAccessionAndTestId(String accessionNumber, String testId);

    List<Analysis> getAnalysisCollectedOn(Date collectionDate);

    List<Analysis> getAllAnalysisByTestAndStatus(String testId, List<Integer> statusIdList);

    List<Analysis> getAnalysesBySampleItem(SampleItem sampleItem);

    List<Analysis> getAllAnalysisByTestsAndStatus(List<String> testIdList, List<Integer> statusIdList);

    Analysis buildAnalysis(Test test, SampleItem sampleItem);

    void updateAnalysises(List<Analysis> cancelAnalysis, List<Analysis> newAnalysis, String sysUserId);

    void updateAllNoAuditTrail(List<Analysis> updatedAnalysis);

    void updateNoAuditTrail(Analysis analysis);

    String getTestDisplayName(Analysis analysis);

    String getCompletedDateForDisplay(Analysis analysis);

    String getAnalysisType(Analysis analysis);

    String getJSONMultiSelectResults(Analysis analysis);

    String getCSVMultiselectResults(Analysis analysis);

    Result getQuantifiedResult(Analysis analysis);

    String getStatusId(Analysis analysis);

    Boolean getTriggeredReflex(Analysis analysis);

    boolean resultIsConclusion(Result currentResult, Analysis analysis);

    boolean isParentNonConforming(Analysis analysis);

    Test getTest(Analysis analysis);

    List<Result> getResults(Analysis analysis);

    boolean hasBeenCorrectedSinceLastPatientReport(Analysis analysis);

    boolean patientReportHasBeenDone(Analysis analysis);

    String getNotesAsString(Analysis analysis, boolean prefixType, boolean prefixTimestamp, String noteSeparator,
            boolean excludeExternPrefix);

    String getOrderAccessionNumber(Analysis analysis);

    TypeOfSample getTypeOfSample(Analysis analysis);

    Panel getPanel(Analysis analysis);

    TestSection getTestSection(Analysis analysis);

    List<Analysis> getAllAnalysisByTestsAndStatus(List<Integer> list, List<Integer> analysisStatusList,
            List<Integer> sampleStatusList);

    List<Analysis> get(List<String> value);

    List<Analysis> getAllAnalysisByTestsAndStatusAndCompletedDateRange(List<Integer> nfsTestIdList,
            List<Integer> analysisStatusList, List<Integer> sampleStatusList, Date lowDate, Date highDate);

    List<Analysis> getPageAnalysisByTestSectionAndStatus(String testSectionId, List<Integer> analysisStatusList,
            List<Integer> sampleStatusList);

    int getCountAnalysisByTestSectionAndStatus(String testSectionId, List<Integer> analysisStatusList,
            List<Integer> sampleStatusList);

    List<Analysis> getPageAnalysisByTestSectionAndStatus(String sectionId, List<Integer> statusList,
            boolean sortedByDateAndAccession);

    List<Analysis> getPageAnalysisAtAccessionNumberAndStatus(String accessionNumber, List<Integer> statusList,
            boolean sortedByDateAndAccession);

    int getCountAnalysisByTestSectionAndStatus(String sectionId, List<Integer> statusList);

    int getCountAnalysisByStatusFromAccession(List<Integer> analysisStatusList, List<Integer> sampleStatusList,
            String accessionNumber);

    List<Analysis> getPageAnalysisByStatusFromAccession(List<Integer> analysisStatusList,
            List<Integer> sampleStatusList, String accessionNumber);

    List<Analysis> getPageAnalysisByStatusFromAccession(List<Integer> analysisStatusList,
            List<Integer> sampleStatusList, String accessionNumber, String upperRangeAccessionNumber, boolean doRange,
            boolean finished);

    List<Analysis> getAnalysisForSiteBetweenResultDates(String referringSiteId, LocalDate lowerDate,
            LocalDate upperDate);

    List<Analysis> getStudyAnalysisForSiteBetweenResultDates(String referringSiteId, LocalDate lowerDate,
            LocalDate upperDate);

    List<Analysis> getAnalysesCompletedOnByStatusId(Date completedDate, String statusId);

    List<Analysis> getAnalysesResultEnteredOnExcludedByStatusId(Date completedDate, Set<Integer> statusIds);

    int getCountOfAnalysisCompletedOnByStatusId(Date completedDate, List<Integer> statusIds);

    int getCountOfAnalysisStartedOnByStatusId(Date startedDate, List<Integer> statusIds);

    String getMethodId(Analysis analysis);

    /**
     * Find an analysis by sample item ID and test ID.
     *
     * <p>
     * Used for duplicate detection when adding tests to sample items. Returns the
     * analysis if a matching test already exists for the sample item, or null if no
     * such analysis exists.
     *
     * <p>
     * Related: Feature 001-sample-management, User Story 2 (Add Tests)
     *
     * @param sampleItemId the sample item ID
     * @param testId       the test ID
     * @return the existing Analysis or null if not found
     */
    Analysis getAnalysisBySampleItemAndTest(String sampleItemId, String testId);

    /**
     * Returns a page of distinct sample IDs and the total count of distinct samples
     * that have at least one analysis with one of the given status IDs.
     *
     * <p>
     * Used by the dashboard "Samples Collected / On Going Orders" right panel to
     * drive true DB-level pagination. The caller is responsible for building the
     * {@link org.openelisglobal.common.rest.provider.bean.homedashboard.OrderDisplayBean}
     * list from the returned sample IDs.
     *
     * @param statusIds list of analysis status ID strings
     * @param page      1-based page number (clamped to &ge;1)
     * @param pageSize  records per page (clamped to 1–100)
     * @param search    optional search term; when non-null/non-blank, filters by
     *                  accession number, patient national ID, last name, or first
     *                  name
     * @return immutable result wrapper with sample IDs, total count, and paging
     *         metadata
     */
    PagedSampleIds getPagedSampleIdsForStatuses(List<String> statusIds, int page, int pageSize, String search);

    PagedSampleIds getPagedSampleIdsForStatuses(List<String> statusIds, int page, int pageSize, String search,
            Timestamp dateFrom, Timestamp dateTo);

    /**
     * As above, but a sample also qualifies when one of its analyses is in
     * {@code recentlyFinalized}'s status and was released on/after its date. A null
     * window behaves exactly like the overload without it.
     */
    PagedSampleIds getPagedSampleIdsForStatuses(List<String> statusIds, int page, int pageSize, String search,
            Timestamp dateFrom, Timestamp dateTo, FinalizedSince recentlyFinalized);

    List<Analysis> getAnalysesForSampleIdsAndStatusIds(List<String> sampleIds, List<String> statusIds);

    java.util.Map<String, Integer> getAnalysisCountBySampleIds(List<String> sampleIds);

    WorkflowSummary getWorkflowSummary(List<String> statusIds, String notStartedStatusId, String techAcceptanceStatusId,
            Timestamp dateFrom, Timestamp dateTo);

    /** As above, with the same optional recently-finalized window. */
    WorkflowSummary getWorkflowSummary(List<String> statusIds, String notStartedStatusId, String techAcceptanceStatusId,
            Timestamp dateFrom, Timestamp dateTo, FinalizedSince recentlyFinalized);

    /**
     * "Also include analyses in this (finalized) status released on or after this
     * moment." Used by the home dashboard Backlog so a fully finished sample stays
     * visible for a short retention window instead of forever.
     */
    final class FinalizedSince {
        private final String finalizedStatusId;
        private final Timestamp releasedOnOrAfter;

        public FinalizedSince(String finalizedStatusId, Timestamp releasedOnOrAfter) {
            this.finalizedStatusId = finalizedStatusId;
            this.releasedOnOrAfter = releasedOnOrAfter;
        }

        public String getFinalizedStatusId() {
            return finalizedStatusId;
        }

        public Timestamp getReleasedOnOrAfter() {
            return releasedOnOrAfter;
        }
    }

    /**
     * Home dashboard summary pills: only the counts the dashboard displays.
     */
    final class WorkflowSummary {
        private final long patientCount;
        private final long pendingResultCount;
        private final long pendingValidationCount;

        public WorkflowSummary(long patientCount, long pendingResultCount, long pendingValidationCount) {
            this.patientCount = patientCount;
            this.pendingResultCount = pendingResultCount;
            this.pendingValidationCount = pendingValidationCount;
        }

        public long getPatientCount() {
            return patientCount;
        }

        public long getPendingResultCount() {
            return pendingResultCount;
        }

        public long getPendingValidationCount() {
            return pendingValidationCount;
        }
    }

    /**
     * Immutable result wrapper returned by {@link #getPagedSampleIdsForStatuses}.
     *
     * <p>
     * Mirrors the pattern of {@code IncomingOrderService.PagedIncomingOrders}.
     */
    final class PagedSampleIds {
        private final List<String> sampleIds;
        private final long totalCount;
        private final int page;
        private final int pageSize;
        private final int totalPages;

        public PagedSampleIds(List<String> sampleIds, long totalCount, int page, int pageSize) {
            this.sampleIds = sampleIds;
            this.totalCount = totalCount;
            this.page = page;
            this.pageSize = pageSize;
            this.totalPages = pageSize > 0 ? (int) Math.ceil((double) totalCount / pageSize) : 0;
        }

        public List<String> getSampleIds() {
            return sampleIds;
        }

        public long getTotalCount() {
            return totalCount;
        }

        public int getPage() {
            return page;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getTotalPages() {
            return totalPages;
        }
    }
}
