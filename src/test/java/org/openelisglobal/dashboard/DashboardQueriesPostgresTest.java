package org.openelisglobal.dashboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.sql.Timestamp;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openelisglobal.BaseWebContextSensitiveTest;
import org.openelisglobal.analysis.dao.AnalysisDAO;
import org.openelisglobal.analysis.service.AnalysisService;
import org.openelisglobal.common.provider.query.PatientSearchResults;
import org.openelisglobal.dataexchange.externalorders.dao.IncomingOrderDAO;
import org.openelisglobal.sample.dao.SearchResultsDAO;
import org.openelisglobal.search.service.SearchResultsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs the home-dashboard and navbar search SQL against a real PostgreSQL
 * (Testcontainers), so SQL-level defects - duplicate column aliases, LIKE
 * escaping, middle-name matching - are caught here instead of in production.
 *
 * <p>
 * Isolation: every row uses IDs >= 990000 and is deleted in {@link #cleanUp()}.
 * Dashboard queries are filtered by this test's own status IDs, and
 * incoming-order queries by a 2001 date window, so rows from other tests cannot
 * influence the assertions.
 */
public class DashboardQueriesPostgresTest extends BaseWebContextSensitiveTest {

    private static final String NOT_STARTED = "990004";
    private static final String TECH_ACCEPT = "990015";
    private static final String FINALIZED = "990006";
    private static final List<String> STATUS_IDS = Arrays.asList(NOT_STARTED, TECH_ACCEPT, FINALIZED);

    private static final Timestamp DAY_START = Timestamp.valueOf("2001-01-10 00:00:00");
    private static final Timestamp NEXT_DAY = Timestamp.valueOf("2001-01-11 00:00:00");

    // Backlog = open work + samples finished within 7 days before DAY_START
    private static final List<String> OPEN_WORK = Arrays.asList(NOT_STARTED, TECH_ACCEPT);
    private static final AnalysisService.FinalizedSince FINISHED_LAST_7_DAYS = new AnalysisService.FinalizedSince(
            FINALIZED, Timestamp.valueOf("2001-01-03 00:00:00"));

    @Autowired
    private DataSource dataSource;

    @Autowired
    private AnalysisDAO analysisDAO;

    @Autowired
    private IncomingOrderDAO incomingOrderDAO;

    @Autowired
    private SearchResultsDAO searchResultsDAO;

    @Autowired
    private SearchResultsService searchResultsService;

    private JdbcTemplate jdbc;

    @Before
    public void seed() {
        jdbc = new JdbcTemplate(dataSource);
        cleanUp();
        int subjectType = identityTypeId("SUBJECT");
        int guidType = identityTypeId("GUID");

        for (String[] s : new String[][] { { NOT_STARTED, "4" }, { TECH_ACCEPT, "15" }, { FINALIZED, "6" } }) {
            jdbc.update(
                    "INSERT INTO status_of_sample (id, code, status_type, name, description, is_active)"
                            + " VALUES (?, ?, 'ANALYSIS', ?, 'dashboard query test', 'Y')",
                    Integer.parseInt(s[0]), Integer.parseInt(s[1]), "DQT-" + s[0]);
        }
        jdbc.update("INSERT INTO test (id, name, description, guid, is_active)"
                + " VALUES (990001, 'DQT test', 'DQT test (dashboard query test)', 'dqt-guid-990001', 'Y')");

        // 990001: Ram Bahadur Thapa (has middle name)
        // 990002: Wild_Card Person (literal underscore in the name)
        // 990003: Sita Shrestha, merged into 990004 Sushmita Thapa
        insertPatient(990001, "Ram", "Bahadur", "Thapa", "DQT-NID-1", null, null);
        insertPatient(990002, "Wild_Card", null, "Person", "DQT-NID-2", null, null);
        insertPatient(990004, "Sushmita", null, "Thapa", "DQT-NID-4", null, null);
        insertPatient(990003, "Sita", null, "Shrestha", "DQT-NID-3", 990004, Timestamp.valueOf("2001-01-01 00:00:00"));
        for (int p : new int[] { 990001, 990002, 990003, 990004 }) {
            jdbc.update("INSERT INTO patient_identity (id, identity_type_id, patient_id, identity_data)"
                    + " VALUES (?, ?, ?, ?)", p, subjectType, p, "DQT-SUB-" + p);
            jdbc.update("INSERT INTO patient_identity (id, identity_type_id, patient_id, identity_data)"
                    + " VALUES (?, ?, ?, ?)", p + 100, guidType, p, "dqt-patient-guid-" + p);
        }

        // Sample 990001 (Ram, on DAY_START): 2 not started + 1 awaiting validation
        insertSample(990001, 990001, "DQT0000000000000001", Timestamp.valueOf("2001-01-10 09:00:00"));
        insertAnalysis(990001, 990001, NOT_STARTED);
        insertAnalysis(990002, 990001, NOT_STARTED);
        insertAnalysis(990003, 990001, TECH_ACCEPT);
        // Sample 990002 (Wild_Card, on DAY_START): 1 finalized
        insertSample(990002, 990002, "DQT0000000000000002", Timestamp.valueOf("2001-01-10 11:00:00"));
        insertAnalysis(990004, 990002, FINALIZED);
        // Sample 990003 (Ram, the day before): 1 awaiting validation - backlog only
        insertSample(990003, 990001, "DQT0000000000000003", Timestamp.valueOf("2001-01-09 10:00:00"));
        insertAnalysis(990005, 990003, TECH_ACCEPT);
        // Sample 990004 (Sushmita, received 2001-01-05): fully finished, released
        // 2001-01-08 - inside the 7-day window, so it stays in Backlog
        insertSample(990004, 990004, "DQT0000000000000004", Timestamp.valueOf("2001-01-05 10:00:00"));
        insertAnalysis(990006, 990004, FINALIZED, Timestamp.valueOf("2001-01-08 00:00:00"));
        // Sample 990005 (Sushmita, received 2000-12-01): fully finished, released
        // 2000-12-20 - outside the window, so it drops off Backlog (row untouched)
        insertSample(990005, 990004, "DQT0000000000000005", Timestamp.valueOf("2000-12-01 10:00:00"));
        insertAnalysis(990007, 990005, FINALIZED, Timestamp.valueOf("2000-12-20 00:00:00"));

        insertIncomingOrder(990001, "DQT-ORD-1", "dqt-patient-guid-990001", Timestamp.valueOf("2001-01-10 08:00:00"));
        insertIncomingOrder(990002, "DQT-ORD-2", "dqt-patient-guid-990002", Timestamp.valueOf("2001-01-10 08:30:00"));
    }

    @After
    public void cleanUp() {
        if (jdbc == null) {
            jdbc = new JdbcTemplate(dataSource);
        }
        jdbc.update("DELETE FROM incoming_orders WHERE id >= 990000");
        jdbc.update("DELETE FROM analysis WHERE id >= 990000");
        jdbc.update("DELETE FROM sample_human WHERE id >= 990000");
        jdbc.update("DELETE FROM sample_item WHERE id >= 990000");
        jdbc.update("DELETE FROM sample WHERE id >= 990000");
        jdbc.update("DELETE FROM patient_identity WHERE id >= 990000");
        // chk_patient_merge_consistency requires the three merge columns to change
        // together
        jdbc.update("UPDATE patient SET is_merged = false, merged_into_patient_id = NULL, merge_date = NULL"
                + " WHERE id >= 990000");
        jdbc.update("DELETE FROM patient WHERE id >= 990000");
        jdbc.update("DELETE FROM person WHERE id >= 990000");
        jdbc.update("DELETE FROM test WHERE id >= 990000");
        jdbc.update("DELETE FROM status_of_sample WHERE id >= 990000");
    }

    // ---- workflow summary (the endpoint behind the dashboard summary pills)

    @Test
    public void workflowSummary_executesOnPostgresAndCountsTodayOnly() {
        AnalysisService.WorkflowSummary today = analysisDAO.getWorkflowSummary(STATUS_IDS, NOT_STARTED, TECH_ACCEPT,
                DAY_START, NEXT_DAY);

        assertEquals(2L, today.getPatientCount());
        assertEquals(2L, today.getPendingResultCount());
        assertEquals(1L, today.getPendingValidationCount());
    }

    @Test
    public void workflowSummary_backlogCountsOpenWorkAndRecentlyFinishedOnly() {
        AnalysisService.WorkflowSummary backlog = analysisDAO.getWorkflowSummary(OPEN_WORK, NOT_STARTED, TECH_ACCEPT,
                null, DAY_START, FINISHED_LAST_7_DAYS);

        // Ram (open work on 990003) + Sushmita (990004 finished inside the window)
        assertEquals(2L, backlog.getPatientCount());
        assertEquals(0L, backlog.getPendingResultCount());
        assertEquals(1L, backlog.getPendingValidationCount());
    }

    // ---- Backlog retention rule (right panel table)

    @Test
    public void backlog_keepsOpenWorkAndSamplesFinishedWithinWindow_dropsOlderFinished() {
        List<String> ids = analysisDAO.getPagedDistinctSampleIdsForStatuses(OPEN_WORK, 0, 10, null, null, DAY_START,
                FINISHED_LAST_7_DAYS);

        assertEquals(Arrays.asList("990004", "990003"), ids);
        assertEquals(2L,
                analysisDAO.countDistinctSamplesForStatuses(OPEN_WORK, null, null, DAY_START, FINISHED_LAST_7_DAYS));
    }

    @Test
    public void backlog_finishedSampleOutsideWindowIsStillInDatabaseAndInUnfilteredQuery() {
        // Not deleted or changed: the all-status query (no window) still finds it
        assertEquals(3L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, null, null, DAY_START));
        assertEquals(Integer.valueOf(1),
                jdbc.queryForObject("SELECT COUNT(*) FROM sample WHERE id = 990005", Integer.class));
    }

    @Test
    public void today_isUnaffectedByTheBacklogRule() {
        List<String> ids = analysisDAO.getPagedDistinctSampleIdsForStatuses(STATUS_IDS, 0, 10, null, DAY_START,
                NEXT_DAY, null);

        assertEquals(Arrays.asList("990002", "990001"), ids);
    }

    // ---- right panel search

    @Test
    public void dashboardSearch_matchesFullNameWithMiddleNameInEitherOrder() {
        assertEquals(2L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "Ram Bahadur Thapa", null, null));
        assertEquals(2L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "thapa ram bahadur", null, null));
        assertEquals(2L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "ram thapa", null, null));
        assertEquals(2L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "bahadur", null, null));
        assertEquals(2L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "  Ram   Bahadur  ", null, null));
    }

    @Test
    public void dashboardSearch_treatsPercentAndUnderscoreLiterally() {
        assertEquals(0L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "%", null, null));
        assertEquals(1L, analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "_", null, null));
        List<String> ids = analysisDAO.getPagedDistinctSampleIdsForStatuses(STATUS_IDS, 0, 10, "_", null, null);
        assertEquals(Arrays.asList("990002"), ids);
    }

    @Test
    public void dashboardSearch_dashedAccessionStillMatches() {
        assertEquals(1L,
                analysisDAO.countDistinctSamplesForStatuses(STATUS_IDS, "DQT-0000000000000002", DAY_START, NEXT_DAY));
    }

    // ---- left panel (incoming orders) search

    @Test
    public void incomingOrderSearch_matchesMiddleNameAndEscapesWildcards() {
        assertEquals(1L, incomingOrderDAO.countOrders(DAY_START, NEXT_DAY, "ram bahadur thapa"));
        assertEquals(1L, incomingOrderDAO.countOrders(DAY_START, NEXT_DAY, "DQT-SUB-990001"));
        assertEquals(1L, incomingOrderDAO.countOrders(DAY_START, NEXT_DAY, "dqt-ord-2"));
        assertEquals(0L, incomingOrderDAO.countOrders(DAY_START, NEXT_DAY, "%"));
        assertEquals(1L, incomingOrderDAO.countOrders(DAY_START, NEXT_DAY, "_"));
        assertEquals(2L, incomingOrderDAO.countOrders(DAY_START, NEXT_DAY, null));
        assertEquals("DQT-ORD-1",
                incomingOrderDAO.getPagedOrders(DAY_START, NEXT_DAY, "bahadur", 0, 10).get(0).getExternalOrderNumber());
    }

    // ---- navbar quick search

    @Test
    public void quickSearchDao_matchesMiddleNameAndEscapesWildcards() {
        assertTrue(patientIds(searchResultsDAO.quickSearch("Ram Bahadur Thapa", 51)).contains("990001"));
        List<String> underscore = patientIds(searchResultsDAO.quickSearch("_", 51));
        assertTrue(underscore.contains("990002"));
        assertFalse(underscore.contains("990001"));
        assertFalse(patientIds(searchResultsDAO.quickSearch("%", 51)).contains("990001"));
    }

    @Test
    public void quickSearchDao_findsPatientByFullLabNumberAsStoredTypedOrDashed() {
        assertTrue(patientIds(searchResultsDAO.quickSearch("DQT0000000000000003", 51)).contains("990001"));
        assertTrue(patientIds(searchResultsDAO.quickSearch("dqt0000000000000003", 51)).contains("990001"));
        assertTrue(patientIds(searchResultsDAO.quickSearch("DQT-0000000000000003", 51)).contains("990001"));
        assertTrue(patientIds(searchResultsDAO.quickSearch("DQT0000000000000002", 51)).contains("990002"));
    }

    @Test
    public void quickSearchDao_partialLabNumberDoesNotMatch() {
        List<String> partial = patientIds(searchResultsDAO.quickSearch("0000000000000003", 51));
        assertFalse(partial.contains("990001"));
        assertFalse(patientIds(searchResultsDAO.quickSearch("DQT000000000000000", 51)).contains("990001"));
    }

    @Test
    public void quickSearchService_fullLabNumberReturnsTheSampleOwner() {
        List<String> ids = patientIds(searchResultsService.quickSearch("DQT0000000000000004", 20).getItems());

        assertEquals(Arrays.asList("990004"), ids);
    }

    @Test
    public void quickSearchService_nameMatchShowsMergedPatientItself() {
        List<String> ids = patientIds(searchResultsService.quickSearch("Sita Shrestha", 20).getItems());

        assertTrue(ids.contains("990003"));
        assertFalse(ids.contains("990004"));
    }

    @Test
    public void quickSearchService_identifierMatchRedirectsMergedPatientToPrimary() {
        List<String> ids = patientIds(searchResultsService.quickSearch("DQT-NID-3", 20).getItems());

        assertEquals(Arrays.asList("990004"), ids);
    }

    // ---- helpers

    private int identityTypeId(String type) {
        return jdbc.queryForObject("SELECT id FROM patient_identity_type WHERE identity_type = ?", Integer.class, type);
    }

    private void insertPatient(int id, String first, String middle, String last, String nationalId, Integer mergedInto,
            Timestamp mergeDate) {
        jdbc.update("INSERT INTO person (id, first_name, middle_name, last_name) VALUES (?, ?, ?, ?)", id, first,
                middle, last);
        jdbc.update("INSERT INTO patient (id, person_id, national_id, is_merged, merged_into_patient_id, merge_date)"
                + " VALUES (?, ?, ?, ?, ?, ?)", id, id, nationalId, mergedInto != null, mergedInto, mergeDate);
    }

    private void insertSample(int id, int patientId, String accession, Timestamp received) {
        jdbc.update("INSERT INTO sample (id, accession_number, entered_date, received_date, domain)"
                + " VALUES (?, ?, ?, ?, 'H')", id, accession, received, received);
        jdbc.update("INSERT INTO sample_item (id, sort_order, samp_id, status_id) VALUES (?, 1, ?, 1)", id, id);
        jdbc.update("INSERT INTO sample_human (id, samp_id, patient_id) VALUES (?, ?, ?)", id, id, patientId);
    }

    private void insertAnalysis(int id, int sampleItemId, String statusId) {
        insertAnalysis(id, sampleItemId, statusId, null);
    }

    private void insertAnalysis(int id, int sampleItemId, String statusId, Timestamp releasedDate) {
        jdbc.update(
                "INSERT INTO analysis (id, sampitem_id, test_id, status_id, analysis_type, released_date)"
                        + " VALUES (?, ?, 990001, ?, 'MANUAL', ?)",
                id, sampleItemId, Integer.parseInt(statusId), releasedDate);
    }

    private void insertIncomingOrder(int id, String externalOrderNumber, String patientGuid, Timestamp received) {
        jdbc.update(
                "INSERT INTO incoming_orders (id, external_order_number, patient_guid, payload,"
                        + " received_timestamp) VALUES (?, ?, ?, '{}', ?)",
                id, externalOrderNumber, patientGuid, received);
    }

    private static List<String> patientIds(List<PatientSearchResults> results) {
        return results.stream().map(PatientSearchResults::getPatientID).collect(Collectors.toList());
    }
}
