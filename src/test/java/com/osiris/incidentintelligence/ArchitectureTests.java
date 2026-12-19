package com.osiris.incidentintelligence;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

class ArchitectureTests {

	private static final String ROOT = OsirisApplication.class.getPackageName();
	private static final String INCIDENT = ROOT + ".incident";
	private static final String DOMAIN = INCIDENT + ".domain..";
	private static final String APPLICATION = INCIDENT + ".application..";
	private static final String GRAPHQL = INCIDENT + ".infrastructure.graphql..";
	private static final String PERSISTENCE = INCIDENT + ".infrastructure.persistence..";

	private static final JavaClasses PRODUCTION = new ClassFileImporter()
			.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
			.importPackages(ROOT);

	@Test
	void incidentCodeBelongsToAnArchitecturalLayer() {
		classes().that().resideInAPackage(INCIDENT + "..")
				.should().resideInAnyPackage(DOMAIN, APPLICATION, INCIDENT + ".infrastructure..")
				.check(PRODUCTION);
	}

	@Test
	void domainUsesOnlyPlainJavaAndItsOwnTypes() {
		classes().that().resideInAPackage(DOMAIN)
				.should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMAIN)
				.check(PRODUCTION);
	}

	@Test
	void applicationUsesOnlyDomainAndReactiveContracts() {
		classes().that().resideInAPackage(APPLICATION)
				.should().onlyDependOnClassesThat().resideInAnyPackage(
						"java..", DOMAIN, APPLICATION, "reactor.core.publisher..", "org.reactivestreams..")
				.check(PRODUCTION);
	}

	@Test
	void coreHasNoJdbcDependencies() {
		noClasses().that().resideInAnyPackage(DOMAIN, APPLICATION)
				.should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..")
				.check(PRODUCTION);
	}

	@Test
	void graphQlDoesNotAccessPersistence() {
		noClasses().that().resideInAPackage(GRAPHQL)
				.should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, INCIDENT + ".application.port.out..",
						"org.springframework.data..", "org.springframework.r2dbc..", "io.r2dbc..")
				.check(PRODUCTION);
	}

	@Test
	void graphQlControllersAccessApplicationOnlyThroughInputPorts() {
		classes().that().resideInAPackage(GRAPHQL).and().haveSimpleNameEndingWith("Controller")
				.should().onlyDependOnClassesThat().resideInAnyPackage(GRAPHQL, DOMAIN, INCIDENT + ".application.port.in..",
						"java..", "org.springframework.graphql..", "org.springframework.stereotype..",
						"jakarta.validation..", "reactor.core.publisher..")
				.check(PRODUCTION);
	}

	@Test
	void persistenceAdaptersImplementOutputPorts() {
		classes().that().resideInAPackage(PERSISTENCE).and().haveSimpleNameEndingWith("Adapter")
				.should().implement(resideInAPackage(INCIDENT + ".application.port.out.."))
				.check(PRODUCTION);
	}

	@Test
	void productionPackagesAreAcyclic() {
		slices().matching("(**)").should().beFreeOfCycles().check(PRODUCTION);
	}
}
