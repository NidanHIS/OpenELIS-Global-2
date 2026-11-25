package org.openelisglobal.common.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class LikeSearchUtilTest {

    @Test
    public void normalize_trimsCollapsesWhitespaceAndLowercases() {
        assertEquals("ram bahadur thapa", LikeSearchUtil.normalize("  Ram \t Bahadur   THAPA  "));
    }

    @Test
    public void normalize_returnsNullForNullOrBlank() {
        assertNull(LikeSearchUtil.normalize(null));
        assertNull(LikeSearchUtil.normalize("   "));
    }

    @Test
    public void escape_escapesLikeMetacharacters() {
        assertEquals("50\\% off\\_now\\\\x", LikeSearchUtil.escape("50% off_now\\x"));
    }

    @Test
    public void escape_leavesOrdinaryTextUntouched() {
        assertEquals("o'brien थापा dev0126-1", LikeSearchUtil.escape("o'brien थापा dev0126-1"));
    }

    @Test
    public void containsPattern_wrapsEscapedNormalizedTerm() {
        assertEquals("%\\%%", LikeSearchUtil.containsPattern(" % "));
        assertEquals("%\\_%", LikeSearchUtil.containsPattern("_"));
        assertEquals("%sita shrestha%", LikeSearchUtil.containsPattern("Sita  Shrestha"));
    }

    @Test
    public void containsPattern_returnsNullForBlank() {
        assertNull(LikeSearchUtil.containsPattern(""));
        assertNull(LikeSearchUtil.containsPattern(null));
    }
}
