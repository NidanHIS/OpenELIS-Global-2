package org.openelisglobal.common.rest.provider;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.openelisglobal.analysis.service.AnalysisService;
import org.openelisglobal.analysis.valueholder.Analysis;
import org.openelisglobal.common.rest.provider.bean.homedashboard.OrderDisplayBean;
import org.openelisglobal.common.services.IStatusService;
import org.openelisglobal.common.services.StatusService.AnalysisStatus;
import org.openelisglobal.patient.service.PatientService;
import org.openelisglobal.sample.valueholder.Sample;
import org.openelisglobal.samplehuman.service.SampleHumanService;
import org.openelisglobal.sampleitem.valueholder.SampleItem;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

@RunWith(MockitoJUnitRunner.class)
public class PatientDashBoardProviderTest {

    @Mock
    private AnalysisService analysisService;

    @Mock
    private IStatusService statusService;

    @Mock
    private SampleHumanService sampleHumanService;

    @Mock
    private PatientService patientService;

    @Mock
    private org.openelisglobal.dataexchange.service.order.ElectronicOrderService electronicOrderService;

    private PatientDashBoardProvider provider;

    @Before
    public void setUp() {
        provider = new PatientDashBoardProvider();
        ReflectionTestUtils.setField(provider, "analysisService", analysisService);
        ReflectionTestUtils.setField(provider, "iStatusService", statusService);
        ReflectionTestUtils.setField(provider, "sampleHumanService", sampleHumanService);
        ReflectionTestUtils.setField(provider, "patientService", patientService);
        ReflectionTestUtils.setField(provider, "electronicOrderService", electronicOrderService);

        when(statusService.getStatusID(AnalysisStatus.NotStarted)).thenReturn("4");
        when(statusService.getStatusID(AnalysisStatus.TechnicalAcceptance)).thenReturn("13");
        when(statusService.getStatusID(AnalysisStatus.Finalized)).thenReturn("6");
        org.mockito.Mockito.lenient().when(statusService.getStatusID(AnalysisStatus.SampleRejected)).thenReturn("9");
        org.mockito.Mockito.lenient()
                .when(statusService
                        .getStatusID(org.openelisglobal.common.services.StatusService.ExternalOrderStatus.Entered))
                .thenReturn("1");
        org.mockito.Mockito.lenient()
                .when(statusService.getStatusID(
                        org.openelisglobal.common.services.StatusService.ExternalOrderStatus.NonConforming))
                .thenReturn("2");
    }

    private Analysis makeAnalysis(String analysisId, String sampleId, String accession, String statusId) {
        Sample sample = new Sample();
        sample.setId(sampleId);
        sample.setAccessionNumber(accession);
        SampleItem si = new SampleItem();
        si.setSample(sample);
        Analysis a = new Analysis();
        a.setId(analysisId);
        a.setStatusId(statusId);
        a.setSampleItem(si);
        return a;
    }

    @Test
    public void getGroupedOrdersPaged_usesScopedQueryPreservesAccessionDescOrderAndCounts() {
        // Sample 200 (ACC-0002, finalized) should appear BEFORE Sample 100 (ACC-0001,
        // active)
        List<String> orderedSampleIds = Arrays.asList("200", "100");
        AnalysisService.PagedSampleIds pagedIds = new AnalysisService.PagedSampleIds(orderedSampleIds, 2L, 1, 10);
        when(analysisService.getPagedSampleIdsForStatuses(eq(Arrays.asList("4", "13", "6")), eq(1), eq(10), eq(null),
                eq(null), eq(null), eq(null))).thenReturn(pagedIds);

        Analysis aActive = makeAnalysis("1", "100", "ACC-0001", "4");
        Analysis aFinalized = makeAnalysis("2", "200", "ACC-0002", "6");
        when(analysisService.getAnalysesForSampleIdsAndStatusIds(eq(orderedSampleIds),
                eq(Arrays.asList("4", "13", "6")))).thenReturn(Arrays.asList(aActive, aFinalized));

        Map<String, Integer> counts = new HashMap<>();
        counts.put("100", 4);
        counts.put("200", 2);
        when(analysisService.getAnalysisCountBySampleIds(orderedSampleIds)).thenReturn(counts);

        ResponseEntity<PatientDashBoardProvider.PagedGroupedOrdersResponse> resp = provider.getGroupedOrdersPaged(1, 10,
                null, null, null);

        assertEquals(200, resp.getStatusCode().value());
        List<OrderDisplayBean> items = resp.getBody().getItems();
        assertEquals(2, items.size());
        // Order must match orderedSampleIds (200 then 100), NOT active-first
        assertEquals("ACC-0002", items.get(0).getLabNumber());
        assertTrue(items.get(0).isCompleted());
        assertEquals(2, items.get(0).getTestCount());

        assertEquals("ACC-0001", items.get(1).getLabNumber());
        assertFalse(items.get(1).isCompleted());
        assertEquals(4, items.get(1).getTestCount());

        verify(analysisService, never()).getAnalysesForStatusIds(anyList());
        verify(analysisService, never()).getAnalysesBySampleId(any());
    }

