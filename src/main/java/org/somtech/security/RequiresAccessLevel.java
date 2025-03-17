package org.somtech.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation to mark methods that require specific access levels
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresAccessLevel {
    /**
     * The access level(s) required to access the method
     * Level 0 is the highest access level, with increasing levels having less access
     */
    int[] value();

    /**
     * If true, requires all specified levels; if false, any level is sufficient
     * Default is false (any of the specified levels grants access)
     */
    boolean allLevels() default false;

    /**
     * If true, only allows the exact specified levels (not higher levels)
     * Default is false (higher access levels also grant access)
     */
    boolean exactLevel() default false;
}