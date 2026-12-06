package com.homa.quality;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Tag;

/** Every {@code @Tag} on a class or method in the given packages, repeated tags and nested classes included. */
final class TestTags {

    private TestTags() {}

    static Set<String> in(String... packages) {
        Set<String> tags = new TreeSet<>();
        for (JavaClass javaClass : new ClassFileImporter().importPackages(packages)) {
            Class<?> type = javaClass.reflect();
            collect(tags, type.getAnnotationsByType(Tag.class));
            for (Method method : type.getDeclaredMethods()) {
                collect(tags, method.getAnnotationsByType(Tag.class));
            }
        }
        return tags;
    }

    private static void collect(Set<String> tags, Tag[] found) {
        Arrays.stream(found).map(Tag::value).forEach(tags::add);
    }
}
