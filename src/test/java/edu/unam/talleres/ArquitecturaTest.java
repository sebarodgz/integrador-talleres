package edu.unam.talleres;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(
    packages = "edu.unam.talleres",
    importOptions = ImportOption.DoNotIncludeTests.class
)
public class ArquitecturaTest {

    @ArchTest
    static final ArchRule sinDependenciasCirculares =
        slices()
            .matching("edu.unam.talleres.(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule dependenciasEntreCapas =
        layeredArchitecture()
            .consideringOnlyDependenciesInLayers()

            .layer("Controlador").definedBy("..controlador..")
            .layer("Servicio").definedBy("..servicio..")
            .layer("Modelo").definedBy("..modelo..")
            .layer("Repositorio").definedBy("..repositorio..")
            .layer("DTO").definedBy("..dto..")

            .whereLayer("Controlador")
                .mayOnlyAccessLayers("Servicio", "Modelo", "DTO")

            .whereLayer("Servicio")
                .mayOnlyAccessLayers("Repositorio", "Modelo", "DTO")

            .whereLayer("Repositorio")
                .mayOnlyAccessLayers("Modelo")

            .whereLayer("Modelo")
                .mayNotAccessAnyLayer()

            .whereLayer("DTO")
                .mayNotAccessAnyLayer();
}