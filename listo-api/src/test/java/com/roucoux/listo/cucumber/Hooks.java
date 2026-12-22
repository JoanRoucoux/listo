package com.roucoux.listo.cucumber;

import io.cucumber.java.Before;

public class Hooks {
    @Before
    public void resetMarketData() {
        CucumberSpringConfiguration.MARKET_DATA.resetAll();
    }
}
