package com.mealmate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.mealmate.service.Inputs.*;
import java.math.BigDecimal;
class InputsTest {
    @Test void quantitiesRejectZeroNegativeAndInvalid(){for(String val:new String[]{"0","-1","abc","NaN","Infinity","0.001","100000000"})assertThrows(IllegalArgumentException.class,()->quantity(val));}
    @Test void quantitiesUseDecimalPrecision(){assertEquals(new BigDecimal("2.35"),quantity("2.345"));}
    @Test void boundsAndDates(){assertEquals(100,range("100",1,100));assertThrows(IllegalArgumentException.class,()->range("101",1,100));assertThrows(IllegalArgumentException.class,()->date("2026-02-30"));assertNull(optionalDate(""));assertThrows(IllegalArgumentException.class,()->choice("dinner; DROP", "lunch","dinner"));}
    @Test void flagsHandleMariaDbBooleanRepresentation(){assertTrue(yes(true));assertTrue(yes(1));assertTrue(yes("on"));assertFalse(yes(0));assertFalse(yes(null));}
}
