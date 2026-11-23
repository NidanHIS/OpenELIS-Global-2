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
}
