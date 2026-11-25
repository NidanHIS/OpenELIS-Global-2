/**
 * The contents of this file are subject to the Mozilla Public License Version 1.1 (the "License");
 * you may not use this file except in compliance with the License. You may obtain a copy of the
 * License at http://www.mozilla.org/MPL/
 *
 * <p>Software distributed under the License is distributed on an "AS IS" basis, WITHOUT WARRANTY OF
 * ANY KIND, either express or implied. See the License for the specific language governing rights
 * and limitations under the License.
 *
 * <p>The Original Code is OpenELIS code.
 *
 * <p>Copyright (C) The Minnesota Department of Health. All Rights Reserved.
 *
 * <p>Contributor(s): CIRG, University of Washington, Seattle WA.
 */
package org.openelisglobal.sample.daoimpl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.validator.GenericValidator;
import org.hibernate.Session;
import org.openelisglobal.common.exception.LIMSRuntimeException;
import org.openelisglobal.common.log.LogEvent;
import org.openelisglobal.common.provider.query.PatientSearchResults;
import org.openelisglobal.common.util.ConfigurationProperties;
import org.openelisglobal.common.util.ConfigurationProperties.Property;
import org.openelisglobal.common.util.DateUtil;
import org.openelisglobal.common.util.LikeSearchUtil;
import org.openelisglobal.patientidentitytype.util.PatientIdentityTypeMap;
import org.openelisglobal.sample.dao.SearchResultsDAO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Primary
public class DBSearchResultsDAOImpl implements SearchResultsDAO {

    @PersistenceContext
    EntityManager entityManager;

    @Override
    @SuppressWarnings("rawtypes")
    @Transactional
    public List<PatientSearchResults> getSearchResultsByGUID(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber) throws LIMSRuntimeException {

        List queryResults;

        try {
            boolean queryFirstName = !GenericValidator.isBlankOrNull(firstName);
            boolean queryLastName = !GenericValidator.isBlankOrNull(lastName);
            boolean queryNationalId = !GenericValidator.isBlankOrNull(nationalID);
            boolean querySTNumber = !GenericValidator.isBlankOrNull(STNumber);
            boolean querySubjectNumber = !GenericValidator.isBlankOrNull(subjectNumber);
            boolean queryExternalId = !GenericValidator.isBlankOrNull(externalID);
            boolean queryAnyID = queryExternalId && queryNationalId;
            boolean queryPatientID = !GenericValidator.isBlankOrNull(patientID);
            boolean queryGuid = !GenericValidator.isBlankOrNull(guid);
            boolean queryDateOfBirth = !GenericValidator.isBlankOrNull(dateOfBirth);
            boolean queryGender = !GenericValidator.isBlankOrNull(gender);
            // phoneNumber is currently ignored in GUID-only search

            String sql = buildQueryString(queryLastName, queryFirstName, querySTNumber, querySubjectNumber,
                    queryNationalId, queryExternalId, queryAnyID, queryPatientID, queryGuid, queryDateOfBirth,
                    queryGender, false);

            org.hibernate.query.Query query = entityManager.unwrap(Session.class).createNativeQuery(sql);

            queryResults = query.list();
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in SearchResultsDAOImpl getSearchResults()", e);
        }

        List<PatientSearchResults> results = new ArrayList<>();

        for (Object resultLine : queryResults) {

            Object[] line = (Object[]) resultLine;

            PatientSearchResults psr = new PatientSearchResults((BigDecimal) line[0], (String) line[1],
                    (String) line[2], (String) line[3], (String) line[4], (String) line[5], (String) line[6],
                    (String) line[7], (String) line[8], (String) line[9], null);
            psr.setContactPhone((String) line[10]);
            results.add(psr);
        }

        return results;
    }