    @Test
    public void getValidationOrdersPaged_usesScopedQueryAndPreservesOrder() {
        List<String> orderedSampleIds = Arrays.asList("300", "200");
        AnalysisService.PagedSampleIds pagedIds = new AnalysisService.PagedSampleIds(orderedSampleIds, 2L, 1, 10);
        when(analysisService.getPagedSampleIdsForStatuses(eq(Collections.singletonList("13")), eq(1), eq(10), eq(null),
                eq(null), eq(null))).thenReturn(pagedIds);

        Analysis a1 = makeAnalysis("10", "200", "ACC-0002", "13");
        Analysis a2 = makeAnalysis("11", "300", "ACC-0003", "13");
        when(analysisService.getAnalysesForSampleIdsAndStatusIds(eq(orderedSampleIds),
                eq(Collections.singletonList("13")))).thenReturn(Arrays.asList(a1, a2));

        Map<String, Integer> counts = new HashMap<>();
        counts.put("200", 3);
        counts.put("300", 7);
        when(analysisService.getAnalysisCountBySampleIds(orderedSampleIds)).thenReturn(counts);

        ResponseEntity<PatientDashBoardProvider.PagedGroupedOrdersResponse> resp = provider.getValidationOrdersPaged(1,
                10, null, null, null);

        assertEquals(200, resp.getStatusCode().value());
        List<OrderDisplayBean> items = resp.getBody().getItems();
        assertEquals(2, items.size());
        assertEquals("ACC-0003", items.get(0).getLabNumber());
        assertEquals(7, items.get(0).getTestCount());
        assertEquals("ACC-0002", items.get(1).getLabNumber());
        assertEquals(3, items.get(1).getTestCount());

        verify(analysisService, never()).getAnalysesForStatusIds(anyList());
        verify(analysisService, never()).getAnalysesBySampleId(any());
    }

    @Test
    public void getGroupedOrdersPaged_parsesDateFromAndDateTo() {
        java.sql.Timestamp expectedFrom = java.sql.Timestamp.valueOf("2026-11-23 00:00:00");
        AnalysisService.PagedSampleIds emptyPage = new AnalysisService.PagedSampleIds(Collections.emptyList(), 0L, 1,
                10);
        when(analysisService.getPagedSampleIdsForStatuses(eq(Arrays.asList("4", "13", "6")), eq(2), eq(10),
                eq("ram sharma"), eq(expectedFrom), eq(null), eq(null))).thenReturn(emptyPage);

        ResponseEntity<PatientDashBoardProvider.PagedGroupedOrdersResponse> resp = provider.getGroupedOrdersPaged(2, 10,
                "ram sharma", "2026-11-23", null);

        assertEquals(200, resp.getStatusCode().value());
        // Today keeps all three statuses and no recently-finalized window
        verify(analysisService).getPagedSampleIdsForStatuses(eq(Arrays.asList("4", "13", "6")), eq(2), eq(10),
                eq("ram sharma"), eq(expectedFrom), eq(null), eq(null));
    }

