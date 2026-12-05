package com.example.monsterchest.test;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Test metadata for the isolated 1.16.5 integration runner. */
@Retention(RetentionPolicy.RUNTIME)
public @interface GameTest {
    String templateName();
    int tickLimit() default 100;
}
