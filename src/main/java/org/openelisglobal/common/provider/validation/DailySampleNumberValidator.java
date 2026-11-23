package org.openelisglobal.common.provider.validation;

import java.text.SimpleDateFormat;
import java.util.Date;
import org.openelisglobal.common.log.LogEvent;
import org.openelisglobal.common.provider.validation.AccessionNumberValidatorFactory.AccessionFormat;
import org.openelisglobal.common.service.AccessionService;
import org.openelisglobal.sample.service.SampleService;
import org.openelisglobal.sample.util.SampleNumberUtil;
import org.openelisglobal.spring.util.SpringContext;
import org.springframework.stereotype.Component;

/**
 * Generates and validates NIDAN daily sample numbers.
 *
 * <p>
 * <b>Display format</b>: {@code xxxx} — 4-digit daily sequence (0001–9999),
 * resets at midnight.
 *
 * <p>
 * <b>Stored format</b>: {@code YYMMDDxxxx} — 10 digits. Sequence key in
 * {@code accession_number_info} is {@code yyMMdd} (one row per calendar day).
 *
 * <p>
 * Manual entries are exactly 5 digits and stored verbatim; they are validated
 * here but never generated.
 */
@Component
public class DailySampleNumberValidator implements IAccessionNumberGenerator, IAccessionNumberValidator {

    private static final long MAX_DAILY_SEQUENCE = 9999;

    private volatile AccessionService accessionService;

    private AccessionService getAccessionService() {
        if (accessionService == null) {
            synchronized (this) {
                if (accessionService == null) {
                    accessionService = SpringContext.getBean(AccessionService.class);
                }
            }
        }
        return accessionService;
    }

    // ── IAccessionNumberGenerator ────────────────────────────────────────────

    /**
     * Returns the next available sample number. Stored format (YYMMDDxxxx). REST
     * applies {@link org.openelisglobal.sample.util.SampleNumberUtil#toDisplay} so
     * the UI sees 4 digits.
     */
    @Override
    public String getNextAvailableAccessionNumber(String programCode, boolean reserve) {
        return getNextAccessionNumber(programCode, reserve);
    }

    /**
     * Core generation method. Sequence key = {@code yyMMdd} (e.g. {@code 260906}).
     * Returns stored format {@code YYMMDDxxxx} (e.g. {@code 2609060001}).
     */
    @Override
    public String getNextAccessionNumber(String programCode, boolean reserve) {
        try {
            Date now = new Date();
            String sequenceKey = new SimpleDateFormat("yyMMdd").format(now);

            long nextSeq;
            if (reserve) {
                nextSeq = getAccessionService().getNextNumberIncrement(sequenceKey,
                        AccessionFormat.DAILY_SAMPLE_NUMBER);
            } else {
                nextSeq = getAccessionService().getNextNumberNoIncrement(sequenceKey,
                        AccessionFormat.DAILY_SAMPLE_NUMBER);
            }

            // A 5th digit would make the display number look like a manual entry and
            // break YYMMDDxxxx; refuse instead of overflowing.
            if (nextSeq > MAX_DAILY_SEQUENCE) {
                LogEvent.logError(this.getClass().getSimpleName(), "getNextAccessionNumber",
                        "daily sample number sequence exhausted for " + sequenceKey);
                return null;
            }
            return String.format("%s%04d", sequenceKey, nextSeq);

        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "getNextAccessionNumber", e.toString());
            return null;
        }
    }

    @Override
    public boolean needProgramCode() {
        return false;
    }

    // ── IAccessionNumberValidator ────────────────────────────────────────────

    /**
     * Validates format and uniqueness. Accepts stored AUTO (10 digits), display
     * AUTO (4 digits), or manual (exactly 5 digits). Whether the shape matches the
     * declared AUTO/MANUAL type is checked by
     * {@link org.openelisglobal.sample.util.SampleNumberUtil#isValidForType}.
     */
    @Override
    public ValidationResults checkAccessionNumberValidity(String sampleNumber, String recordType, String isRequired,
            String projectFormName) {
        ValidationResults fmt = validFormat(sampleNumber, true);
        if (fmt != ValidationResults.SUCCESS) {
            return fmt;
        }
        if (accessionNumberIsUsed(sampleNumber, recordType)) {
            return ValidationResults.SAMPLE_FOUND;
        }
        return ValidationResults.SUCCESS;
    }

    /**
     * Validates the format of a sample number: 10-digit stored AUTO
     * ({@code YYMMDDxxxx}), 4-digit display AUTO ({@code xxxx}) or 5-digit manual.
     * Digits only, so no other characters can pass.
     */
    @Override
    public ValidationResults validFormat(String sampleNumber, boolean checkDate) throws IllegalArgumentException {
        if (SampleNumberUtil.isStoredAutoFormat(sampleNumber) || SampleNumberUtil.isDisplayFormat(sampleNumber)
                || SampleNumberUtil.isManualFormat(sampleNumber)) {
            return ValidationResults.SUCCESS;
        }
        return ValidationResults.FORMAT_FAIL;
    }

    @Override
    public boolean accessionNumberIsUsed(String accessionNumber, String recordType) {
        if (accessionNumber == null || accessionNumber.trim().isEmpty()) {
            return false;
        }
        try {
            SampleService sampleService = SpringContext.getBean(SampleService.class);
            return sampleService.getSampleBySampleNumber(accessionNumber.trim()) != null;
        } catch (Exception e) {
            LogEvent.logError(this.getClass().getSimpleName(), "accessionNumberIsUsed", e.toString());
            return false;
        }
    }

    @Override
    public String getInvalidMessage(ValidationResults results) {
        if (results == ValidationResults.FORMAT_FAIL) {
            return getInvalidFormatMessage(results);
        }
        return "Sample number is already in use.";
    }

    @Override
    public String getInvalidFormatMessage(ValidationResults results) {
        return "Invalid sample number. Generated numbers are 4 digits (e.g. 0001); manual numbers must be exactly 5 digits (e.g. 00001).";
    }

    @Override
    public int getMaxAccessionLength() {
        return 20;
    }

    @Override
    public int getMinAccessionLength() {
        return 1;
    }

    @Override
    public int getInvarientLength() {
        return 0;
    }

    @Override
    public int getChangeableLength() {
        return 20;
    }

    @Override
    public String getPrefix() {
        return "";
    }
}
