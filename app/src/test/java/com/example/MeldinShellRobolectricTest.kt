package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.ContentType
import com.example.data.model.FeedFilter
import com.example.data.model.Post
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.taxonomy.DefaultTaxonomy
import com.example.localization.LocalMeldinStrings
import com.example.localization.getStringsForLanguage
import com.example.ui.components.HomeFeedScreen
import com.example.ui.components.PublishScreen
import com.example.ui.components.VerificationCenterDialog
import com.example.ui.theme.MeldinTheme
import com.example.ui.theme.ThemePreference
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MeldinShellRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `home route constant and core screens render cleanly`() {
        assertEquals("home", MeldinRoutes.ROUTE_HOME)
        assertEquals("explore", MeldinRoutes.ROUTE_EXPLORE)
        assertEquals("publish", MeldinRoutes.ROUTE_PUBLISH)
        assertEquals("library", MeldinRoutes.ROUTE_LIBRARY)
        assertEquals("account", MeldinRoutes.ROUTE_ACCOUNT)

        val posts = listOf(
            Post(
                id = "art1",
                authorId = "creator_1",
                authorName = "Dr. Sara",
                authorVerified = true,
                type = ContentType.ARTICLE.name,
                title = "Intro to Calculus",
                description = "Derivatives made intuitive",
                category = "Mathematics",
                categoryId = "mathematics"
            )
        )
        val profiles = listOf(
            UserProfile(id = "creator_1", uid = "creator_1", displayName = "Dr. Sara", verified = true)
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalMeldinStrings provides getStringsForLanguage("en")) {
                MeldinTheme(themePreference = ThemePreference.LIGHT) {
                    HomeFeedScreen(
                        currentUserId = "u1",
                        postsState = UiState.Success(posts),
                        profiles = profiles,
                        followingIds = emptySet(),
                        savedPostIds = emptySet(),
                        likedPostIds = emptySet(),
                        dislikedPostIds = emptySet(),
                        feedFilter = FeedFilter.FOR_YOU,
                        userInterests = emptySet(),
                        selectedCountryCode = "EG",
                        locationDiscoveryEnabled = false,
                        searchQuery = "",
                        unreadNotificationsCount = 2,
                        languageCode = "en",
                        onSelectFilter = {},
                        onSearchQueryChange = {},
                        onOpenNotifications = {},
                        onOpenLocationSettings = {},
                        onOpenPost = {},
                        onOpenCreatorProfile = {},
                        onToggleFollow = {},
                        onToggleLike = {},
                        onToggleDislike = {},
                        onToggleSave = { _, _ -> },
                        onSharePost = {},
                        onReportPost = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Intro to Calculus").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_notifications_button").assertIsDisplayed()
    }

    @Test
    fun `open publish screen renders compose, drafts, and my publications tabs`() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalMeldinStrings provides getStringsForLanguage("en")) {
                MeldinTheme(themePreference = ThemePreference.LIGHT) {
                    PublishScreen(
                        categories = DefaultTaxonomy.categories,
                        drafts = emptyList(),
                        myPublishedPosts = emptyList(),
                        editingPost = null,
                        editingDraft = null,
                        isSuspended = false,
                        isBusy = false,
                        defaultCountryCode = "EG",
                        languageCode = "en",
                        onPublishNew = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onUpdatePost = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onSaveDraft = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onDeleteDraft = {},
                        onEditPost = {},
                        onDeletePost = {},
                        onEditDraft = {},
                        onClearEditing = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("publish_title_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_draft_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("publish_submit_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `verification center dialog renders form for unverified users`() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalMeldinStrings provides getStringsForLanguage("en")) {
                MeldinTheme(themePreference = ThemePreference.LIGHT) {
                    VerificationCenterDialog(
                        profile = UserProfile(id = "u1", uid = "u1", displayName = "Alex Learner"),
                        applications = emptyList(),
                        defaultFullName = "Alex Learner",
                        isBusy = false,
                        onSubmit = { _, _, _, _, _, _ -> },
                        onSubmitAdditionalInfo = { _, _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Not Submitted").assertIsDisplayed()
    }
}
