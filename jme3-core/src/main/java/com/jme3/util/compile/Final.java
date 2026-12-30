package com.jme3.util.compile;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field that is assigned only by the constructors and by methods marked {@link
 * FinalWriter}, so it is effectively final but cannot be declared final.
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.FIELD)
public @interface Final {}
