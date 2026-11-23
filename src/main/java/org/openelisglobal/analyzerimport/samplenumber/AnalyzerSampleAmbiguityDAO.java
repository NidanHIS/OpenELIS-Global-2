package org.openelisglobal.analyzerimport.samplenumber;

import java.util.Collections;
import java.util.List;
import org.openelisglobal.common.dao.BaseDAO;
import org.openelisglobal.common.daoimpl.BaseDAOImpl;
import org.openelisglobal.common.exception.LIMSRuntimeException;
import org.openelisglobal.common.log.LogEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

interface AnalyzerSampleAmbiguityDAO extends BaseDAO<AnalyzerSampleAmbiguity, Integer> {
    List<AnalyzerSampleAmbiguity> findByStatus(String status);

    List<AnalyzerSampleAmbiguity> findByStatus(String status, int offset, int limit);

    long countByStatus(String status);

    List<AnalyzerSampleAmbiguity> findPendingByIdentifierAndTest(String incomingIdentifier, String analyzerId,
            String analyzerTestCode);
}

@Component
@Transactional
class AnalyzerSampleAmbiguityDAOImpl extends BaseDAOImpl<AnalyzerSampleAmbiguity, Integer>
        implements AnalyzerSampleAmbiguityDAO {

    AnalyzerSampleAmbiguityDAOImpl() {
        super(AnalyzerSampleAmbiguity.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalyzerSampleAmbiguity> findByStatus(String status) {
        return findByStatus(status, 0, 0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalyzerSampleAmbiguity> findByStatus(String status, int offset, int limit) {
        if (status == null || status.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            var query = entityManager
                    .createQuery("from AnalyzerSampleAmbiguity e where e.status = :status order by e.id desc",
                            AnalyzerSampleAmbiguity.class)
                    .setParameter("status", status);
            if (offset > 0) {
                query.setFirstResult(offset);
            }
            if (limit > 0) {
                query.setMaxResults(limit);
            }
            List<AnalyzerSampleAmbiguity> rows = query.getResultList();
            return rows != null ? rows : Collections.emptyList();
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in AnalyzerSampleAmbiguityDAO findByStatus()", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countByStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return 0L;
        }
        try {
            Long count = entityManager
                    .createQuery("select count(e) from AnalyzerSampleAmbiguity e where e.status = :status", Long.class)
                    .setParameter("status", status).getSingleResult();
            return count != null ? count : 0L;
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in AnalyzerSampleAmbiguityDAO countByStatus()", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalyzerSampleAmbiguity> findPendingByIdentifierAndTest(String incomingIdentifier, String analyzerId,
            String analyzerTestCode) {
        if (incomingIdentifier == null || analyzerTestCode == null) {
            return Collections.emptyList();
        }
        try {
            List<AnalyzerSampleAmbiguity> rows = entityManager.createQuery(
                    "from AnalyzerSampleAmbiguity e where e.status = 'PENDING' and e.incomingIdentifier = :incomingIdentifier and e.analyzerId = :analyzerId and e.analyzerTestCode = :analyzerTestCode order by e.id desc",
                    AnalyzerSampleAmbiguity.class).setParameter("incomingIdentifier", incomingIdentifier.trim())
                    .setParameter("analyzerId", analyzerId != null ? analyzerId.trim() : "")
                    .setParameter("analyzerTestCode", analyzerTestCode.trim()).getResultList();
            return rows != null ? rows : Collections.emptyList();
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in AnalyzerSampleAmbiguityDAO findPendingByIdentifierAndTest()", e);
        }
    }
}
