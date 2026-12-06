package com.chronoflip.app.phase3

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherMappingTest {
    @Test fun mapsClearCloudRainSnowAndStormCodes() {
        assertEquals("Clear sky", weatherConditionLabel("0"))
        assertEquals("Partly cloudy", weatherConditionLabel("2"))
        assertEquals("Rain", weatherConditionLabel("63"))
        assertEquals("Snow", weatherConditionLabel("75"))
        assertEquals("Thunderstorm", weatherConditionLabel("95"))
    }

    @Test fun preservesUnknownCodesAndMalformedValues() {
        assertEquals("Weather code 999", weatherConditionLabel("999"))
        assertEquals("Weather code unknown", weatherConditionLabel("unknown"))
    }
}
