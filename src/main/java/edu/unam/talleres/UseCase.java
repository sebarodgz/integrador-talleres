package edu.unam.talleres;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca un método de prueba con el caso de uso y el escenario que verifica.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface UseCase {

    String id();

    String scenario() default "Main Success Scenario";

    String[] businessRules() default {};
}
