package io.github.pickledcoder.tvphotolauncher.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.pickledcoder.tvphotolauncher.model.AppInfo
import io.github.pickledcoder.tvphotolauncher.model.GoogleAccountState
import io.github.pickledcoder.tvphotolauncher.ui.home.HomeScreen
import io.github.pickledcoder.tvphotolauncher.ui.home.HomeUiState
import io.github.pickledcoder.tvphotolauncher.ui.theme.TvPhotoLauncherTheme
import org.junit.Rule
import org.junit.Test

/** Compose UI test verifying [HomeScreen] renders favorites and family calendar card. */
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_displaysFavoritesAndCalendarPrompt() {
        val state =
            HomeUiState(
                favoriteApps =
                    listOf(
                        AppInfo(
                            packageName = "com.example.stream",
                            label = "StreamApp",
                            isLeanback = true,
                            isPinned = true,
                        ),
                    ),
                accountState = GoogleAccountState(isSignedIn = false, isConfigured = true),
            )

        composeRule.setContent {
            TvPhotoLauncherTheme {
                HomeScreen(
                    state = state,
                    loadAppVisual = { null },
                    onLaunchApp = {},
                    onTogglePin = {},
                    onOpenAppInfo = {},
                    onSyncCalendar = {},
                    onOpenAllApps = {},
                    onOpenSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("Favorites").assertIsDisplayed()
        composeRule.onNodeWithText("StreamApp").assertIsDisplayed()
        composeRule.onNodeWithText("Family Calendar").assertIsDisplayed()
        composeRule.onNodeWithText("Connect Google Account").assertIsDisplayed()
    }
}
