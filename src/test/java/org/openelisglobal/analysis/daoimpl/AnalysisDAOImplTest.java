package org.openelisglobal.analysis.daoimpl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManager;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.hibernate.Session;
import org.hibernate.query.Query;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.openelisglobal.analysis.valueholder.Analysis;
import org.springframework.test.util.ReflectionTestUtils;

@RunWith(MockitoJUnitRunner.class)
public class AnalysisDAOImplTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private Session session;

    private AnalysisDAOImpl dao;

    @Before
    public void setUp() {
        dao = new AnalysisDAOImpl();
        ReflectionTestUtils.setField(dao, "entityManager", entityManager);
    }

    @Test
    public void getAnalysesForSampleIdsAndStatusIds_emptyInputs_returnsEmptyWithoutQuery() {
        assertTrue(dao.getAnalysesForSampleIdsAndStatusIds(Collections.emptyList(), Arrays.asList("1")).isEmpty());
        assertTrue(dao.getAnalysesForSampleIdsAndStatusIds(Arrays.asList("10"), Collections.emptyList()).isEmpty());
        assertTrue(dao.getAnalysesForSampleIdsAndStatusIds(null, Arrays.asList("1")).isEmpty());
        assertTrue(dao.getAnalysesForSampleIdsAndStatusIds(Arrays.asList("10"), null).isEmpty());
        verify(entityManager, never()).unwrap(Session.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void getAnalysesForSampleIdsAndStatusIds_bindsIntegerListsAndReturnsResults() {
        Query<Analysis> query = mock(Query.class);
        Analysis a1 = new Analysis();
        a1.setId("101");
        when(entityManager.unwrap(Session.class)).thenReturn(session);
        when(session.createQuery(
                eq("from Analysis a where a.sampleItem.sample.id in (:sampleIds) and a.statusId in (:statusIds)"),
                eq(Analysis.class))).thenReturn(query);
        when(query.list()).thenReturn(Collections.singletonList(a1));

        List<Analysis> result = dao.getAnalysesForSampleIdsAndStatusIds(Arrays.asList("10", "20"),
                Arrays.asList("4", "6"));

        assertEquals(1, result.size());
        assertEquals("101", result.get(0).getId());
        verify(query).setParameterList("sampleIds", Arrays.asList(10, 20));
        verify(query).setParameterList("statusIds", Arrays.asList(4, 6));
    }

    @Test
    public void getAnalysisCountBySampleIds_emptyInput_returnsEmptyMapWithoutQuery() {
        assertTrue(dao.getAnalysisCountBySampleIds(Collections.emptyList()).isEmpty());
        assertTrue(dao.getAnalysisCountBySampleIds(null).isEmpty());
        verify(entityManager, never()).createNativeQuery(anyString());
    }

    @Test
    public void getAnalysisCountBySampleIds_returnsGroupedCountsMap() {
        jakarta.persistence.Query nativeQuery = mock(jakarta.persistence.Query.class);
        when(entityManager.createNativeQuery(anyString())).thenReturn(nativeQuery);
        when(nativeQuery.setParameter(eq("sampleIds"), eq(Arrays.asList(10, 20)))).thenReturn(nativeQuery);
        when(nativeQuery.getResultList()).thenReturn(Arrays.asList(new Object[] { 10, 3L }, new Object[] { 20, 5L }));

        Map<String, Integer> counts = dao.getAnalysisCountBySampleIds(Arrays.asList("10", "20"));

        assertEquals(2, counts.size());
        assertEquals(Integer.valueOf(3), counts.get("10"));
        assertEquals(Integer.valueOf(5), counts.get("20"));
    }

    @Test
    public void getPagedDistinctSampleIdsForStatuses_appliesDateAndFullNameAndDashedLabNumberFilters() {
        jakarta.persistence.Query nativeQuery = mock(jakarta.persistence.Query.class);
        org.mockito.ArgumentCaptor<String> sqlCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        when(entityManager.createNativeQuery(sqlCaptor.capture())).thenReturn(nativeQuery);
        when(nativeQuery.setFirstResult(0)).thenReturn(nativeQuery);
        when(nativeQuery.setMaxResults(10)).thenReturn(nativeQuery);
        when(nativeQuery.getResultList()).thenReturn(Arrays.asList(101, 102));

        java.sql.Timestamp from = java.sql.Timestamp.valueOf("2026-11-23 00:00:00");
        java.sql.Timestamp to = java.sql.Timestamp.valueOf("2026-11-24 00:00:00");

        List<String> ids = dao.getPagedDistinctSampleIdsForStatuses(Arrays.asList("4", "6"), 0, 10, "DEV01-26-0001",
                from, to);

        assertEquals(Arrays.asList("101", "102"), ids);
        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("s.received_date >= :dateFrom"));
        assertTrue(sql.contains("s.received_date < :dateTo"));
        assertTrue(sql.contains("replace(lower(s.accession_number), '-', '') LIKE :accSearch"));
        assertTrue(sql.contains("coalesce(per.first_name, '') || ' ' || coalesce(per.last_name, '')"));
        assertTrue(sql.contains("coalesce(per.last_name, '') || ' ' || coalesce(per.first_name, '')"));
        assertTrue(sql.contains("coalesce(per.last_name, '') || ', ' || coalesce(per.first_name, '')"));
        verify(nativeQuery).setParameter("dateFrom", from);
        verify(nativeQuery).setParameter("dateTo", to);
        verify(nativeQuery).setParameter("search", "%dev01-26-0001%");
        verify(nativeQuery).setParameter("accSearch", "%dev01260001%");
    }

    @Test
    public void countDistinctSamplesForStatuses_usesSameDateAndSearchFilters() {
        jakarta.persistence.Query nativeQuery = mock(jakarta.persistence.Query.class);
        org.mockito.ArgumentCaptor<String> sqlCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        when(entityManager.createNativeQuery(sqlCaptor.capture())).thenReturn(nativeQuery);
        when(nativeQuery.getSingleResult()).thenReturn(42L);

        java.sql.Timestamp to = java.sql.Timestamp.valueOf("2026-11-23 00:00:00");

        long count = dao.countDistinctSamplesForStatuses(Arrays.asList("4", "6"), "Ram Sharma", null, to);

        assertEquals(42L, count);
        String sql = sqlCaptor.getValue();
        assertTrue(sql.contains("COUNT(DISTINCT si.samp_id)"));
        assertTrue(sql.contains("s.received_date < :dateTo"));
        verify(nativeQuery).setParameter("dateTo", to);
        verify(nativeQuery).setParameter("search", "%ram sharma%");
        verify(nativeQuery).setParameter("accSearch", "%ram sharma%");
    }

    @Test
    public void getWorkflowSummary_returnsAggregatedCountsWithDateFilter() {
        jakarta.persistence.Query nativeQuery = mock(jakarta.persistence.Query.class);
        org.mockito.ArgumentCaptor<String> sqlCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        when(entityManager.createNativeQuery(sqlCaptor.capture())).thenReturn(nativeQuery);
        when(nativeQuery.setParameter(eq("statusIds"), eq(Arrays.asList(4, 13, 6)))).thenReturn(nativeQuery);
        when(nativeQuery.setParameter(eq("notStartedId"), eq(4))).thenReturn(nativeQuery);
        when(nativeQuery.setParameter(eq("techAcceptanceId"), eq(13))).thenReturn(nativeQuery);
        when(nativeQuery.getSingleResult()).thenReturn(new Object[] { 12L, 8L, 4L });

        java.sql.Timestamp from = java.sql.Timestamp.valueOf("2026-11-23 00:00:00");
        org.openelisglobal.analysis.service.AnalysisService.WorkflowSummary summary = dao
                .getWorkflowSummary(Arrays.asList("4", "13", "6"), "4", "13", from, null);

        assertEquals(12L, summary.getPatientCount());
        assertEquals(8L, summary.getPendingResultCount());
        assertEquals(4L, summary.getPendingValidationCount());
        String sql = sqlCaptor.getValue();
        // Unaliased aggregates get duplicate auto-names ("count", "coalesce"), which
        // Hibernate rejects at runtime - every column must carry its own alias.
        assertTrue(sql.contains("AS patient_count"));
        assertTrue(sql.contains("AS pending_result_count"));
        assertTrue(sql.contains("AS pending_validation_count"));
        assertTrue(sql.contains("s.received_date >= :dateFrom"));
        verify(nativeQuery).setParameter("dateFrom", from);
    }
}
