package com.ravecraft.mod.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Package rules of the shipped code (the main source set). Run by ./gradlew architectureTest, part of codeQuality,
 * which passes the compiled classes in the ravecraft.mainClasses system property.
 */
@Tag("architecture")
class ArchitectureTest {
	private static final String MOD = "com.ravecraft.mod";
	private static final String CORE = MOD + ".core..";

	private static JavaClasses main;

	@BeforeAll
	static void importMainClasses() {
		String dirs = System.getProperty("ravecraft.mainClasses");
		if (dirs == null || dirs.isBlank()) {
			throw new IllegalStateException("Run with ./gradlew architectureTest: ravecraft.mainClasses is not set");
		}
		List<Path> paths = Arrays.stream(dirs.split(File.pathSeparator)).map(Path::of).toList();
		main = new ClassFileImporter().importPaths(paths);
	}

	@Test
	void coreIsPureJava() {
		noClasses().that().resideInAPackage(CORE)
				.should().dependOnClassesThat().resideInAnyPackage("net.minecraft..", "net.fabricmc..", "com.mojang..")
				.because("core holds the logic tested by plain JUnit, without the game")
				.check(main);
	}

	@Test
	void coreUsesNoOtherPackageOfTheMod() {
		noClasses().that().resideInAPackage(CORE)
				.should().dependOnClassesThat(resideInAPackage(MOD + "..").and(resideOutsideOfPackage(CORE)))
				.because("the game adapts core to Minecraft, never the other way round")
				.check(main);
	}

	@Test
	void sharedCodeNeverTouchesTheClient() {
		noClasses().should().dependOnClassesThat()
				.resideInAnyPackage("net.minecraft.client..", MOD + ".client..", MOD + ".datagen..")
				.because("the main source set also runs on dedicated servers, which have no client classes")
				.check(main);
	}

	@Test
	void corePackagesHaveNoCycles() {
		slices().matching(MOD + ".core.(**)")
				.should().beFreeOfCycles()
				.because("each core package must be understandable and testable without the packages that use it")
				.check(main);
	}

	@Test
	void gameLogicSendsNoPackets() {
		noClasses().that().resideInAnyPackage(MOD + ".world..", MOD + ".block..", MOD + ".blockentity..", MOD + ".item..")
				.should().dependOnClassesThat().resideInAPackage(MOD + ".network..")
				.because("game logic reports changes through an interface that the network package implements")
				.check(main);
	}
}
