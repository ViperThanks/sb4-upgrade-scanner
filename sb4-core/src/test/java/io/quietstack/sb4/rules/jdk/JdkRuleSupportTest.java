package io.quietstack.sb4.rules.jdk;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression S3: overlong version numbers degrade to unknown or compare numerically, never throwing NumberFormatException. */
class JdkRuleSupportTest {

    @Test
    void overflowingJavaMajorsReturnNullInsteadOfThrowing() {
        assertNull(JdkRuleSupport.javaMajor("99999999999"));
        assertNull(JdkRuleSupport.javaMajor("1.99999999999"));
        assertNull(JdkRuleSupport.javaMajor("2147483648"));
        assertNull(JdkRuleSupport.javaMajor(null));
        assertEquals(8, JdkRuleSupport.javaMajor("1.8"));
        assertEquals(21, JdkRuleSupport.javaMajor("21"));
        assertEquals(17, JdkRuleSupport.javaMajor("17-ea"));
    }

    @Test
    void compareVersionsHandlesHugeNumericTokensNumerically() {
        assertTrue(JdkRuleSupport.compareVersions("99999999999999999999", "2.3") > 0);
        assertTrue(JdkRuleSupport.compareVersions("2.3", "99999999999999999999") < 0);
        assertTrue(JdkRuleSupport.compareVersions("99999999999.1", "99999999999.2") < 0);
        assertEquals(0, JdkRuleSupport.compareVersions("00000000000000000002", "2"));
        assertEquals(0, JdkRuleSupport.compareVersions("2.3", "2.3"));
        assertTrue(JdkRuleSupport.compareVersions("2.2.11", "2.3") < 0);
    }
}
