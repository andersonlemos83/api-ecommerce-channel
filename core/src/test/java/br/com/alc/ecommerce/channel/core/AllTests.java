package br.com.alc.ecommerce.channel.core;

import org.junit.platform.suite.api.SelectClasses;
import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SuiteDisplayName;

@Suite
@SelectClasses({
        ArchitectureTest.class,
        UnitTests.class
})
@SuppressWarnings("squid:S2187")
@SuiteDisplayName("Suite that gathers all unit and architecture tests")
public class AllTests {

}