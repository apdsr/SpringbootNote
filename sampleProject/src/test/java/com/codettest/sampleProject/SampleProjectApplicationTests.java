package com.codettest.sampleProject;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Starts the whole context once. It fails when a bean cannot be created,
 * a query method name is wrong, or an entity mapping is invalid.
 *
 * Follow-up question:
 *
 * Q: Why keep an empty test?
 * A: It is the cheapest check that the app can start. Slice tests do not load
 *    every bean, so a wiring error can pass them and still break startup.
 */
@SpringBootTest
class SampleProjectApplicationTests {

	@Test
	void contextLoads() {

	}

}
