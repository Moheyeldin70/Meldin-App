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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminAuditLog
import com.example.data.model.CategoryItem
import com.example.data.model.ContentReport
import com.example.data.model.Post
import com.example.data.model.ReportStatus
import com.example.data.model.SubcategoryItem
import com.example.data.model.UserProfile
import com.example.data.model.VerificationApplication
import com.example.data.model.VerificationStatus
import com.example.localization.LocalMeldinStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminHubDialog(
    posts: List<Post>,
    profiles: List<UserProfile>,
    categories: List<CategoryItem>,
    verificationApps: List<VerificationApplication>,
    reports: List<ContentReport>,
    auditLogs: List<AdminAuditLog>,
    languageCode: String,
    onLockAndClose: () -> Unit,
    onPublishStarterPack: () -> Unit,
    onSeedTaxonomy: () -> Unit,
    onSaveCategory: (CategoryItem) -> Unit,
    onUpdateVerificationStatus: (VerificationApplication, VerificationStatus, String, String, String) -> Unit,
    onToggleSuspendUser: (String, Boolean) -> Unit,
    onModeratePost: (String, String) -> Unit,
    onDeletePost: (String) -> Unit,
    onResolveReport: (String, ReportStatus, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    val tabs = listOf(
        strings.adminTabOverview,
        strings.adminTabVerification,
        strings.adminTabUsers,
        strings.adminTabPosts,
        strings.adminTabCategories,
        strings.adminTabReports,
        strings.adminTabLogs
    )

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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                            }
                            Text(
                                text = strings.adminDashboard,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        IconButton(onClick = onLockAndClose) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock Admin")
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 12.dp) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = tabIndex == idx,
                            onClick = { tabIndex = idx },
                            text = { Text(title, maxLines = 1) }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (tabIndex) {
                        // Overview stats
                        0 -> {
                            FlowRow(
                                maxItemsInEachRow = 2,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                StatTile("Publications", posts.size.toString(), Modifier.weight(1f))
                                StatTile("Users", profiles.size.toString(), Modifier.weight(1f))
                                StatTile("Pending Verifications", verificationApps.count { VerificationStatus.isActiveApplication(it.resolvedStatus()) }.toString(), Modifier.weight(1f))
                                StatTile("Open Reports", reports.count { it.resolvedStatus() == ReportStatus.OPEN }.toString(), Modifier.weight(1f))
                                StatTile("Categories", categories.size.toString(), Modifier.weight(1f))
                                StatTile("Audit Logs", auditLogs.size.toString(), Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = onSeedTaxonomy, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Text(strings.seedTaxonomy)
                            }
                            OutlinedButton(onClick = onPublishStarterPack, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.publishStarterPack)
                            }
                        }

                        // Verification Management
                        1 -> AdminVerificationPanel(
                            applications = verificationApps,
                            onUpdateStatus = onUpdateVerificationStatus
                        )

                        // Users Management
                        2 -> {
                            profiles.forEach { profile ->
                                val pid = profile.uid.ifBlank { profile.id }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(profile.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                                if (profile.verified) {
                                                    Spacer(Modifier.width(4.dp))
                                                    VerifiedBadgeIcon(size = 15.dp)
                                                }
                                            }
                                            Text(
                                                text = "@${profile.username} • ${if (profile.suspended) "Suspended" else "Active"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (profile.suspended) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedButton(onClick = { onToggleSuspendUser(pid, !profile.suspended) }) {
                                            Text(if (profile.suspended) strings.unsuspend else strings.suspend)
                                        }
                                    }
                                }
                            }
                        }

                        // Post Moderation
                        3 -> {
                            posts.forEach { post ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(post.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onDeletePost(post.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Text("${post.authorName} • ${post.category} • Status: ${post.moderationStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            val isRemoved = post.moderationStatus == "REMOVED"
                                            OutlinedButton(onClick = {
                                                onModeratePost(post.id, if (isRemoved) "ACTIVE" else "REMOVED")
                                            }) {
                                                Text(if (isRemoved) "Restore" else "Hide")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Dynamic Categories
                        4 -> {
                            Button(onClick = { showAddCategoryDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.addCategory)
                            }
                            categories.forEach { cat ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.localizedName(languageCode), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            Text("${cat.subcategories.size} subcategories • ${if (cat.active) "Active" else "Hidden"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedButton(onClick = { onSaveCategory(cat.copy(active = !cat.active)) }) {
                                            Text(if (cat.active) "Disable" else "Enable")
                                        }
                                    }
                                }
                            }
                        }

                        // Reports Queue
                        5 -> {
                            if (reports.isEmpty()) {
                                Text("No reports submitted.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.forEach { report ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("${report.targetType}: ${report.targetTitle.ifBlank { report.targetId }}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            Text("Reason: ${report.reason}", style = MaterialTheme.typography.bodySmall)
                                            Text("Status: ${report.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            if (report.resolvedStatus() == ReportStatus.OPEN) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = { onResolveReport(report.id, ReportStatus.RESOLVED, "Reviewed by admin") }) {
                                                        Text(strings.resolve)
                                                    }
                                                    OutlinedButton(onClick = { onResolveReport(report.id, ReportStatus.DISMISSED, "No violation found") }) {
                                                        Text(strings.dismissReport)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Audit Logs
                        6 -> {
                            if (auditLogs.isEmpty()) {
                                Text("No administrative actions logged yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                auditLogs.forEach { log ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(log.action, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                            Text(log.summary.ifBlank { "${log.targetType} / ${log.targetId}" }, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        var name by remember { mutableStateOf("") }
        var nameAr by remember { mutableStateOf("") }
        var subsRaw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text(strings.addCategory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("English Name") })
                    OutlinedTextField(value = nameAr, onValueChange = { nameAr = it }, label = { Text("Arabic Name") })
                    OutlinedTextField(value = subsRaw, onValueChange = { subsRaw = it }, label = { Text("Subcategories (comma-separated)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanId = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                    val subs = subsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }.mapIndexed { idx, s ->
                        SubcategoryItem(id = "${cleanId}_$idx", name = s, nameAr = s, parentId = cleanId)
                    }
                    if (cleanId.isNotBlank()) {
                        onSaveCategory(CategoryItem(id = cleanId, name = name.trim(), nameAr = nameAr.trim(), sortOrder = categories.size + 1, active = true, subcategories = subs))
                        showAddCategoryDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.padding(2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
