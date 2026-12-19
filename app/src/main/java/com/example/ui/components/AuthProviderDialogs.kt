package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.createAccountWithEmailPassword
import com.example.data.auth.sendPasswordReset
import com.example.data.auth.signInWithEmailPassword
import com.example.localization.LocalMeldinStrings

@Composable
internal fun GoogleBrandBadge(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val stroke = d * 0.22f
        val inset = stroke / 2f
        val arcSize = Size(d - stroke, d - stroke)
        val topLeft = Offset(inset, inset)
        val style = Stroke(width = stroke, cap = StrokeCap.Butt)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 48f,
            sweepAngle = 97f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -4f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style
        )
        drawRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(d * 0.5f, (d - stroke) / 2f),
            size = Size(d * 0.48f, stroke)
        )
    }
}

@Composable
internal fun MicrosoftBrandBadge(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val gap = this.size.width * 0.12f
        val tile = (this.size.width - gap) / 2f
        drawRect(color = Color(0xFFF25022), topLeft = Offset(0f, 0f), size = Size(tile, tile))
        drawRect(color = Color(0xFF7FBA00), topLeft = Offset(tile + gap, 0f), size = Size(tile, tile))
        drawRect(color = Color(0xFF00A4EF), topLeft = Offset(0f, tile + gap), size = Size(tile, tile))
        drawRect(color = Color(0xFFFFB900), topLeft = Offset(tile + gap, tile + gap), size = Size(tile, tile))
    }
}

@Composable
internal fun FacebookBrandBadge(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF1877F2)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "f",
            color = Color.White,
            fontSize = (size.value * 0.68f).sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
internal fun YahooBrandBadge(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF6001D2))
            .border(0.5.dp, Color.White.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Y!",
            color = Color.White,
            fontSize = (size.value * 0.44f).sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun EmailAuthForm(
    enabled: Boolean,
    onBusyChanged: (Boolean) -> Unit,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalMeldinStrings.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Sign In, 1 = Create Account
    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val inputsEnabled = enabled && !isSubmitting

    val emailAutofillTypes = remember(selectedTab) {
        if (selectedTab == 0) {
            listOf(AutofillType.EmailAddress, AutofillType.Username)
        } else {
            listOf(AutofillType.EmailAddress, AutofillType.NewUsername)
        }
    }
    val passwordAutofillTypes = remember(selectedTab) {
        if (selectedTab == 0) {
            listOf(AutofillType.Password)
        } else {
            listOf(AutofillType.NewPassword)
        }
    }
    val nameAutofillTypes = remember { listOf(AutofillType.PersonFullName) }
    val confirmPasswordAutofillTypes = remember { listOf(AutofillType.NewPassword) }

    fun setBusy(busy: Boolean) {
        isSubmitting = busy
        onBusyChanged(busy)
    }

    fun submitForm() {
        if (!inputsEnabled) return
        errorMessage = null
        infoMessage = null
        setBusy(true)
        if (selectedTab == 0) {
            signInWithEmailPassword(
                email = email,
                password = password,
                scope = scope,
                onAuthSuccess = {
                    commitAutofill(context)
                    setBusy(false)
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    setBusy(false)
                    errorMessage = msg
                }
            )
        } else {
            createAccountWithEmailPassword(
                displayName = displayName,
                email = email,
                password = password,
                confirmPassword = confirmPassword,
                scope = scope,
                onAuthSuccess = { _ ->
                    commitAutofill(context)
                    setBusy(false)
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    setBusy(false)
                    errorMessage = msg
                }
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    enabled = inputsEnabled,
                    onClick = {
                        selectedTab = 0
                        errorMessage = null
                        infoMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("email_sign_in_tab")
                ) {
                    Text(strings.emailSignInTab, maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    enabled = inputsEnabled,
                    onClick = {
                        selectedTab = 1
                        errorMessage = null
                        infoMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("email_sign_up_tab")
                ) {
                    Text(strings.emailSignUpTab, maxLines = 1)
                }
            }

            AnimatedVisibility(
                visible = selectedTab == 1,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(strings.displayNameLabel) },
                    leadingIcon = {
                        Icon(Icons.Filled.Person, contentDescription = null)
                    },
                    singleLine = true,
                    enabled = inputsEnabled,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .autofill(nameAutofillTypes) { filled ->
                            displayName = filled
                        }
                        .testTag("email_display_name_input")
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    errorMessage = null
                },
                label = { Text(strings.emailAddressLabel) },
                leadingIcon = {
                    Icon(Icons.Filled.Email, contentDescription = null)
                },
                singleLine = true,
                enabled = inputsEnabled,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .autofill(emailAutofillTypes) { filled ->
                        email = filled
                        errorMessage = null
                    }
                    .testTag("email_address_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                label = { Text(strings.passwordLabel) },
                leadingIcon = {
                    Icon(Icons.Filled.Lock, contentDescription = null)
                },
                singleLine = true,
                enabled = inputsEnabled,
                shape = RoundedCornerShape(14.dp),
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (selectedTab == 0) ImeAction.Done else ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (selectedTab == 0) submitForm()
                    }
                ),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPassword) strings.hidePassword else strings.showPassword
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .autofill(passwordAutofillTypes) { filled ->
                        password = filled
                        errorMessage = null
                    }
                    .testTag("email_password_input")
            )

            AnimatedVisibility(
                visible = selectedTab == 1,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMessage = null
                    },
                    label = { Text(strings.confirmPassword) },
                    leadingIcon = {
                        Icon(Icons.Filled.Lock, contentDescription = null)
                    },
                    singleLine = true,
                    enabled = inputsEnabled,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitForm() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .autofill(confirmPasswordAutofillTypes) { filled ->
                            confirmPassword = filled
                            errorMessage = null
                        }
                        .testTag("email_confirm_password_input")
                )
            }

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (infoMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = infoMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            setBusy(true)
                            sendPasswordReset(
                                email = email,
                                scope = scope,
                                onSent = {
                                    setBusy(false)
                                    infoMessage = strings.passwordResetSent
                                },
                                onError = { msg ->
                                    setBusy(false)
                                    errorMessage = msg
                                }
                            )
                        },
                        enabled = inputsEnabled,
                        modifier = Modifier.testTag("forgot_password_button")
                    ) {
                        Text(strings.forgotPassword)
                    }
                }
            }

            Button(
                onClick = { submitForm() },
                enabled = inputsEnabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("email_auth_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = if (selectedTab == 0) strings.emailSignInTab else strings.emailSignUpTab,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProviderSetupInfoDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit
) {
    val strings = LocalMeldinStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Info, contentDescription = null) },
        title = { Text(title) },
        text = {
            SelectionContainer {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("provider_setup_dialog_close")
            ) {
                Text(strings.close)
            }
        }
    )
}
