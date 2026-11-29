package org.openelisglobal.search.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.validator.GenericValidator;
import org.openelisglobal.common.provider.query.PatientSearchResults;
import org.openelisglobal.common.util.LikeSearchUtil;
import org.openelisglobal.patient.service.PatientService;
import org.openelisglobal.patient.valueholder.Patient;
import org.openelisglobal.sample.dao.SearchResultsDAO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Primary
public class DBSearchResultsServiceImpl implements SearchResultsService {

    @Autowired
    SearchResultsDAO searchResultsDAO;

    @Autowired
    PatientService patientService;

    @Override
    @Transactional
    public List<PatientSearchResults> getSearchResults(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber) {
        List<PatientSearchResults> results = searchResultsDAO.getSearchResults(lastName, firstName, STNumber,
                subjectNumber, nationalID, externalID, patientID, guid, dateOfBirth, gender, phoneNumber);

        // FR-015: Redirect merged patients to primary when searching by identifier
        // Only apply redirect for identifier-based searches, not for name/primary ID
        // searches
        boolean isIdentifierSearch = !GenericValidator.isBlankOrNull(nationalID)
                || !GenericValidator.isBlankOrNull(subjectNumber) || !GenericValidator.isBlankOrNull(STNumber)
                || !GenericValidator.isBlankOrNull(externalID);

        if (isIdentifierSearch) {
            results = redirectMergedPatientsToPrimary(results);
        }

        return results;
    }

