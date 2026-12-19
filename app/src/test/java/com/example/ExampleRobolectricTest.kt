package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.EXPECTED_DEBUG_SHA1
import com.example.data.auth.FIREBASE_AUTH_REDIRECT_URL
import com.example.data.auth.formatProviderAuthError
import com.example.data.auth.formatSignInFailureMessage
import com.example.data.repository.MeldinRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    val dbId = context.getString(R.string.firestore_database_id)
    val webClientId = context.getString(R.string.default_web_client_id)
    assertEquals("Meldin", appName)
    assertTrue(dbId.isNotBlank())
    assertTrue(webClientId.isNotBlank())
    assertEquals("contact.meldin@gmail.com", MeldinRepository.OWNER_ADMIN_EMAIL)
  }

  @Test
  fun `sign in failure formatting highlights sha1 mismatch even for NoCredentialException`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val mismatchMsg = formatSignInFailureMessage(
      context = context,
      e = NoCredentialException("No credentials available"),
      actualSha1Override = "11:22:33:44:55"
    )
    assertTrue(mismatchMsg.contains("11:22:33:44:55"))
    assertTrue(mismatchMsg.contains(EXPECTED_DEBUG_SHA1))

    val reauthMatchedMsg = formatSignInFailureMessage(
      context = context,
      e = GetCredentialCancellationException("[16] Account reauth failed."),
      actualSha1Override = EXPECTED_DEBUG_SHA1
    )
    assertTrue(reauthMatchedMsg.contains("[16] Account reauth failed."))
    assertTrue(reauthMatchedMsg.contains(EXPECTED_DEBUG_SHA1))
  }

  @Test
  fun `provider error formatter includes redirect url when OAuth provider is disabled`() {
    val message = formatProviderAuthError(
      providerDisplayName = "Microsoft",
      e = IllegalStateException("This operation is not allowed (OPERATION_NOT_ALLOWED)"),
      isOAuthWebProvider = true
    )
    assertTrue(message.contains("Microsoft"))
    assertTrue(message.contains(FIREBASE_AUTH_REDIRECT_URL))
  }

  @Test
  fun `formatCount and isMeldinAuthor behave accurately`() {
    assertEquals("0", com.example.ui.components.formatCount(0L))
    assertEquals("42", com.example.ui.components.formatCount(42L))
    assertEquals("1.2K", com.example.ui.components.formatCount(1250L))
    assertEquals("2M", com.example.ui.components.formatCount(2_000_000L))
    assertTrue(com.example.ui.components.isMeldinAuthor("Meldin Official"))
    assertTrue(com.example.ui.components.isMeldinAuthor("ميلدين"))
    assertTrue(com.example.ui.components.isMeldinAuthor("Owner", authorId = "uid_1", postAuthorId = "uid_1"))
    assertTrue(!com.example.ui.components.isMeldinAuthor("Random Reader", authorId = "uid_2", postAuthorId = "uid_1"))
  }

  @Test
  fun `main activity shows inline email auth by default with alternative logo buttons below`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("skip_splash_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000) {
      composeTestRule.onAllNodesWithTag("email_address_input").fetchSemanticsNodes().isNotEmpty()
    }

    // Default inline Email & Password form
    composeTestRule.onNodeWithTag("email_sign_in_tab").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("email_sign_up_tab").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("email_address_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("email_password_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("email_auth_submit_button").performScrollTo().assertIsDisplayed()

    // All four alternative logo options visible side-by-side immediately below
    composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("microsoft_sign_in_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("facebook_sign_in_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("yahoo_sign_in_button").performScrollTo().assertIsDisplayed()

    // Old expander and paid options are absent
    assertTrue(composeTestRule.onAllNodesWithTag("more_sign_in_ways_button").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("phone_sign_in_option").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("twitter_sign_in_button").fetchSemanticsNodes().isEmpty())

    // Switching to Create Account tab reveals name & confirm password fields
    composeTestRule.onNodeWithTag("email_sign_up_tab").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000) {
      composeTestRule.onAllNodesWithTag("email_confirm_password_input").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("email_display_name_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("email_confirm_password_input").performScrollTo().assertIsDisplayed()
  }
}
