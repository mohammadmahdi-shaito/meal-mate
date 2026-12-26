package com.mealmate.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AbuseFilterTest {
    @Test void slidingLimitExpiresAndSeparatesKeys() {
        var f=new AbuseFilter();
        assertTrue(f.admit("a",0,1));
        assertFalse(f.admit("a",5000,1));
        assertTrue(f.admit("b",5000,1));
        assertTrue(f.admit("a",60000,1));
    }
}
