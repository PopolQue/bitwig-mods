package patchbaymods.gridblueprints;

import static patchbaymods.gridblueprints.TestRunner.check;
import static patchbaymods.gridblueprints.TestRunner.eq;

import java.util.List;

final class VocabularyTest {

    static void testCategoryRoundTripsAndDefaultsToEmpty() {
        eq("", BlueprintTest.sample().category());
        eq("Filter", Blueprint.fromJson(BlueprintTest.sample().withCategory("Filter").toJson()).category());
    }

    static void testChoicesMergeDefaultsWithUsedValuesWithoutCaseDuplicates() {
        List<String> merged = Vocabulary.merge(List.of("Filter", "LFO"), List.of("lfo", "My Thing", "Filter", " "));
        eq(List.of("Filter", "LFO", "My Thing"), merged); // sorted, case-insensitive duplicates and blanks dropped
    }

    static void testDefaultsAreSortedAndNonEmpty() {
        check(Vocabulary.DEFAULT_CATEGORIES.size() >= 8, "categories: " + Vocabulary.DEFAULT_CATEGORIES);
        check(Vocabulary.DEFAULT_TAGS.size() >= 10, "tags: " + Vocabulary.DEFAULT_TAGS);
        eq(Vocabulary.merge(Vocabulary.DEFAULT_TAGS, List.of()), Vocabulary.DEFAULT_TAGS);
    }

    static void testToggleAddsAndRemovesIgnoringCase() {
        eq(List.of("bass", "pad"), Vocabulary.toggle(List.of("bass"), "pad"));
        eq(List.of("pad"), Vocabulary.toggle(List.of("Bass", "pad"), "bass"));
        eq(List.of("bass"), Vocabulary.toggle(List.of(), " bass "));
        eq(List.of(), Vocabulary.toggle(List.of(), "  "));
    }

    static void testContainsIgnoresCase() {
        check(Vocabulary.contains(List.of("Bass"), "bass"), "case-insensitive");
        check(!Vocabulary.contains(List.of("Bass"), "pad"), "absent");
    }
}
