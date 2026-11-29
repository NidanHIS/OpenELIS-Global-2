package org.openelisglobal.search.service;

import java.util.List;
import org.openelisglobal.common.provider.query.PatientSearchResults;

public interface SearchResultsService {

    List<PatientSearchResults> getSearchResults(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber);

    List<PatientSearchResults> getSearchResultsExact(String lastName, String firstName, String STNumber,
            String subjectNumber, String nationalID, String externalID, String patientID, String guid,
            String dateOfBirth, String gender, String phoneNumber);

    default QuickSearchResult quickSearch(String query, int limit) {
        return new QuickSearchResult(java.util.Collections.emptyList(), false);
    }

    final class QuickSearchResult {
        private final List<PatientSearchResults> items;
        private final boolean hasMore;

        public QuickSearchResult(List<PatientSearchResults> items, boolean hasMore) {
            this.items = items;
            this.hasMore = hasMore;
        }

        public List<PatientSearchResults> getItems() {
            return items;
        }

        public boolean isHasMore() {
            return hasMore;
        }
    }
}
