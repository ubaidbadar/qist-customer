package pk.qist.customer

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pk.qist.customer.documents.DocumentsEmptyState
import pk.qist.customer.ui.theme.QistTheme

@RunWith(AndroidJUnit4::class)
class DocumentsEmptyStateTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptyStateExplainsTheRetailerUploadPolicy() {
        var canUpload by mutableStateOf(false)
        compose.setContent { QistTheme { DocumentsEmptyState(canUpload) } }
        compose.onNodeWithText("No documents yet").assertIsDisplayed()
        compose.onNodeWithText("Your retailer has not enabled customer document uploads.").assertIsDisplayed()
        compose.runOnIdle { canUpload = true }
        compose.onNodeWithText("Documents you submit for this plan will appear here.").assertIsDisplayed()
        compose.onNodeWithText("Your retailer has not enabled customer document uploads.").assertDoesNotExist()
    }
}
