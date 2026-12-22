package com.ravecraft.mod.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Package rules of the shipped code (the main and client source sets). Run by ./gradlew architectureTest, part of
 * codeQuality, which passes the compiled classes in the ravecraft.mainClasses and ravecraft.clientClasses system
 * properties.
 */
@Tag("architecture")
class ArchitectureTest {
	private static final String MOD = "com.ravecraft.mod";
	private static final String CORE = MOD + ".core..";

	/**
	 * The packages of the main source set that use each other, in the Minecraft layer. To shorten, never to extend: a
	 * new pair means the dependency goes the wrong way, or needs an interface.
	 */
	private static final Set<String> KNOWN_TWO_WAY = Set.of("block blockentity", "block registry",
			"blockentity menu", "blockentity registry", "item registry", "menu registry");

	/**
	 * What each package of the main source set may use, besides the root package. A new entry is a decision about the
	 * architecture, to be made in review: prefer an interface declared by the lower package. An entry no longer used
	 * must go.
	 */
	private static final Map<String, String> LAYERS = Map.ofEntries(
			Map.entry("block", "blockentity component core recipe registry world"),
			Map.entry("blockentity", "block component core menu recipe registry world"),
			Map.entry("compat", "core recipe registry world"),
			Map.entry("component", "core"),
			Map.entry("config", "core"),
			Map.entry("item", "block component core registry world"),
			Map.entry("menu", "block blockentity core recipe registry"),
			Map.entry("mixin", "item menu network world"),
			Map.entry("network", "blockentity component config core world"),
			Map.entry("recipe", "core"),
			Map.entry("registry", "block blockentity component core item menu recipe"),
			Map.entry("world", "component config core registry"));

	private static JavaClasses main;
	private static JavaClasses client;

	@BeforeAll
	static void importClasses() {
		main = classes("ravecraft.mainClasses");
		client = classes("ravecraft.clientClasses");
	}

	private static JavaClasses classes(String property) {
		String dirs = System.getProperty(property);
		if (dirs == null || dirs.isBlank()) {
			throw new IllegalStateException("Run with ./gradlew architectureTest: " + property + " is not set");
		}
		List<Path> paths = Arrays.stream(dirs.split(File.pathSeparator)).map(Path::of).toList();
		return new ClassFileImporter().importPaths(paths);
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
	void coreFamiliesHaveNoCycles() {
		slices().matching(MOD + ".core.(*)..")
				.should().beFreeOfCycles()
				.because("a core family (audio, mixer, acoustics) must not need another one that needs it")
				.check(main);
	}

	@Test
	void theConfigKnowsNeitherTheWorldNorTheNetwork() {
		noClasses().that().resideInAPackage(MOD + ".config..")
				.should().dependOnClassesThat().resideInAnyPackage(MOD + ".world..", MOD + ".network..")
				.because("the config only reads and writes files: what uses it loads it and sends it")
				.check(main);
	}

	@Test
	void theWorldKnowsNoBlockNorItemClass() {
		noClasses().that().resideInAPackage(MOD + ".world..")
				.should().dependOnClassesThat().resideInAnyPackage(MOD + ".block..", MOD + ".blockentity..", MOD + ".item..",
						MOD + ".menu..")
				.because("blocks and items use the world's services: the world sees them through interfaces it declares")
				.check(main);
	}

	@Test
	void eachPackageUsesOnlyWhatItsLayerAllows() {
		Set<String> allowed = new TreeSet<>();
		LAYERS.forEach((from, targets) -> List.of(targets.split(" ")).forEach(to -> allowed.add(from + " -> " + to)));
		Set<String> found = new TreeSet<>();
		uses().forEach(use -> found.add(use.replace(" ", " -> ")));
		assertEquals(allowed, found);
	}

	@Test
	void theWorldFamiliesHaveNoCycles() {
		slices().matching(MOD + ".world.(*)..")
				.should().beFreeOfCycles()
				.because("the cables, the sound and the acoustics of the world must each be understandable alone")
				.check(main);
	}

	@Test
	void theClientFamiliesHaveNoCycles() {
		slices().matching(MOD + ".client.(*)..")
				.should().beFreeOfCycles()
				.because("sound, files, options, debug views and screens are layers: only one of two may use the other")
				.check(client);
	}

	@Test
	void noNewPackagesUseEachOther() {
		Set<String> uses = uses();
		Set<String> twoWay = new TreeSet<>();
		for (String use : uses) {
			String[] ends = use.split(" ");
			if (ends[0].compareTo(ends[1]) < 0 && uses.contains(ends[1] + " " + ends[0])) {
				twoWay.add(use);
			}
		}
		assertEquals(new TreeSet<>(KNOWN_TWO_WAY), twoWay);
	}

	/** Which first-level packages of the main source set use which, as {@code "block world"}. */
	private static Set<String> uses() {
		Set<String> uses = new HashSet<>();
		main.forEach(from -> from.getDirectDependenciesFromSelf().forEach(dependency -> {
			String to = dependency.getTargetClass().getPackageName();
			boolean amongPackages = to.startsWith(MOD + ".") && !from.getPackageName().equals(MOD);
			if (amongPackages && !family(to).equals(family(from.getPackageName()))) {
				uses.add(family(from.getPackageName()) + " " + family(to));
			}
		}));
		return uses;
	}

	/** The first package name after the mod's: {@code world} for {@code com.ravecraft.mod.world.audio}. */
	private static String family(String packageName) {
		return packageName.substring(MOD.length() + 1).split("\\.")[0];
	}

	@Test
	void onlyTheClientEntryPointsOpenScreens() {
		noClasses().that().resideInAnyPackage(MOD + ".client.audio..", MOD + ".client.library..", MOD + ".client.options..",
						MOD + ".client.render..", MOD + ".client.debug..", MOD + ".client.item..")
				.should().dependOnClassesThat().resideInAPackage(MOD + ".client.screen..")
				.because("sound, files and rendering must work without any screen: screens use them")
				.check(client);
	}

	@Test
	void gameLogicSendsNoPackets() {
		noClasses().that().resideInAnyPackage(MOD + ".world..", MOD + ".block..", MOD + ".blockentity..", MOD + ".item..")
				.should().dependOnClassesThat().resideInAPackage(MOD + ".network..")
				.because("game logic reports changes through an interface that the network package implements")
				.check(main);
	}
}
