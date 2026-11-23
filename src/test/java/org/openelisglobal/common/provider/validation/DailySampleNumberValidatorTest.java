package org.openelisglobal.common.provider.validation;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.openelisglobal.common.provider.validation.IAccessionNumberValidator.ValidationResults;

public class DailySampleNumberValidatorTest {

    private final DailySampleNumberValidator validator = new DailySampleNumberValidator();

    @Test
    public void validFormat_acceptsAutoDisplayStoredAndFiveDigitManual() {
        assertEquals(ValidationResults.SUCCESS, validator.validFormat("0001", true));
        assertEquals(ValidationResults.SUCCESS, validator.validFormat("2609160001", true));
        assertEquals(ValidationResults.SUCCESS, validator.validFormat("00001", true));
    }

    @Test
    public void validFormat_rejectsEveryOtherShape() {
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat("LAB01", true));
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat("001", true));
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat("123456", true));
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat("12345678901", true));
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat("0001'", true));
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat("", true));
        assertEquals(ValidationResults.FORMAT_FAIL, validator.validFormat(null, true));
    }
}
