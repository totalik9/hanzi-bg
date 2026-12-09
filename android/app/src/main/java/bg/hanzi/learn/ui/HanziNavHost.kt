package bg.hanzi.learn.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import bg.hanzi.learn.R
import bg.hanzi.learn.data.content.LevelSelection
import bg.hanzi.learn.ui.lesson.LessonScreen
import bg.hanzi.learn.ui.path.PathScreen
import bg.hanzi.learn.ui.screens.dictionary.DictionaryScreen
import bg.hanzi.learn.ui.screens.grammar.GrammarScreen
import bg.hanzi.learn.ui.screens.levels.LevelPickerScreen
import bg.hanzi.learn.ui.screens.practice.PracticeScreen
import bg.hanzi.learn.ui.screens.review.ReviewScreen
import bg.hanzi.learn.ui.theme.HanziTheme

private sealed class Tab(
    val route: String,
    val icon: ImageVector,
    val labelRes: Int,
) {
    data object Path : Tab("path", Icons.Filled.Home, R.string.nav_learn)
    data object Dictionary : Tab("dictionary", Icons.Filled.Search, R.string.nav_dict)
}

private val tabs = listOf(
    Tab.Path,
    Tab.Dictionary,
)

private const val LEVEL_ARG = LevelSelection.ARGUMENT

private fun levelArgument() = navArgument(LEVEL_ARG) {
    type = NavType.StringType
    defaultValue = LevelSelection.DEFAULT
}

private data class MoreItem(
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String,
    val onClick: () -> Unit,
)

private const val LESSON_ROUTE = "lesson"
private const val LESSON_KEY = "lessonKey"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HanziNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    var moreOpen by remember { mutableStateOf(false) }

    val route = currentDestination?.route?.substringBefore("?")
    val isRootTab = route == Tab.Path.route || route == Tab.Dictionary.route
    val inLesson = route?.startsWith(LESSON_ROUTE) == true

    val topBarTitle = when (route) {
        Tab.Path.route -> stringResource(R.string.app_name)
        Tab.Dictionary.route -> stringResource(R.string.nav_dict)
        "review" -> stringResource(R.string.more_review)
        "practice" -> stringResource(R.string.more_practice)
        "grammar" -> stringResource(R.string.more_grammar)
        "levels" -> stringResource(R.string.levels_title)
        else -> stringResource(R.string.app_name)
    }

    val moreItems = listOf(
        MoreItem(
            R.string.more_review,
            Icons.Filled.Refresh,
            "more_review",
        ) {
            navController.navigate("review?level=${LevelSelection.DEFAULT}")
        },
        MoreItem(
            R.string.more_practice,
            Icons.Filled.Edit,
            "more_practice",
        ) {
            navController.navigate("practice?level=${LevelSelection.DEFAULT}")
        },
        MoreItem(
            R.string.more_grammar,
            Icons.AutoMirrored.Filled.List,
            "more_grammar",
        ) {
            navController.navigate("grammar")
        },
        MoreItem(
            R.string.more_levels,
            Icons.AutoMirrored.Filled.List,
            "more_levels",
        ) {
            navController.navigate("levels")
        },
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (!inLesson) {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                text = topBarTitle,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        navigationIcon = {
                            if (!isRootTab) {
                                IconButton(
                                    onClick = { navController.navigateUp() },
                                    modifier = Modifier.testTag("nav_back"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.nav_back),
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isRootTab) {
                                IconButton(
                                    onClick = { moreOpen = true },
                                    modifier = Modifier.testTag("more_menu"),
                                ) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.more_menu),
                                    )
                                }
                                DropdownMenu(
                                    expanded = moreOpen,
                                    onDismissRequest = { moreOpen = false },
                                ) {
                                    moreItems.forEach { item ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = stringResource(item.labelRes),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                )
                                            },
                                            onClick = {
                                                moreOpen = false
                                                item.onClick()
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    item.icon,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            },
                                            modifier = Modifier.testTag(item.tag),
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                    HorizontalDivider(color = HanziTheme.semanticColors.cardBorder, thickness = 1.dp)
                }
            }
        },
        bottomBar = {
            if (!inLesson) {
                Column {
                    HorizontalDivider(color = HanziTheme.semanticColors.cardBorder, thickness = 1.dp)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route?.substringBefore("?") == tab.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Tab.Path.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Tab.Path.route) {
                PathScreen(
                    onOpenLesson = { key -> navController.navigate("lesson/$key") },
                    onOpenReview = {
                        navController.navigate("review?level=${LevelSelection.DEFAULT}")
                    },
                    onOpenLevels = { navController.navigate("levels") },
                )
            }

            composable(
                route = "$LESSON_ROUTE/{$LESSON_KEY}",
                arguments = listOf(navArgument(LESSON_KEY) { type = NavType.StringType }),
            ) { entry ->
                val key = entry.arguments?.getString(LESSON_KEY).orEmpty()
                LessonScreen(
                    lessonKey = key,
                    onFinished = { navController.popBackStack() },
                    onOpenNextLesson = { nextKey ->
                        navController.navigate("$LESSON_ROUTE/$nextKey") {
                            popUpTo("$LESSON_ROUTE/{$LESSON_KEY}") { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onBack = { navController.navigateUp() },
                )
            }

            composable(Tab.Dictionary.route) { DictionaryScreen() }

            composable("levels") {
                LevelPickerScreen(
                    onOpenReview = { level ->
                        navController.navigate("review?level=$level")
                    },
                    onOpenPractice = { level ->
                        navController.navigate("practice?level=$level")
                    },
                )
            }

            composable(
                route = "review?$LEVEL_ARG={$LEVEL_ARG}",
                arguments = listOf(levelArgument()),
            ) { entry ->
                ReviewScreen(
                    level = entry.arguments?.getString(LEVEL_ARG),
                    onBack = { navController.navigateUp() },
                )
            }

            composable(
                route = "practice?$LEVEL_ARG={$LEVEL_ARG}",
                arguments = listOf(levelArgument()),
            ) { entry ->
                PracticeScreen(level = entry.arguments?.getString(LEVEL_ARG))
            }

            composable("grammar") { GrammarScreen() }
        }
    }
}
