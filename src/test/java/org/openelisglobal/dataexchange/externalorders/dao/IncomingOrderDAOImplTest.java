package org.openelisglobal.dataexchange.externalorders.dao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.sql.Timestamp;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.openelisglobal.dataexchange.externalorders.valueholder.IncomingOrder;
import org.springframework.test.util.ReflectionTestUtils;

@RunWith(MockitoJUnitRunner.class)
public class IncomingOrderDAOImplTest {

    @Mock
    private EntityManager entityManager;

    private IncomingOrderDAOImpl dao;

    @Before
    public void setUp() {
        dao = new IncomingOrderDAOImpl();
        ReflectionTestUtils.setField(dao, "entityManager", entityManager);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void getPagedOrders_andCountOrders_includeFullNameSearchInBothOrders() {
        TypedQuery<IncomingOrder> pageQuery = mock(TypedQuery.class);
        TypedQuery<Long> countQuery = mock(TypedQuery.class);
        ArgumentCaptor<String> pageHql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> countHql = ArgumentCaptor.forClass(String.class);

        when(entityManager.createQuery(pageHql.capture(), eq(IncomingOrder.class))).thenReturn(pageQuery);
        when(pageQuery.getResultList()).thenReturn(Collections.emptyList());

        when(entityManager.createQuery(countHql.capture(), eq(Long.class))).thenReturn(countQuery);
        when(countQuery.getSingleResult()).thenReturn(7L);

        Timestamp from = Timestamp.valueOf("2026-11-23 00:00:00");
        List<IncomingOrder> orders = dao.getPagedOrders(from, null, "Ram Sharma", 0, 10);
        long count = dao.countOrders(from, null, "Ram Sharma");

        assertTrue(orders.isEmpty());
        assertEquals(7L, count);

        String pSql = pageHql.getValue();
        String cSql = countHql.getValue();
        assertTrue(pSql.contains("concat(coalesce(per.firstName, ''), ' ', coalesce(per.lastName, ''))"));
        assertTrue(pSql.contains("concat(coalesce(per.lastName, ''), ' ', coalesce(per.firstName, ''))"));
        assertTrue(cSql.contains("concat(coalesce(per.firstName, ''), ' ', coalesce(per.lastName, ''))"));
        assertTrue(cSql.contains("concat(coalesce(per.lastName, ''), ' ', coalesce(per.firstName, ''))"));
        verify(pageQuery).setParameter("search", "%ram sharma%");
        verify(countQuery).setParameter("search", "%ram sharma%");
    }
}
