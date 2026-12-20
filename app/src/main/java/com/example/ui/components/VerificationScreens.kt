package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserProfile
import com.example.data.model.VerificationApplication
import com.example.data.model.VerificationStatus
import com.example.localization.LocalMeldinStrings
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun VerificationStatusLabel(status: VerificationStatus): String {
    val strings = LocalMeldinStrings.current
    return when (status) {
        VerificationStatus.NOT_SUBMITTED -> strings.statusNotSubmitted
        VerificationStatus.PENDING_REVIEW -> strings.statusPendingReview
        VerificationStatus.UNDER_REVIEW -> strings.statusUnderReview
        VerificationStatus.ADDITIONAL_INFO_REQUIRED -> strings.statusNeedsInfo
        VerificationStatus.APPROVED -> strings.statusApproved
        VerificationStatus.REJECTED -> strings.statusRejected
    }
}

@Composable
fun VerificationCenterDialog(
    profile: UserProfile?,
    applications: List<VerificationApplication>,
    defaultFullName: String,
    isBusy: Boolean,
    onSubmit: (
        fullName: String,
        username: String,
        bio: String,
        reason: String,
        evidenceLinks: List<String>,
        additionalInfo: String
    ) -> Unit,
    onSubmitAdditionalInfo: (VerificationApplication, String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    val latestApp = applications.firstOrNull()
    val latestStatus = latestApp?.resolvedStatus() ?: if (profile?.verified == true) {
        VerificationStatus.APPROVED
    } else {
        VerificationStatus.NOT_SUBMITTED
    }
    val hasActive = VerificationStatus.isActiveApplication(latestStatus)

    var showNewForm by remember(latestStatus) {
        mutableStateOf(latestStatus == VerificationStatus.NOT_SUBMITTED)
    }
    var fullName by remember(defaultFullName) { mutableStateOf(defaultFullName) }
    var username by remember(profile) { mutableStateOf(profile?.username.orEmpty()) }
    var bio by remember(profile) { mutableStateOf(profile?.bio.orEmpty()) }
    var reason by remember { mutableStateOf("") }
    var evidenceRaw by remember { mutableStateOf("") }
    var additionalInfo by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                Surface(tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.verificationCenter,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.verificationSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Current status card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (latestStatus) {
                                    VerificationStatus.APPROVED -> Icons.Filled.CheckCircle
                                    VerificationStatus.ADDITIONAL_INFO_REQUIRED -> Icons.Filled.Info
                                    else -> Icons.Filled.HourglassTop
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = VerificationStatusLabel(latestStatus),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        if (latestApp != null) {
                            val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
                            latestApp.createdAt?.toDate()?.let {
                                Text("${strings.submittedOn}: ${fmt.format(it)}", style = MaterialTheme.typography.bodySmall)
                            }
                            latestApp.updatedAt?.toDate()?.let {
                                Text("${strings.lastUpdated}: ${fmt.format(it)}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (latestApp.adminFeedback.isNotBlank()) {
                                HorizontalDivider()
                                Text(strings.adminFeedback, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(latestApp.adminFeedback, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (latestApp.requestedInfo.isNotBlank()) {
                                Text(latestApp.requestedInfo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Respond to Additional Info Request
                if (latestApp != null && latestStatus == VerificationStatus.ADDITIONAL_INFO_REQUIRED) {
                    OutlinedTextField(
                        value = additionalInfo,
                        onValueChange = { additionalInfo = it },
                        label = { Text(strings.additionalInfoLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = evidenceRaw,
                        onValueChange = { evidenceRaw = it },
                        label = { Text(strings.evidenceLinksLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val links = (latestApp.evidenceLinks + evidenceRaw.lines().map { it.trim() }.filter { it.isNotBlank() }).distinct()
                            onSubmitAdditionalInfo(latestApp, additionalInfo, links)
                        },
                        enabled = !isBusy && additionalInfo.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(strings.sendAdditionalInfo)
                    }
                }

                // Allow resubmission after rejection
                if (!hasActive && latestStatus == VerificationStatus.REJECTED && !showNewForm) {
                    Button(
                        onClick = { showNewForm = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(strings.resubmitApplication)
                    }
                }

                // New Verification Application Form
                if (showNewForm && !hasActive && latestStatus != VerificationStatus.APPROVED) {
                    Text(
                        text = strings.requestVerification,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(strings.fullNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("verification_fullname_input")
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(strings.usernameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("verification_username_input")
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text(strings.bioLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(strings.verificationReasonLabel) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("verification_reason_input")
                    )
                    OutlinedTextField(
                        value = evidenceRaw,
                        onValueChange = { evidenceRaw = it },
                        label = { Text(strings.evidenceLinksLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = additionalInfo,
                        onValueChange = { additionalInfo = it },
                        label = { Text(strings.additionalInfoLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    formError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            if (fullName.trim().length < 2 || username.trim().length < 2 || reason.trim().length < 10) {
                                formError = "Please enter your name, username, and at least 10 characters explaining your request."
                            } else {
                                formError = null
                                onSubmit(
                                    fullName.trim(),
                                    username.trim(),
                                    bio.trim(),
                                    reason.trim(),
                                    evidenceRaw.lines().map { it.trim() }.filter { it.isNotBlank() },
                                    additionalInfo.trim()
                                )
                                showNewForm = false
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("verification_submit_button")
                    ) {
                        Text(strings.submitApplication)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminVerificationPanel(
    applications: List<VerificationApplication>,
    onUpdateStatus: (VerificationApplication, VerificationStatus, String, String, String) -> Unit
) {
    val strings = LocalMeldinStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<VerificationStatus?>(null) }
    var selectedApp by remember { mutableStateOf<VerificationApplication?>(null) }

    val filtered = remember(applications, searchQuery, statusFilter) {
        applications.filter { app ->
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                app.username.lowercase().contains(q) ||
                app.fullName.lowercase().contains(q) ||
                app.id.lowercase().contains(q)
            val matchesStatus = statusFilter == null || app.resolvedStatus() == statusFilter
            matchesQuery && matchesStatus
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search username or ID...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = statusFilter == null,
                onClick = { statusFilter = null },
                label = { Text(strings.allCategories) }
            )
            listOf(
                VerificationStatus.PENDING_REVIEW,
                VerificationStatus.UNDER_REVIEW,
                VerificationStatus.ADDITIONAL_INFO_REQUIRED,
                VerificationStatus.APPROVED,
                VerificationStatus.REJECTED
            ).forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = if (statusFilter == st) null else st },
                    label = { Text(VerificationStatusLabel(st), maxLines = 1) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Text("No matching verification applications.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            filtered.forEach { app ->
                Card(
                    onClick = { selectedApp = app },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${app.fullName} (@${app.username})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(VerificationStatusLabel(app.resolvedStatus()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(app.reason, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        var feedback by remember(app.id) { mutableStateOf(app.adminFeedback) }
        var requestedInfo by remember(app.id) { mutableStateOf(app.requestedInfo) }
        var internalNotes by remember(app.id) { mutableStateOf(app.internalNotes) }

        AlertDialog(
            onDismissRequest = { selectedApp = null },
            title = { Text("${app.fullName} (@${app.username})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Status: ${VerificationStatusLabel(app.resolvedStatus())}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("ID: ${app.id}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (app.bio.isNotBlank()) Text("Bio: ${app.bio}", style = MaterialTheme.typography.bodySmall)
                    Text("Reason: ${app.reason}", style = MaterialTheme.typography.bodyMedium)
                    if (app.evidenceLinks.isNotEmpty()) {
                        Text("Evidence:\n${app.evidenceLinks.joinToString("\n")}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (app.additionalInfo.isNotBlank()) {
                        Text("Additional info: ${app.additionalInfo}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = feedback,
                        onValueChange = { feedback = it },
                        label = { Text(strings.adminFeedback) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = requestedInfo,
                        onValueChange = { requestedInfo = it },
                        label = { Text(strings.requestInfo) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = internalNotes,
                        onValueChange = { internalNotes = it },
                        label = { Text(strings.internalNotes) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = {
                            onUpdateStatus(app, VerificationStatus.APPROVED, feedback, "", internalNotes)
                            selectedApp = null
                        }) { Text(strings.approve) }
                        OutlinedButton(onClick = {
                            onUpdateStatus(app, VerificationStatus.UNDER_REVIEW, feedback, requestedInfo, internalNotes)
                            selectedApp = null
                        }) { Text(strings.statusUnderReview) }
                        OutlinedButton(onClick = {
                            onUpdateStatus(app, VerificationStatus.ADDITIONAL_INFO_REQUIRED, feedback, requestedInfo.ifBlank { "Please provide additional supporting proof." }, internalNotes)
                            selectedApp = null
                        }) { Text(strings.requestInfo) }
                        Button(
                            onClick = {
                                onUpdateStatus(app, VerificationStatus.REJECTED, feedback.ifBlank { "Application did not meet verification criteria." }, "", internalNotes)
                                selectedApp = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) { Text(strings.reject) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedApp = null }) { Text(strings.close) }
            }
        )
    }
}