    @Override
    @Transactional
    public List<PatientSearchResults> getSearchResultsExact(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber) {
        List<PatientSearchResults> results = searchResultsDAO.getSearchResultsExact(lastName, firstName, STNumber,
                subjectNumber, nationalID, externalID, patientID, guid, dateOfBirth, gender, phoneNumber);

        // FR-015: Redirect merged patients to primary when searching by identifier
        boolean isIdentifierSearch = !GenericValidator.isBlankOrNull(nationalID)
                || !GenericValidator.isBlankOrNull(subjectNumber) || !GenericValidator.isBlankOrNull(STNumber)
                || !GenericValidator.isBlankOrNull(externalID);

        if (isIdentifierSearch) {
            results = redirectMergedPatientsToPrimary(results);
        }

        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public QuickSearchResult quickSearch(String query, int limit) {
        if (query == null) {
            return new QuickSearchResult(java.util.Collections.emptyList(), false);
        }
        String trimmed = query.trim();
        if (trimmed.length() < 2) {
            return new QuickSearchResult(java.util.Collections.emptyList(), false);
        }
        int clampedLimit = Math.max(1, Math.min(50, limit));

        List<PatientSearchResults> raw = searchResultsDAO.quickSearch(trimmed, clampedLimit + 1);
        if (raw == null || raw.isEmpty()) {
            return new QuickSearchResult(java.util.Collections.emptyList(), false);
        }

        boolean hasMore = raw.size() > clampedLimit;
        List<PatientSearchResults> page = hasMore ? new ArrayList<>(raw.subList(0, clampedLimit)) : raw;

        List<String> returnedIds = new ArrayList<>();
        for (PatientSearchResults r : page) {
            if (r != null && !GenericValidator.isBlankOrNull(r.getPatientID())) {
                returnedIds.add(r.getPatientID());
            }
        }

        // FR-015: a merged patient is redirected to its primary only when the row was
        // matched by an identifier (national ID / subject number), exactly as
        // getSearchResults does. A name match shows the merged patient itself, so a
        // name search never returns a differently-named patient without explanation.
        String normalizedQuery = LikeSearchUtil.normalize(trimmed);
        java.util.Map<String, String> mergedInto = searchResultsDAO.getMergedIntoPatientIds(returnedIds);
        java.util.Map<String, String> redirects = new java.util.HashMap<>();
        if (mergedInto != null) {
            for (PatientSearchResults r : page) {
                if (r != null && mergedInto.containsKey(r.getPatientID()) && matchedByIdentifier(r, normalizedQuery)) {
                    redirects.put(r.getPatientID(), mergedInto.get(r.getPatientID()));
                }
            }
        }
        java.util.Map<String, PatientSearchResults> primaries = java.util.Collections.emptyMap();
        if (!redirects.isEmpty()) {
            List<String> primaryIds = new ArrayList<>(new java.util.LinkedHashSet<>(redirects.values()));
            primaries = searchResultsDAO.getSearchResultsByPatientIds(primaryIds);
        }

        List<PatientSearchResults> processed = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (PatientSearchResults r : page) {
            if (r == null || GenericValidator.isBlankOrNull(r.getPatientID())) {
                continue;
            }
            String pid = r.getPatientID();
            String primaryId = redirects.get(pid);
            if (primaryId != null) {
                if (seenIds.add(primaryId)) {
                    PatientSearchResults primary = primaries.get(primaryId);
                    if (primary != null) {
                        processed.add(primary);
                    }
                }
            } else if (seenIds.add(pid)) {
                processed.add(r);
            }
        }

        return new QuickSearchResult(processed, hasMore);
    }

    /**
     * True when the quick-search term is contained in the row's national ID or
     * subject number: the same case-insensitive "contains" test the quick-search
     * SQL applies to those columns.
     */
    private boolean matchedByIdentifier(PatientSearchResults row, String normalizedQuery) {
        if (normalizedQuery == null) {
            return false;
        }
        return containsNormalized(row.getNationalId(), normalizedQuery)
                || containsNormalized(row.getSubjectNumber(), normalizedQuery);
    }

    private boolean containsNormalized(String value, String normalizedQuery) {
        String normalizedValue = LikeSearchUtil.normalize(value);
        return normalizedValue != null && normalizedValue.contains(normalizedQuery);
    }

    /**
     * FR-015: Redirects merged patients to their primary patient in search results.
     * When a search returns a merged patient, replace it with the primary patient's
     * data. Also deduplicates results if both merged and primary patients were
     * returned.
     */
    private List<PatientSearchResults> redirectMergedPatientsToPrimary(List<PatientSearchResults> results) {
        if (results == null || results.isEmpty()) {
            return results;
        }

        List<PatientSearchResults> processedResults = new ArrayList<>();
        Set<String> addedPatientIds = new HashSet<>();

        for (PatientSearchResults result : results) {
            String patientId = result.getPatientID();
            Patient patient = patientService.get(patientId);

            if (patient != null && Boolean.TRUE.equals(patient.getIsMerged())
                    && patient.getMergedIntoPatientId() != null) {
                // This patient was merged - get the primary patient instead
                String primaryPatientId = patient.getMergedIntoPatientId();

                // Avoid duplicates if primary was already in results
                if (!addedPatientIds.contains(primaryPatientId)) {
                    Patient primaryPatient = patientService.get(primaryPatientId);
                    if (primaryPatient != null) {
                        PatientSearchResults primaryResult = convertPatientToSearchResult(primaryPatient);
                        processedResults.add(primaryResult);
                        addedPatientIds.add(primaryPatientId);
                    }
                }
            } else {
                // Not merged - add as-is if not already added
                if (!addedPatientIds.contains(patientId)) {
                    processedResults.add(result);
                    addedPatientIds.add(patientId);
                }
            }
        }

        return processedResults;
    }

    /**
     * Converts a Patient entity to PatientSearchResults for consistent return
     * format.
     */
    private PatientSearchResults convertPatientToSearchResult(Patient patient) {
        PatientSearchResults result = new PatientSearchResults();
        result.setPatientID(patient.getId());
        if (patient.getPerson() != null) {
            result.setFirstName(patient.getPerson().getFirstName());
            result.setLastName(patient.getPerson().getLastName());
        }
        result.setGender(patient.getGender());
        result.setBirthdate(patient.getBirthDateForDisplay());
        result.setNationalId(patient.getNationalId());
        result.setExternalId(patient.getExternalId());
        // Note: ST number and subject number would need to be fetched from
        // patient_identity
        // but the redirect provides the essential patient data for selection
        return result;
    }
}