    @Override
    @SuppressWarnings("rawtypes")
    @Transactional
    public List<PatientSearchResults> getSearchResults(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber) throws LIMSRuntimeException {

        List queryResults;

        try {
            boolean queryFirstName = !GenericValidator.isBlankOrNull(firstName);
            boolean queryLastName = !GenericValidator.isBlankOrNull(lastName);
            boolean queryNationalId = !GenericValidator.isBlankOrNull(nationalID);
            boolean querySTNumber = !GenericValidator.isBlankOrNull(STNumber);
            boolean querySubjectNumber = !GenericValidator.isBlankOrNull(subjectNumber);
            boolean queryExternalId = !GenericValidator.isBlankOrNull(externalID);
            boolean queryAnyID = queryExternalId && queryNationalId;
            boolean queryPatientID = !GenericValidator.isBlankOrNull(patientID);
            boolean queryGuid = !GenericValidator.isBlankOrNull(guid);
            boolean queryDateOfBirth = !GenericValidator.isBlankOrNull(dateOfBirth);
            boolean queryGender = !GenericValidator.isBlankOrNull(gender);
            boolean queryPhone = !GenericValidator.isBlankOrNull(phoneNumber);

            String sql = buildQueryString(queryLastName, queryFirstName, querySTNumber, querySubjectNumber,
                    queryNationalId, queryExternalId, queryAnyID, queryPatientID, queryGuid, queryDateOfBirth,
                    queryGender, queryPhone);

            org.hibernate.query.Query query = entityManager.unwrap(Session.class).createNativeQuery(sql);

            query.setParameter(ID_TYPE_FOR_ST,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("ST")));
            query.setParameter(ID_TYPE_FOR_SUBJECT_NUMBER,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("SUBJECT")));
            query.setParameter(ID_TYPE_FOR_GUID,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("GUID")));

            lastName = '%' + lastName + '%';
            firstName = '%' + firstName + '%';
            STNumber = '%' + STNumber + '%';
            subjectNumber = '%' + subjectNumber + '%';
            nationalID = '%' + nationalID + '%';
            externalID = '%' + externalID + '%';
            // patientID = '%' + patientID + '%';
            // guid = '%' + guid + '%';
            String dobFormated = '%' + getFormatedDOB(dateOfBirth) + '%';
            dateOfBirth = '%' + dateOfBirth + '%';
            // gender = '%' + gender + '%';
            if (queryPhone) {
                phoneNumber = '%' + phoneNumber + '%';
            }

            if (queryFirstName) {
                query.setParameter(FIRST_NAME_PARAM, firstName);
            }
            if (queryLastName) {
                query.setParameter(LAST_NAME_PARAM, lastName);
            }
            if (queryNationalId) {
                query.setParameter(NATIONAL_ID_PARAM, nationalID);
            }
            if (queryExternalId) {
                query.setParameter(EXTERNAL_ID_PARAM, nationalID);
            }
            if (querySTNumber) {
                query.setParameter(ST_NUMBER_PARAM, STNumber);
            }
            if (querySubjectNumber) {
                query.setParameter(SUBJECT_NUMBER_PARAM, subjectNumber);
            }
            if (queryPatientID) {
                query.setParameter(ID_PARAM, Integer.valueOf(patientID));
            }
            if (queryGuid) {
                query.setParameter(GUID, guid);
            }
            if (queryDateOfBirth) {
                query.setParameter(DATE_OF_BIRTH, dateOfBirth);
                query.setParameter(DATE_OF_BIRTH_FORMATED, dobFormated);
            }
            if (queryGender) {
                query.setParameter(GENDER, gender);
            }
            if (queryPhone) {
                query.setParameter(PHONE_NUMBER_PARAM, phoneNumber);
            }
            LogEvent.logTrace(this.getClass().getSimpleName(), "getSearchResults",
                    "SearchResultsDAOImp:getSearchResults:query:guid: " + guid);
            LogEvent.logTrace(this.getClass().getSimpleName(), "getSearchResults",
                    "SearchResultsDAOImp:getSearchResults:query: " + query.getQueryString());

            queryResults = query.list();
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in SearchResultsDAOImpl getSearchResults()", e);
        }

        List<PatientSearchResults> results = new ArrayList<>();

        for (Object resultLine : queryResults) {

            Object[] line = (Object[]) resultLine;

            PatientSearchResults psr = new PatientSearchResults((BigDecimal) line[0], (String) line[1],
                    (String) line[2], (String) line[3], (String) line[4], (String) line[5], (String) line[6],
                    (String) line[7], (String) line[8], (String) line[9], null);
            psr.setContactPhone((String) line[10]);
            results.add(psr);
        }

        return results;
    }

    @Override
    @SuppressWarnings("rawtypes")
    @Transactional
    public List<PatientSearchResults> getSearchResultsExact(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber) throws LIMSRuntimeException {

        List queryResults;

        try {
            boolean queryFirstName = !GenericValidator.isBlankOrNull(firstName);
            boolean queryLastName = !GenericValidator.isBlankOrNull(lastName);
            boolean queryNationalId = !GenericValidator.isBlankOrNull(nationalID);
            boolean querySTNumber = !GenericValidator.isBlankOrNull(STNumber);
            boolean querySubjectNumber = !GenericValidator.isBlankOrNull(subjectNumber);
            boolean queryExternalId = !GenericValidator.isBlankOrNull(externalID);
            boolean queryAnyID = queryExternalId && queryNationalId;
            boolean queryPatientID = !GenericValidator.isBlankOrNull(patientID);
            boolean queryGuid = !GenericValidator.isBlankOrNull(guid);
            boolean queryDateOfBirth = !GenericValidator.isBlankOrNull(dateOfBirth);
            boolean queryGender = !GenericValidator.isBlankOrNull(gender);

            String sql = buildQueryString(queryLastName, queryFirstName, querySTNumber, querySubjectNumber,
                    queryNationalId, queryExternalId, queryAnyID, queryPatientID, queryGuid, queryDateOfBirth,
                    queryGender, false);

            org.hibernate.query.Query query = entityManager.unwrap(Session.class).createNativeQuery(sql);

            query.setParameter(ID_TYPE_FOR_ST,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("ST")));
            query.setParameter(ID_TYPE_FOR_SUBJECT_NUMBER,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("SUBJECT")));
            query.setParameter(ID_TYPE_FOR_GUID,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("GUID")));

            if (queryFirstName) {
                query.setParameter(FIRST_NAME_PARAM, firstName);
            }
            if (queryLastName) {
                query.setParameter(LAST_NAME_PARAM, lastName);
            }
            if (queryNationalId) {
                query.setParameter(NATIONAL_ID_PARAM, nationalID);
            }
            if (queryExternalId) {
                query.setParameter(EXTERNAL_ID_PARAM, nationalID);
            }
            if (querySTNumber) {
                query.setParameter(ST_NUMBER_PARAM, STNumber);
            }
            if (querySubjectNumber) {
                query.setParameter(SUBJECT_NUMBER_PARAM, subjectNumber);
            }
            if (queryPatientID) {
                query.setParameter(ID_PARAM, Integer.valueOf(patientID));
            }
            if (queryGuid) {
                query.setParameter(GUID, guid);
            }
            if (queryDateOfBirth) {
                query.setParameter(DATE_OF_BIRTH, dateOfBirth);
                query.setParameter(DATE_OF_BIRTH_FORMATED, getFormatedDOB(dateOfBirth));
            }
            if (queryGender) {
                query.setParameter(GENDER, gender);
            }
            queryResults = query.list();
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in SearchResultsDAOImpl getSearchResultsExact()", e);
        }

        List<PatientSearchResults> results = new ArrayList<>();

        for (Object resultLine : queryResults) {

            Object[] line = (Object[]) resultLine;

            results.add(new PatientSearchResults((BigDecimal) line[0], (String) line[1], (String) line[2],
                    (String) line[3], (String) line[4], (String) line[5], (String) line[6], (String) line[7],
                    (String) line[8], (String) line[9], null));
        }

        return results;
    }

    private String getFormatedDOB(String dob) {
        String format1 = "dd/MM/yyyy";
        String format2 = "MM/dd/yyyy";
        String dobFormated = ConfigurationProperties.getInstance().getPropertyValue(Property.DEFAULT_DATE_LOCALE)
                .equals("fr-FR") ? DateUtil.formatStringDate(dob, format2) : DateUtil.formatStringDate(dob, format1);

        return dobFormated;
    }

    /**
     * @param lastName
     * @param firstName
     * @param STNumber
     * @param subjectNumber
     * @param nationalID
     * @param externalID
     * @param patientID     - if a previous query has already found a candidate
     *                      patient
     */
    private String buildQueryString(boolean lastName, boolean firstName, boolean STNumber, boolean subjectNumber,
            boolean nationalID, boolean externalID, boolean anyID, boolean patientID, boolean guid, boolean dateOfBirth,
            boolean gender, boolean phoneNumber) {

        StringBuilder queryBuilder = new StringBuilder();
        queryBuilder.append("select p.id, pr.first_name, pr.last_name, p.gender, p.entered_birth_date, p.national_id,"
                + " p.external_id, pi.identity_data as st, piSN.identity_data as subject,"
                + " piGUID.identity_data as guid, pr.primary_phone from patient p join person pr on p.person_id = pr.id"
                + " ");
        queryBuilder.append("left join patient_identity  pi on pi.patient_id = p.id and pi.identity_type_id = :");
        queryBuilder.append(ID_TYPE_FOR_ST);
        queryBuilder.append(" ");

        queryBuilder.append("left join patient_identity  piSN on piSN.patient_id = p.id and piSN.identity_type_id = :");
        queryBuilder.append(ID_TYPE_FOR_SUBJECT_NUMBER);
        queryBuilder.append(" ");

        queryBuilder.append(
                "left join patient_identity  piGUID on piGUID.patient_id = p.id and piGUID.identity_type_id" + " = :");
        queryBuilder.append(ID_TYPE_FOR_GUID);
        queryBuilder.append(" where ");

        queryBuilder.append(" ( false or ");
        if (subjectNumber) {
            queryBuilder.append(" piSN.identity_data ilike :");
            queryBuilder.append(SUBJECT_NUMBER_PARAM);
            queryBuilder.append(" or");
        }

        if (nationalID) {
            queryBuilder.append(" p.national_id ilike :");
            queryBuilder.append(NATIONAL_ID_PARAM);
            queryBuilder.append(" or");
        }

        if (externalID) {
            queryBuilder.append(" p.external_id ilike :");
            queryBuilder.append(EXTERNAL_ID_PARAM);
            queryBuilder.append(" or");
        }

        if (phoneNumber) {
            queryBuilder.append(" pr.primary_phone ilike :");
            queryBuilder.append(PHONE_NUMBER_PARAM);
            queryBuilder.append(" or");
        }

        if (STNumber) {
            queryBuilder.append(" pi.identity_data ilike :");
            queryBuilder.append(ST_NUMBER_PARAM);
            queryBuilder.append(" and");
        }

        // Need to close paren before dangling AND/OR.
        int lastAndIndex = queryBuilder.lastIndexOf("and");
        int lastOrIndex = queryBuilder.lastIndexOf("or");

        if (lastAndIndex > lastOrIndex) {
            queryBuilder.delete(lastAndIndex, queryBuilder.length());
            queryBuilder.append(") and");
        } else if (lastOrIndex > lastAndIndex) {
            queryBuilder.delete(lastOrIndex, queryBuilder.length());
            queryBuilder.append(") or");
        }

        if (patientID) {
            queryBuilder.append(" p.id = :");
            queryBuilder.append(ID_PARAM);
            queryBuilder.append(" and");
        }

        if (guid) {
            queryBuilder.append(" piGUID.identity_data = :");
            queryBuilder.append(GUID);
            queryBuilder.append(" and");
        }

        if (lastName) {
            queryBuilder.append(" pr.last_name ilike :");
            queryBuilder.append(LAST_NAME_PARAM);
            queryBuilder.append(" and");
        }

        if (firstName) {
            queryBuilder.append(" pr.first_name ilike :");
            queryBuilder.append(FIRST_NAME_PARAM);
            queryBuilder.append(" and");
        }

        if (dateOfBirth) {
            queryBuilder.append(" p.entered_birth_date ilike :");
            queryBuilder.append(DATE_OF_BIRTH);
            queryBuilder.append(" or p.entered_birth_date ilike :");
            queryBuilder.append(DATE_OF_BIRTH_FORMATED);
            queryBuilder.append(" and");
        }

        if (gender) {
            queryBuilder.append(" p.gender = :");
            queryBuilder.append(GENDER);
            queryBuilder.append(" and");
        }

        // No matter which was added last there is one dangling AND to remove.
        lastAndIndex = queryBuilder.lastIndexOf("and");
        lastOrIndex = queryBuilder.lastIndexOf("or");

        if (lastAndIndex > lastOrIndex) {
            queryBuilder.delete(lastAndIndex, queryBuilder.length());
        } else if (lastOrIndex > lastAndIndex) {
            queryBuilder.delete(lastOrIndex, queryBuilder.length());
        }

        return queryBuilder.toString();
    }

    public List getNextRecord(String id, String table, Class clazz) throws LIMSRuntimeException {
        // TODO Auto-generated method stub
        return null;
    }

    public List getPreviousRecord(String id, String table, Class clazz) throws LIMSRuntimeException {
        // TODO Auto-generated method stub
        return null;
    }

    public Integer getTotalCount(String table, Class clazz) throws LIMSRuntimeException {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    @SuppressWarnings("rawtypes")
    @Transactional(readOnly = true)
    public List<PatientSearchResults> quickSearch(String query, int limitPlusOne) throws LIMSRuntimeException {
        if (GenericValidator.isBlankOrNull(query) || limitPlusOne <= 0) {
            return new ArrayList<>();
        }
        String trimmed = query.trim();
        String lowerLike = LikeSearchUtil.containsPattern(trimmed);
        if (lowerLike == null) {
            return new ArrayList<>();
        }
        String formattedDob = getFormatedDOB(trimmed);
        boolean hasFormattedDob = !GenericValidator.isBlankOrNull(formattedDob);

        StringBuilder sql = new StringBuilder();
        sql.append("select p.id, pr.first_name, pr.last_name, p.gender, p.entered_birth_date, p.national_id,"
                + " p.external_id, pi.identity_data as st, piSN.identity_data as subject,"
                + " piGUID.identity_data as guid, pr.primary_phone"
                + " from patient p join person pr on p.person_id = pr.id"
                + " left join patient_identity pi on pi.patient_id = p.id and pi.identity_type_id = :stNumberId"
                + " left join patient_identity piSN on piSN.patient_id = p.id and piSN.identity_type_id = :subjectNumberId"
                + " left join patient_identity piGUID on piGUID.patient_id = p.id and piGUID.identity_type_id = :guidId"
                + " where (" + " lower(pr.first_name) LIKE :q" + " OR lower(pr.last_name) LIKE :q"
                + " OR lower(pr.middle_name) LIKE :q"
                + " OR lower(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')) LIKE :q"
                + " OR lower(coalesce(pr.last_name, '') || ' ' || coalesce(pr.first_name, '')) LIKE :q"
                + " OR lower(coalesce(pr.first_name, '') || ' ' || coalesce(pr.middle_name, '') || ' '"
                + " || coalesce(pr.last_name, '')) LIKE :q"
                + " OR lower(coalesce(pr.last_name, '') || ' ' || coalesce(pr.first_name, '') || ' '"
                + " || coalesce(pr.middle_name, '')) LIKE :q" + " OR lower(p.national_id) LIKE :q"
                + " OR lower(piSN.identity_data) LIKE :q" + " OR pr.primary_phone LIKE :q"
                + " OR p.entered_birth_date LIKE :q"
                // Exact (full) lab number only: an equality IN-list on the unique
                // accession_number index, so a lab number finds its patient instantly and
                // never mixes partial digit matches into name / ID searches.
                + " OR p.id IN (SELECT sh.patient_id FROM sample_human sh"
                + " JOIN sample s ON s.id = sh.samp_id WHERE s.accession_number IN (:labNumbers))");
        if (hasFormattedDob) {
            sql.append(" OR p.entered_birth_date LIKE :dobFormatted");
        }
        sql.append(") ORDER BY pr.last_name, pr.first_name, p.id");

        try {
            org.hibernate.query.Query nativeQuery = entityManager.unwrap(Session.class)
                    .createNativeQuery(sql.toString());
            nativeQuery.setParameter(ID_TYPE_FOR_ST,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("ST")));
            nativeQuery.setParameter(ID_TYPE_FOR_SUBJECT_NUMBER,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("SUBJECT")));
            nativeQuery.setParameter(ID_TYPE_FOR_GUID,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("GUID")));
            nativeQuery.setParameter("q", lowerLike);
            nativeQuery.setParameterList("labNumbers", exactLabNumberCandidates(trimmed));
            if (hasFormattedDob) {
                nativeQuery.setParameter("dobFormatted", "%" + formattedDob + "%");
            }
            nativeQuery.setMaxResults(limitPlusOne);

            List queryResults = nativeQuery.list();
            List<PatientSearchResults> results = new ArrayList<>();
            for (Object resultLine : queryResults) {
                Object[] line = (Object[]) resultLine;
                results.add(mapRowToPatientSearchResult(line));
            }
            return results;
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in DBSearchResultsDAOImpl quickSearch()", e);
        }
    }

    /**
     * Spellings of a typed/scanned lab number to compare exactly: as entered,
     * upper-cased, and upper-cased without dashes (lab numbers are stored without
     * the display dashes, e.g. DEV0126-0000000000123 -> DEV01260000000000123).
     */
    static List<String> exactLabNumberCandidates(String trimmed) {
        java.util.LinkedHashSet<String> candidates = new java.util.LinkedHashSet<>();
        candidates.add(trimmed);
        String upper = trimmed.toUpperCase(java.util.Locale.ROOT);
        candidates.add(upper);
        candidates.add(upper.replace("-", ""));
        return new ArrayList<>(candidates);
    }

    @Override
    @SuppressWarnings("unchecked")
    @Transactional(readOnly = true)
    public java.util.Map<String, String> getMergedIntoPatientIds(List<String> patientIds) throws LIMSRuntimeException {
        java.util.Map<String, String> mergedMap = new java.util.HashMap<>();
        if (patientIds == null || patientIds.isEmpty()) {
            return mergedMap;
        }
        try {
            List<Integer> intIds = new ArrayList<>();
            for (String id : patientIds) {
                if (!GenericValidator.isBlankOrNull(id)) {
                    intIds.add(Integer.valueOf(id));
                }
            }
            if (intIds.isEmpty()) {
                return mergedMap;
            }
            String sql = "SELECT p.id, p.merged_into_patient_id FROM patient p"
                    + " WHERE p.id IN (:ids) AND p.is_merged = true AND p.merged_into_patient_id IS NOT NULL";
            List<Object[]> rows = entityManager.createNativeQuery(sql).setParameter("ids", intIds).getResultList();
            for (Object[] row : rows) {
                if (row[0] != null && row[1] != null) {
                    mergedMap.put(String.valueOf(row[0]), String.valueOf(row[1]));
                }
            }
            return mergedMap;
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in DBSearchResultsDAOImpl getMergedIntoPatientIds()", e);
        }
    }

    @Override
    @SuppressWarnings("rawtypes")
    @Transactional(readOnly = true)
    public java.util.Map<String, PatientSearchResults> getSearchResultsByPatientIds(List<String> patientIds)
            throws LIMSRuntimeException {
        java.util.Map<String, PatientSearchResults> resultMap = new java.util.HashMap<>();
        if (patientIds == null || patientIds.isEmpty()) {
            return resultMap;
        }
        try {
            List<Integer> intIds = new ArrayList<>();
            for (String id : patientIds) {
                if (!GenericValidator.isBlankOrNull(id)) {
                    intIds.add(Integer.valueOf(id));
                }
            }
            if (intIds.isEmpty()) {
                return resultMap;
            }
            String sql = "select p.id, pr.first_name, pr.last_name, p.gender, p.entered_birth_date, p.national_id,"
                    + " p.external_id, pi.identity_data as st, piSN.identity_data as subject,"
                    + " piGUID.identity_data as guid, pr.primary_phone"
                    + " from patient p join person pr on p.person_id = pr.id"
                    + " left join patient_identity pi on pi.patient_id = p.id and pi.identity_type_id = :stNumberId"
                    + " left join patient_identity piSN on piSN.patient_id = p.id and piSN.identity_type_id = :subjectNumberId"
                    + " left join patient_identity piGUID on piGUID.patient_id = p.id and piGUID.identity_type_id = :guidId"
                    + " where p.id IN (:ids)";
            org.hibernate.query.Query nativeQuery = entityManager.unwrap(Session.class).createNativeQuery(sql);
            nativeQuery.setParameter(ID_TYPE_FOR_ST,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("ST")));
            nativeQuery.setParameter(ID_TYPE_FOR_SUBJECT_NUMBER,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("SUBJECT")));
            nativeQuery.setParameter(ID_TYPE_FOR_GUID,
                    Integer.valueOf(PatientIdentityTypeMap.getInstance().getIDForType("GUID")));
            nativeQuery.setParameterList("ids", intIds);

            List queryResults = nativeQuery.list();
            for (Object resultLine : queryResults) {
                Object[] line = (Object[]) resultLine;
                PatientSearchResults psr = mapRowToPatientSearchResult(line);
                if (psr.getPatientID() != null) {
                    resultMap.put(psr.getPatientID(), psr);
                }
            }
            return resultMap;
        } catch (RuntimeException e) {
            LogEvent.logError(e);
            throw new LIMSRuntimeException("Error in DBSearchResultsDAOImpl getSearchResultsByPatientIds()", e);
        }
    }

    private PatientSearchResults mapRowToPatientSearchResult(Object[] line) {
        BigDecimal idVal = line[0] instanceof BigDecimal ? (BigDecimal) line[0]
                : (line[0] instanceof Number ? BigDecimal.valueOf(((Number) line[0]).longValue())
                        : new BigDecimal(String.valueOf(line[0])));
        PatientSearchResults psr = new PatientSearchResults(idVal, (String) line[1], (String) line[2], (String) line[3],
                (String) line[4], (String) line[5], (String) line[6], (String) line[7], (String) line[8],
                (String) line[9], null);
        psr.setContactPhone((String) line[10]);
        return psr;
    }
}
