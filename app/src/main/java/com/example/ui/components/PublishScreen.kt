package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.discovery.CountryCatalog
import com.example.data.model.CategoryItem
import com.example.data.model.ContentType
import com.example.data.model.DraftPost
import com.example.data.model.Post
import com.example.data.taxonomy.DefaultTaxonomy
import com.example.localization.LocalMeldinStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PublishScreen(
    categories: List<CategoryItem>,
    drafts: List<DraftPost>,
    myPublishedPosts: List<Post>,
    editingPost: Post?,
    editingDraft: DraftPost?,
    isSuspended: Boolean,
    isBusy: Boolean,
    defaultCountryCode: String,
    languageCode: String,
    onPublishNew: (
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        category: String,
        durationSeconds: Long,
        languageTag: String,
        categoryId: String,
        subcategoryIds: List<String>,
        subcategoryNames: List<String>,
        countryCode: String,
        sourceDraftId: String?,
        onComplete: () -> Unit
    ) -> Unit,
    onUpdatePost: (
        postId: String,
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        category: String,
        durationSeconds: Long,
        categoryId: String,
        subcategoryIds: List<String>,
        subcategoryNames: List<String>,
        countryCode: String,
        onComplete: () -> Unit
    ) -> Unit,
    onSaveDraft: (
        draftId: String?,
        type: ContentType,
        title: String,
        description: String,
        bodyText: String,
        mediaUrl: String,
        thumbnailUrl: String,
        categoryId: String,
        category: String,
        subcategoryIds: List<String>,
        subcategoryNames: List<String>,
        durationSeconds: Long,
        languageTag: String,
        countryCode: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (String) -> Unit,
    onEditDraft: (DraftPost) -> Unit,
    onClearEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalMeldinStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Compose, 1=Drafts, 2=My Posts
    var contentType by remember { mutableStateOf(ContentType.ARTICLE) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var bodyText by remember { mutableStateOf("") }
    var mediaUrl by remember { mutableStateOf("") }
    var thumbnailUrl by remember { mutableStateOf("") }
    var durationInput by remember { mutableStateOf("0") }
    var selectedCategory by remember { mutableStateOf<CategoryItem?>(null) }
    var selectedSubIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCountryCode by remember { mutableStateOf(defaultCountryCode) }
    var countryExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showPreview by remember { mutableStateOf(false) }

    LaunchedEffect(editingPost, editingDraft) {
        if (editingPost != null) {
            selectedTab = 0
            contentType = editingPost.resolvedType()
            title = editingPost.title
            description = editingPost.description
            bodyText = editingPost.bodyText
            mediaUrl = editingPost.mediaUrl
            thumbnailUrl = editingPost.thumbnailUrl
            durationInput = editingPost.durationSeconds.toString()
            selectedCategory = DefaultTaxonomy.findCategory(
                editingPost.categoryId.ifBlank { editingPost.category },
                categories
            )
            selectedSubIds = editingPost.subcategoryIds.toSet()
            selectedCountryCode = editingPost.countryCode
        } else if (editingDraft != null) {
            selectedTab = 0
            contentType = editingDraft.resolvedType()
            title = editingDraft.title
            description = editingDraft.description
            bodyText = editingDraft.bodyText
            mediaUrl = editingDraft.mediaUrl
            thumbnailUrl = editingDraft.thumbnailUrl
            durationInput = editingDraft.durationSeconds.toString()
            selectedCategory = DefaultTaxonomy.findCategory(
                editingDraft.categoryId.ifBlank { editingDraft.category },
                categories
            )
            selectedSubIds = editingDraft.subcategoryIds.toSet()
            selectedCountryCode = editingDraft.countryCode.ifBlank { defaultCountryCode }
        }
    }

    fun resetForm() {
        title = ""
        description = ""
        bodyText = ""
        mediaUrl = ""
        thumbnailUrl = ""
        durationInput = "0"
        selectedSubIds = emptySet()
        validationError = null
        onClearEditing()
    }

    // Zero-permission Android Photo Picker for image & video attachments
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageCompressionHelper.encodeUriToDataUri(context, uri)
                if (compressed != null) {
                    if (contentType == ContentType.IMAGE) {
                        mediaUrl = compressed
                        if (thumbnailUrl.isBlank()) thumbnailUrl = compressed
                    } else {
                        thumbnailUrl = compressed
                    }
                }
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            mediaUrl = uri.toString()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = if (editingPost != null) strings.editContent else strings.publishTab,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = strings.openPublishingSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isSuspended) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = strings.suspendedBanner,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (editingPost != null) strings.edit else strings.publishTab) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${strings.draftsTab} (${drafts.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("${strings.myPublications} (${myPublishedPosts.size})") }
            )
        }

        when (selectedTab) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Format selector
                    val types = listOf(
                        ContentType.ARTICLE to strings.articles,
                        ContentType.LONG_VIDEO to strings.longVideos,
                        ContentType.SHORT_VIDEO to strings.shortVideos,
                        ContentType.IMAGE to strings.images
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        types.forEachIndexed { idx, (type, label) ->
                            SegmentedButton(
                                selected = contentType == type,
                                onClick = { contentType = type },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = types.size),
                                label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 160) title = it },
                        label = { Text("${strings.titleLabel} *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("publish_title_input")
                    )

                    CategoryAndSubcategoryPicker(
                        categories = categories,
                        selectedCategory = selectedCategory,
                        selectedSubcategoryIds = selectedSubIds,
                        languageCode = languageCode,
                        onSelectCategory = {
                            selectedCategory = it
                            selectedSubIds = emptySet()
                            validationError = null
                        },
                        onToggleSubcategory = { sub ->
                            selectedSubIds = if (sub.id in selectedSubIds) selectedSubIds - sub.id
                            else selectedSubIds + sub.id
                        }
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 1000) description = it },
                        label = { Text(strings.descriptionLabel) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("publish_description_input")
                    )

                    // Rich text formatting toolbar for article body
                    if (contentType == ContentType.ARTICLE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { bodyText = "$bodyText\n## Heading\n" }) {
                                Icon(Icons.Filled.Title, contentDescription = "Heading")
                            }
                            IconButton(onClick = { bodyText = "$bodyText **bold text** " }) {
                                Icon(Icons.Filled.FormatBold, contentDescription = "Bold")
                            }
                            IconButton(onClick = { bodyText = "$bodyText *italic* " }) {
                                Icon(Icons.Filled.FormatItalic, contentDescription = "Italic")
                            }
                            IconButton(onClick = { bodyText = "$bodyText\n- List item" }) {
                                Icon(Icons.Filled.FormatListBulleted, contentDescription = "Bullet list")
                            }
                            IconButton(onClick = { bodyText = "$bodyText\n> Quote" }) {
                                Icon(Icons.Filled.FormatQuote, contentDescription = "Quote")
                            }
                            IconButton(onClick = { bodyText = "$bodyText\n```\ncode\n```\n" }) {
                                Icon(Icons.Filled.Code, contentDescription = "Code block")
                            }
                        }

                        OutlinedTextField(
                            value = bodyText,
                            onValueChange = { if (it.length <= 20000) bodyText = it },
                            label = { Text(strings.articleBodyLabel) },
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_body_input")
                        )
                    }

                    // Media attachment buttons (Photo Picker)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.pickImageFromGallery)
                        }
                        if (contentType == ContentType.LONG_VIDEO || contentType == ContentType.SHORT_VIDEO) {
                            OutlinedButton(
                                onClick = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                }
                            ) {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.pickVideoFromGallery)
                            }
                        }
                    }

                    if (!mediaUrl.startsWith("data:")) {
                        OutlinedTextField(
                            value = mediaUrl,
                            onValueChange = { mediaUrl = it },
                            label = { Text(strings.mediaUrlLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Image attached (compressed for upload)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!thumbnailUrl.startsWith("data:")) {
                        OutlinedTextField(
                            value = thumbnailUrl,
                            onValueChange = { thumbnailUrl = it },
                            label = { Text(strings.thumbnailUrlLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (thumbnailUrl.isNotBlank() || (contentType == ContentType.IMAGE && mediaUrl.isNotBlank())) {
                        MeldinImage(
                            url = thumbnailUrl.ifBlank { mediaUrl },
                            contentDescription = strings.preview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    if (contentType == ContentType.LONG_VIDEO || contentType == ContentType.SHORT_VIDEO) {
                        OutlinedTextField(
                            value = durationInput,
                            onValueChange = { durationInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text(strings.durationLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Country tag (optional)
                    ExposedDropdownMenuBox(
                        expanded = countryExpanded,
                        onExpandedChange = { countryExpanded = !countryExpanded }
                    ) {
                        OutlinedTextField(
                            value = CountryCatalog.findByCode(selectedCountryCode)?.localizedName(languageCode)
                                ?: strings.internationalGlobal,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.chooseCountry) },
                            leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryExpanded) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = countryExpanded,
                            onDismissRequest = { countryExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.internationalGlobal) },
                                onClick = {
                                    selectedCountryCode = ""
                                    countryExpanded = false
                                }
                            )
                            CountryCatalog.countries.forEach { country ->
                                DropdownMenuItem(
                                    text = { Text(country.localizedName(languageCode)) },
                                    onClick = {
                                        selectedCountryCode = country.code
                                        countryExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    validationError?.let { err ->
                        Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPreview = true },
                            enabled = title.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Preview, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.preview)
                        }
                        if (editingPost == null) {
                            OutlinedButton(
                                onClick = {
                                    val cat = selectedCategory
                                    val subNames = cat?.subcategories?.filter { it.id in selectedSubIds }?.map { it.name }.orEmpty()
                                    onSaveDraft(
                                        editingDraft?.id,
                                        contentType,
                                        title,
                                        description,
                                        bodyText,
                                        mediaUrl,
                                        thumbnailUrl,
                                        cat?.resolvedId().orEmpty(),
                                        cat?.name.orEmpty(),
                                        selectedSubIds.toList(),
                                        subNames,
                                        durationInput.toLongOrNull() ?: 0L,
                                        languageCode,
                                        selectedCountryCode
                                    ) {
                                        resetForm()
                                        selectedTab = 1
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("save_draft_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.saveDraft, maxLines = 1)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val cat = selectedCategory
                            if (title.isBlank()) {
                                validationError = "Title is required."
                                return@Button
                            }
                            if (cat == null) {
                                validationError = strings.selectCategoryRequired
                                return@Button
                            }
                            validationError = null
                            val subNames = cat.subcategories.filter { it.id in selectedSubIds }.map { it.name }
                            val dur = durationInput.toLongOrNull() ?: 0L
                            if (editingPost != null) {
                                onUpdatePost(
                                    editingPost.id, contentType, title, description, bodyText,
                                    mediaUrl, thumbnailUrl, cat.name, dur, cat.resolvedId(),
                                    selectedSubIds.toList(), subNames, selectedCountryCode
                                ) { resetForm() }
                            } else {
                                onPublishNew(
                                    contentType, title, description, bodyText, mediaUrl, thumbnailUrl,
                                    cat.name, dur, languageCode, cat.resolvedId(),
                                    selectedSubIds.toList(), subNames, selectedCountryCode, editingDraft?.id
                                ) { resetForm() }
                            }
                        },
                        enabled = !isBusy && !isSuspended,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("publish_submit_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Text(
                                text = if (editingPost != null) strings.update else strings.publishNow,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (editingPost != null || editingDraft != null) {
                        TextButton(onClick = ::resetForm, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(strings.cancel)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            1 -> {
                if (drafts.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(strings.noDraftsYet, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(drafts, key = { it.id }) { draft ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        ContentTypeBadge(type = draft.resolvedType())
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = draft.title.ifBlank { "Untitled Draft" },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (draft.category.isNotBlank()) {
                                            Text(draft.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    IconButton(onClick = { onEditDraft(draft) }) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                    }
                                    IconButton(onClick = { onDeleteDraft(draft.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (myPublishedPosts.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(strings.emptyFeedTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(myPublishedPosts, key = { it.id }) { post ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        ContentTypeBadge(type = post.resolvedType())
                                        Spacer(Modifier.height(6.dp))
                                        Text(post.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            text = "${post.category} • ${formatCount(post.viewsCount)} ${strings.views} • ${formatCount(post.likesCount)} ${strings.like}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onEditPost(post) }) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.edit)
                                    }
                                    IconButton(onClick = { onDeletePost(post.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text(title.ifBlank { strings.preview }) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContentTypeBadge(type = contentType)
                    selectedCategory?.let {
                        Text(it.localizedName(languageCode), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    if (description.isNotBlank()) {
                        Text(description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (bodyText.isNotBlank()) {
                        Text(bodyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreview = false }) { Text(strings.close) }
            }
        )
    }
}
