package org.openelisglobal.dataexchange.externalorders.dao;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import org.openelisglobal.common.daoimpl.BaseDAOImpl;
import org.openelisglobal.common.util.LikeSearchUtil;
import org.openelisglobal.dataexchange.externalorders.valueholder.IncomingOrder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class IncomingOrderDAOImpl extends BaseDAOImpl<IncomingOrder, Integer> implements IncomingOrderDAO {

    public IncomingOrderDAOImpl() {
        super(IncomingOrder.class);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IncomingOrder> getByExternalOrderNumber(String externalOrderNumber) {
        if (externalOrderNumber == null || externalOrderNumber.trim().isEmpty()) {
            return Optional.empty();
        }

        List<IncomingOrder> result = entityManager
                .createQuery("from IncomingOrder e where e.externalOrderNumber = :externalOrderNumber",
                        IncomingOrder.class)
                .setParameter("externalOrderNumber", externalOrderNumber).setMaxResults(1).getResultList();

        return result == null || result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncomingOrder> getPagedOrders(Timestamp from, Timestamp to, String search, int offset, int limit) {
        StringBuilder hql = new StringBuilder("from IncomingOrder e where 1=1");
        appendFilterClause(hql, from, to, search);
        hql.append(" order by e.receivedTimestamp desc");

        var query = entityManager.createQuery(hql.toString(), IncomingOrder.class);
        bindFilterParams(query, from, to, search);
        query.setFirstResult(offset);
        query.setMaxResults(limit);
        return query.getResultList();
    }

    @Override
    @Transactional(readOnly = true)
    public long countOrders(Timestamp from, Timestamp to, String search) {
        StringBuilder hql = new StringBuilder("select count(e) from IncomingOrder e where 1=1");
        appendFilterClause(hql, from, to, search);

        var query = entityManager.createQuery(hql.toString(), Long.class);
        bindFilterParams(query, from, to, search);
        return query.getSingleResult();
    }

    private void appendFilterClause(StringBuilder hql, Timestamp from, Timestamp to, String search) {
        if (from != null) {
            hql.append(" and e.receivedTimestamp >= :from");
        }
        if (to != null) {
            hql.append(" and e.receivedTimestamp < :to");
        }
        if (LikeSearchUtil.normalize(search) != null) {
            // Uncorrelated "patientGuid in (matching patients' GUIDs)": PostgreSQL resolves
            // the matching patients once. The former correlated EXISTS inside an OR made
            // the planner estimate a cost above jit_above_cost, so every search paid
            // ~200-400 ms of JIT compilation for a query that runs in a few ms.
            hql.append(" and (lower(e.externalOrderNumber) like :search" + " or e.patientGuid in ("
                    + "select pi.identityData from PatientIdentity pi, PatientIdentityType pit, Patient p"
                    + " join p.person per" + " where pi.identityTypeId = pit.id" + " and pit.identityType = 'GUID'"
                    + " and pi.patientId = p.id" + " and (lower(p.nationalId) like :search"
                    + " or lower(per.lastName) like :search" + " or lower(per.firstName) like :search"
                    + " or lower(per.middleName) like :search"
                    + " or lower(concat(coalesce(per.firstName, ''), ' ', coalesce(per.lastName, ''))) like :search"
                    + " or lower(concat(coalesce(per.lastName, ''), ' ', coalesce(per.firstName, ''))) like :search"
                    + " or lower(concat(coalesce(per.firstName, ''), ' ', coalesce(per.middleName, ''), ' ',"
                    + " coalesce(per.lastName, ''))) like :search"
                    + " or lower(concat(coalesce(per.lastName, ''), ' ', coalesce(per.firstName, ''), ' ',"
                    + " coalesce(per.middleName, ''))) like :search"
                    + " or p.id in (select pi2.patientId from PatientIdentity pi2, PatientIdentityType pit2"
                    + " where pi2.identityTypeId = pit2.id" + " and pit2.identityType = 'SUBJECT'"
                    + " and lower(pi2.identityData) like :search)" + ")))");
        }
    }

    private void bindFilterParams(jakarta.persistence.Query query, Timestamp from, Timestamp to, String search) {
        if (from != null) {
            query.setParameter("from", from);
        }
        if (to != null) {
            query.setParameter("to", to);
        }
        String pattern = LikeSearchUtil.containsPattern(search);
        if (pattern != null) {
            query.setParameter("search", pattern);
        }
    }
}
