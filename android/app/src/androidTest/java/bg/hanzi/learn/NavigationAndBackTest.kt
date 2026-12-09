package bg.hanzi.learn

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import bg.hanzi.learn.data.content.ContentDatabaseProvider
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies that every primary and secondary UI screen in Hanzi BG is
 * reachable by clicking its interactive elements AND cleanly returns to
 * the previous screen via its back navigation control.
 */
@RunWith(AndroidJUnit4::class)
class NavigationAndBackTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    companion object {
        @JvmStatic
        @BeforeClass
        fun useTheFixtureDatabase() {
            ContentDatabaseProvider.testOverridePath = TestContent.install()
        }
    }

    private fun waitForPath() {
        composeRule.waitUntil(timeoutMillis = 60_000) {
            val onboarding = composeRule.onAllNodesWithText("За изпит HSK")
                .fetchSemanticsNodes().isNotEmpty()
            val path = composeRule.onAllNodesWithText("Следващият урок")
                .fetchSemanticsNodes().isNotEmpty()
            onboarding || path
        }
        if (composeRule.onAllNodesWithText("За изпит HSK").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onAllNodesWithText("За изпит HSK")[0].performClick()
            composeRule.onNodeWithText("Напред").performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("15 минути")[0].performClick()
            composeRule.onNodeWithText("Към уроците").performClick()
            composeRule.waitForIdle()
        }
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithText("Следващият урок")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openMoreItem(tag: String) {
        composeRule.onNodeWithTag("more_menu", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun lessonOpensAndBackButtonReturnsToPath() {
        waitForPath()
        composeRule.onNodeWithText("Започни урока").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "lesson must open at step 1",
            composeRule.onAllNodesWithText("1. Чуй и произнеси").fetchSemanticsNodes().isNotEmpty(),
        )
        composeRule.onNodeWithTag("lesson_back", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Следващият урок")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun allMoreMenuDestinationsReturnToPathViaBackButton() {
        waitForPath()
        for (tag in listOf("more_review", "more_practice", "more_grammar", "more_levels")) {
            openMoreItem(tag)
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag("nav_back", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("nav_back", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithText("Следващият урок")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test
    fun levelsToPracticeReturnsToLevelsThenToPath() {
        waitForPath()
        openMoreItem("more_levels")
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Упражнения").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Упражнения")[0].performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Произнеси думата:")
                .fetchSemanticsNodes().isNotEmpty()
        }
        // Back from Practice -> Levels.
        composeRule.onNodeWithTag("nav_back", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Избери ниво").fetchSemanticsNodes().isNotEmpty()
        }
        // Back from Levels -> Path.
        composeRule.onNodeWithTag("nav_back", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Следващият урок")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun dictionaryWordOpensDetailAndBackReturnsToList() {
        waitForPath()
        composeRule.onNodeWithTag("nav_dictionary", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("здравей").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("здравей")[0].performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("dict_detail_back", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dict_detail_back", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(
            "dictionary browse title must reappear after closing detail",
            composeRule.onAllNodesWithText("Честите думи").fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun grammarPointOpensDetailAndBackReturnsToListThenPath() {
        waitForPath()
        openMoreItem("more_grammar")
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Стандартно отричане", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Стандартно отричане", substring = true)[0].performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag("grammar_detail_back", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("grammar_detail_back", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_back", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Следващият урок")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun currentUnitHeaderCollapsesAndReExpands() {
        waitForPath()
        composeRule.onNodeWithTag("path_list")
            .performScrollToNode(hasTestTag("unit_fixture"))
        composeRule.waitForIdle()
        assertTrue(
            "current unit starts expanded",
            composeRule.onAllNodesWithText("Първи урок").fetchSemanticsNodes().isNotEmpty(),
        )
        composeRule.onNodeWithTag("unit_fixture").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "clicking current unit header must collapse it",
            composeRule.onAllNodesWithText("Първи урок").fetchSemanticsNodes().isEmpty(),
        )
        composeRule.onNodeWithTag("unit_fixture").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "clicking again must re-expand it",
            composeRule.onAllNodesWithText("Първи урок").fetchSemanticsNodes().isNotEmpty(),
        )
    }
}
