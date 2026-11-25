package org.openelisglobal.search.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.openelisglobal.common.provider.query.PatientSearchResults;
import org.openelisglobal.sample.dao.SearchResultsDAO;
import org.springframework.test.util.ReflectionTestUtils;

@RunWith(MockitoJUnitRunner.class)
public class DBSearchResultsServiceImplQuickSearchTest {

    @Mock
    private SearchResultsDAO searchResultsDAO;

    private DBSearchResultsServiceImpl service;

    @Before
    public void setUp() {
        service = new DBSearchResultsServiceImpl();
        ReflectionTestUtils.setField(service, "searchResultsDAO", searchResultsDAO);
    }

    private PatientSearchResults makePatient(long id, String first, String last) {
        return new PatientSearchResults(BigDecimal.valueOf(id), first, last, "M", "01/01/1990", "NID-" + id, null, null,
                "SUB-" + id, null, null);
    }

    @Test
    public void quickSearch_shortQuery_returnsEmptyWithoutCallingDao() {
        SearchResultsService.QuickSearchResult r1 = service.quickSearch("a", 20);
        SearchResultsService.QuickSearchResult r2 = service.quickSearch("   ", 20);
        SearchResultsService.QuickSearchResult r3 = service.quickSearch(null, 20);

        assertTrue(r1.getItems().isEmpty());
        assertFalse(r1.isHasMore());
        assertTrue(r2.getItems().isEmpty());
        assertTrue(r3.getItems().isEmpty());
        verify(searchResultsDAO, never()).quickSearch(anyString(), anyInt());
    }

    @Test
    public void quickSearch_respectsLimitAndSetsHasMore() {
        PatientSearchResults p1 = makePatient(1, "Ram", "Sharma");
        PatientSearchResults p2 = makePatient(2, "Rama", "Sharma");
        PatientSearchResults p3 = makePatient(3, "Ramesh", "Sharma");
        when(searchResultsDAO.quickSearch("ram sharma", 3)).thenReturn(Arrays.asList(p1, p2, p3));
        when(searchResultsDAO.getMergedIntoPatientIds(Arrays.asList("1", "2"))).thenReturn(Collections.emptyMap());

        SearchResultsService.QuickSearchResult res = service.quickSearch("ram sharma", 2);

        assertTrue(res.isHasMore());
        assertEquals(2, res.getItems().size());
        assertEquals("1", res.getItems().get(0).getPatientID());
        assertEquals("2", res.getItems().get(1).getPatientID());
        verify(searchResultsDAO, never()).getSearchResultsByPatientIds(anyList());
    }

    @Test
    public void quickSearch_clampsLimitToMax50() {
        when(searchResultsDAO.quickSearch("sharma", 51)).thenReturn(Collections.emptyList());

        SearchResultsService.QuickSearchResult res = service.quickSearch("sharma", 500);

        assertFalse(res.isHasMore());
        verify(searchResultsDAO).quickSearch("sharma", 51);
    }

    @Test
    public void quickSearch_identifierMatch_redirectsMergedPatientToPrimaryAndDeduplicatesInOrder() {
        // FR-015: patient 10 (merged into 20) matched by its national ID "NID-10"
        PatientSearchResults merged = makePatient(10, "Ram", "Old");
        PatientSearchResults primary = makePatient(20, "Ram", "Sharma");
        PatientSearchResults other = makePatient(30, "Sita", "Sharma");
        when(searchResultsDAO.quickSearch("NID-10", 21)).thenReturn(Arrays.asList(merged, primary, other));

        Map<String, String> mergedMap = new HashMap<>();
        mergedMap.put("10", "20");
        when(searchResultsDAO.getMergedIntoPatientIds(Arrays.asList("10", "20", "30"))).thenReturn(mergedMap);

        Map<String, PatientSearchResults> primaries = new HashMap<>();
        primaries.put("20", primary);
        when(searchResultsDAO.getSearchResultsByPatientIds(Collections.singletonList("20"))).thenReturn(primaries);

        SearchResultsService.QuickSearchResult res = service.quickSearch("NID-10", 20);

        assertFalse(res.isHasMore());
        assertEquals(2, res.getItems().size());
        assertEquals("20", res.getItems().get(0).getPatientID());
        assertEquals("30", res.getItems().get(1).getPatientID());
    }

    @Test
    public void quickSearch_nameMatch_showsMergedPatientItselfWithoutRedirect() {
        // FR-015: a name match must not swap in a differently-named primary patient
        PatientSearchResults merged = makePatient(10, "Sita", "Shrestha");
        PatientSearchResults other = makePatient(30, "Sita", "Sharma");
        when(searchResultsDAO.quickSearch("sita", 21)).thenReturn(Arrays.asList(merged, other));

        Map<String, String> mergedMap = new HashMap<>();
        mergedMap.put("10", "20");
        when(searchResultsDAO.getMergedIntoPatientIds(Arrays.asList("10", "30"))).thenReturn(mergedMap);

        SearchResultsService.QuickSearchResult res = service.quickSearch("sita", 20);

        assertEquals(2, res.getItems().size());
        assertEquals("10", res.getItems().get(0).getPatientID());
        assertEquals("30", res.getItems().get(1).getPatientID());
        verify(searchResultsDAO, never()).getSearchResultsByPatientIds(anyList());
    }
}
