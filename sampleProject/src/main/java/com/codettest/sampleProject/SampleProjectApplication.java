package com.codettest.sampleProject;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Interview: the entry point, and the reason every other class is found.
 *
 * Say this:
 * "@SpringBootApplication is @Configuration, @EnableAutoConfiguration, and
 * @ComponentScan together. The scan starts at this package, so controller,
 * service, repository, utility, and exception are all picked up. Entities and
 * Spring Data repositories are found the same way, so I do not add
 * @EntityScan or @EnableJpaRepositories."
 *
 * Layers, top to bottom:
 * controller  — HTTP only. Maps requests to DTOs and calls a service.
 * utility     — request and response records, and the global exception handler.
 * service     — business rules. Throws exceptions from the exception package.
 * repository  — Spring Data interfaces. Derived queries and @Query.
 * model       — JPA entities and their mappings.
 * exception   — one class per failure the API reports.
 *
 * Follow-up questions:
 *
 * Q: A bean is in com.codettest.other. Is it found?
 * A: No. It is outside the scan root. Startup fails with
 *    NoSuchBeanDefinitionException where it is injected. Move it under this
 *    package, or set scanBasePackages.
 *
 * Q: Why not put @EnableJpaRepositories on this class?
 * A: Boot already enables it. On the main class it also applies to test
 *    slices. @WebMvcTest then tries to build repositories without an
 *    EntityManagerFactory and fails. This project hit that error.
 *
 * Q: How does auto-configuration decide what to create?
 * A: Conditions. @ConditionalOnClass checks the classpath, and
 *    @ConditionalOnMissingBean backs off if I defined my own bean. H2 is on the
 *    classpath and no DataSource is defined, so Boot creates one. Running with
 *    --debug prints which conditions matched.
 *
 * Q: What does SpringApplication.run do?
 * A: Creates the ApplicationContext, registers and creates the singleton beans,
 *    and starts embedded Tomcat on port 8080.
 *
 * Q: Default bean scope?
 * A: Singleton, one instance per context. That is why services hold no
 *    per-request state in fields.
 */
@SpringBootApplication
public class SampleProjectApplication {

	public static void main(String[] args) {
		SpringApplication.run(SampleProjectApplication.class, args);
	}

}