    @Test
    public void getGroupedOrdersPaged_backlogListsOpenWorkPlusSamplesFinishedWithinSevenDays() {
        java.sql.Timestamp expectedTo = java.sql.Timestamp.valueOf("2026-11-23 00:00:00");
        java.sql.Timestamp expectedSince = java.sql.Timestamp.valueOf("2026-11-16 00:00:00");
        AnalysisService.PagedSampleIds emptyPage = new AnalysisService.PagedSampleIds(Collections.emptyList(), 0L, 1,
                10);
        when(analysisService.getPagedSampleIdsForStatuses(eq(Arrays.asList("4", "13")), eq(1), eq(10), eq(null),
                eq(null), eq(expectedTo), org.mockito.ArgumentMatchers.argThat(w -> w != null
                        && "6".equals(w.getFinalizedStatusId()) && expectedSince.equals(w.getReleasedOnOrAfter()))))
                .thenReturn(emptyPage);

        ResponseEntity<PatientDashBoardProvider.PagedGroupedOrdersResponse> resp = provider.getGroupedOrdersPaged(1, 10,
                null, null, "2026-11-23");

        assertEquals(200, resp.getStatusCode().value());
        assertEquals(0L, resp.getBody().getTotalCount());
    }

    @Test
    public void getWorkflowSummary_delegatesWithParsedDateBounds() {
        java.sql.Timestamp expectedTo = java.sql.Timestamp.valueOf("2026-11-23 00:00:00");
        AnalysisService.WorkflowSummary expected = new AnalysisService.WorkflowSummary(20L, 10L, 5L);
        java.sql.Timestamp expectedSince = java.sql.Timestamp.valueOf("2026-11-16 00:00:00");
        // Backlog summary uses the same sample set as the Backlog table
        when(analysisService.getWorkflowSummary(eq(Arrays.asList("4", "13")), eq("4"), eq("13"), eq(null),
                eq(expectedTo), org.mockito.ArgumentMatchers.argThat(w -> w != null
                        && "6".equals(w.getFinalizedStatusId()) && expectedSince.equals(w.getReleasedOnOrAfter()))))
                .thenReturn(expected);

        ResponseEntity<AnalysisService.WorkflowSummary> resp = provider.getWorkflowSummary(null, "2026-11-23");

        assertEquals(200, resp.getStatusCode().value());
        assertEquals(20L, resp.getBody().getPatientCount());
        assertEquals(10L, resp.getBody().getPendingResultCount());
        assertEquals(5L, resp.getBody().getPendingValidationCount());
    }

    @Test
    public void getDasBoardTiles_computesOnlyDisplayedCountsWithoutLoadingAnalyses() {
        when(analysisService.getCountOfAnalysesForStatusIds(Arrays.asList(4))).thenReturn(7);
        when(analysisService.getCountOfAnalysesForStatusIds(Arrays.asList(13))).thenReturn(3);
        when(analysisService.getCountOfAnalysisCompletedOnByStatusId(any(java.sql.Date.class), eq(Arrays.asList(6))))
                .thenReturn(11);

        org.openelisglobal.common.rest.provider.bean.homedashboard.DashBoardMetrics metrics = provider
                .getDasBoardTiles();

        assertEquals(Integer.valueOf(7), metrics.getOrdersInProgress());
        assertEquals(Integer.valueOf(3), metrics.getOrdersReadyForValidation());
        assertEquals(Integer.valueOf(11), metrics.getOrdersCompletedToday());
        // Fields no screen displays are not computed: they stay at their defaults and
        // no per-test entity loading or per-test "report printed?" lookups happen.
        assertEquals(Integer.valueOf(0), metrics.getUnPritendResults());
        assertEquals(Integer.valueOf(0), metrics.getDelayedTurnAround());
        assertEquals(0.0, metrics.getAverageTurnAroudTime(), 0.0);
        verify(analysisService, never()).getAnalysesCompletedOnByStatusId(any(java.sql.Date.class), any());
        verify(analysisService, never()).patientReportHasBeenDone(any());
    }
}
