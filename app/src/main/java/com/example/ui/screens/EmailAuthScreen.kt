package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LoyalChatLogo
import com.example.ui.components.LoyalChatWordmark
import com.example.ui.theme.LoyalChatPrimaryGradient
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SoftBlueTint
import com.example.ui.theme.SoftRedSurface

/**
 * Clean, tabbed Login / Register card matching the provided reference layout
 * while preserving LoyalChat's bright light-theme aesthetic (and supporting dark mode).
 */
@Composable
fun EmailAuthScreen(
    initialIsRegister: Boolean,
    fullName: String,
    email: String,
    password: String,
    isBusy: Boolean,
    isSyncingWorkspace: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignInClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onForgotPasswordSubmit: (String) -> Unit,
    onClearMessages: () -> Unit,
    onOpenTerms: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenSuperAdmin: () -> Unit = {}
) {
    var isRegisterTab by rememberSaveable(initialIsRegister) { mutableStateOf(initialIsRegister) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val activeBusy = isBusy || isSyncingWorkspace

    val pageBackground = MaterialTheme.colorScheme.background
    val cardBackground = if (isDark) MaterialTheme.colorScheme.surface else PureWhite
    val cardBorder = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFDDE6F1)
    val fieldFill = if (isDark) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f) else Color(0xFFF4F7FB)
    val fieldBorder = if (isDark) MaterialTheme.colorScheme.outline else Color(0xFFD0DCEB)
    val labelColor = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF5D6B82)
    val placeholderColor = if (isDark) Color(0xFF8C9AB0) else Color(0xFF93A1B5)
    val dividerColor = if (isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFE3EAF3)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .safeDrawingPadding()
            .imePadding()
    ) {
        val isNarrow = maxWidth < 350.dp
        val outerHorizontalPad = if (isNarrow) 14.dp else 22.dp
        val cardBodyPadH = if (isNarrow) 18.dp else 24.dp
        val cardBodyPadV = if (isNarrow) 20.dp else 26.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = outerHorizontalPad, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Subtle centered brand lockup above the auth card
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(bottom = 22.dp)
            ) {
                LoyalChatLogo(size = 38.dp)
                Spacer(Modifier.width(10.dp))
                LoyalChatWordmark(fontSize = 24.sp)
            }

            // Main Reference Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 430.dp)
                    .shadow(
                        elevation = if (isDark) 4.dp else 14.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = Color(0xFF0A2540).copy(alpha = 0.08f),
                        spotColor = Color(0xFF0A2540).copy(alpha = 0.10f)
                    ),
                shape = RoundedCornerShape(22.dp),
                color = cardBackground,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Segmented Underline Tab Header: Login | Register
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            AuthHeaderTab(
                                label = "Login",
                                selected = !isRegisterTab,
                                activeColor = PrimaryBlue,
                                inactiveColor = labelColor,
                                onClick = {
                                    if (isRegisterTab) {
                                        isRegisterTab = false
                                        onClearMessages()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_login")
                            )
                            AuthHeaderTab(
                                label = "Register",
                                selected = isRegisterTab,
                                activeColor = PrimaryBlue,
                                inactiveColor = labelColor,
                                onClick = {
                                    if (!isRegisterTab) {
                                        isRegisterTab = true
                                        onClearMessages()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_register")
                            )
                        }
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = dividerColor,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                        // Active tab underline bar positioned cleanly over the hairline divider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.5.dp)
                                    .background(if (!isRegisterTab) PrimaryBlue else Color.Transparent)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.5.dp)
                                    .background(if (isRegisterTab) PrimaryBlue else Color.Transparent)
                            )
                        }
                    }

                    // Form Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = cardBodyPadH, vertical = cardBodyPadV),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // FULL NAME (Register tab only)
                        AnimatedVisibility(
                            visible = isRegisterTab,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            AuthLabeledField(
                                label = "FULL NAME",
                                value = fullName,
                                onValueChange = onFullNameChange,
                                placeholder = "Enter your name",
                                enabled = !activeBusy,
                                labelColor = labelColor,
                                fieldFill = fieldFill,
                                fieldBorder = fieldBorder,
                                placeholderColor = placeholderColor,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                testTag = "auth_fullname_input"
                            )
                        }

                        // EMAIL
                        AuthLabeledField(
                            label = "EMAIL",
                            value = email,
                            onValueChange = onEmailChange,
                            placeholder = "Enter your email",
                            enabled = !activeBusy,
                            labelColor = labelColor,
                            fieldFill = fieldFill,
                            fieldBorder = fieldBorder,
                            placeholderColor = placeholderColor,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            testTag = "auth_email_input"
                        )

                        // PASSWORD
                        AuthLabeledField(
                            label = "PASSWORD",
                            value = password,
                            onValueChange = onPasswordChange,
                            placeholder = if (isRegisterTab) "Create a password" else "Enter your password",
                            enabled = !activeBusy,
                            labelColor = labelColor,
                            fieldFill = fieldFill,
                            fieldBorder = fieldBorder,
                            placeholderColor = placeholderColor,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingLabelAction = if (!isRegisterTab) {
                                {
                                    Text(
                                        text = "Forgot password?",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PrimaryBlue,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = !activeBusy) {
                                                resetEmailInput = email.trim()
                                                showResetDialog = true
                                            }
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                            .testTag("auth_forgot_password")
                                    )
                                }
                            } else null,
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("auth_toggle_password")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = labelColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (!activeBusy) {
                                        if (isRegisterTab) onRegisterClick() else onSignInClick()
                                    }
                                }
                            ),
                            testTag = "auth_password_input"
                        )

                        // Inline Error Message
                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDark) MissedCallRed.copy(alpha = 0.16f) else SoftRedSurface,
                                border = BorderStroke(1.dp, MissedCallRed.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MissedCallRed,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .padding(top = 1.dp)
                                    )
                                    Text(
                                        text = errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDark) Color(0xFFFFB4AB) else MissedCallRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Inline Info Message (e.g., Password Reset Sent)
                        if (!infoMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftBlueTint,
                                border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = PrimaryBlue,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .padding(top = 1.dp)
                                    )
                                    Text(
                                        text = infoMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrimaryBlue,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Primary CTA Button: "Sign In ->" / "Create Account ->"
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                if (isRegisterTab) onRegisterClick() else onSignInClick()
                            },
                            enabled = !activeBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .shadow(
                                    elevation = if (activeBusy) 0.dp else 6.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = PrimaryBlue.copy(alpha = 0.35f),
                                    spotColor = PrimaryBlue.copy(alpha = 0.35f)
                                )
                                .testTag(if (isRegisterTab) "auth_create_account_button" else "auth_sign_in_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        brush = LoyalChatPrimaryGradient,
                                        shape = RoundedCornerShape(14.dp),
                                        alpha = if (activeBusy) 0.72f else 1f
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (activeBusy) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = PureWhite,
                                            strokeWidth = 2.2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (isSyncingWorkspace) "Opening LoyalChat..."
                                            else if (isRegisterTab) "Creating Account..."
                                            else "Signing In...",
                                            color = PureWhite,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = if (isRegisterTab) "Create Account" else "Sign In",
                                            color = PureWhite,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // "──  or  ──" Divider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                thickness = 1.dp,
                                color = dividerColor
                            )
                            Text(
                                text = "or",
                                style = MaterialTheme.typography.bodySmall,
                                color = labelColor,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                thickness = 1.dp,
                                color = dividerColor
                            )
                        }

                        // Outlined "Continue with Google" Button
                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                onGoogleSignInClick()
                            },
                            enabled = !activeBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, fieldBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isDark) fieldFill else PureWhite,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_google_button")
                        ) {
                            GoogleGLogo(size = 20.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Compact Terms & Privacy footer
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 430.dp)
            ) {
                Text(
                    text = "By continuing, you agree to our ",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    fontSize = 11.5.sp
                )
                Text(
                    text = "Terms",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    modifier = Modifier.clickable(onClick = onOpenTerms)
                )
                Text(
                    text = " & ",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    fontSize = 11.5.sp
                )
                Text(
                    text = "Privacy Policy",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    modifier = Modifier.clickable(onClick = onOpenPrivacy)
                )
            }

            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = onOpenSuperAdmin,
                enabled = !activeBusy,
                modifier = Modifier.testTag("auth_super_admin_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = SecondaryText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Super Admin Console",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryText,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your account email and we'll send you a link to reset your password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                    OutlinedTextField(
                        value = resetEmailInput,
                        onValueChange = { resetEmailInput = it },
                        placeholder = { Text("Enter your email") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onForgotPasswordSubmit(resetEmailInput)
                    }
                ) {
                    Text("Send Link", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }
}

@Composable
private fun AuthHeaderTab(
    label: String,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) activeColor else inactiveColor,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AuthLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    labelColor: Color,
    fieldFill: Color,
    fieldBorder: Color,
    placeholderColor: Color,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    testTag: String,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
    trailingLabelAction: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
                color = labelColor
            )
            trailingLabelAction?.invoke()
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    color = placeholderColor,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = fieldFill,
                unfocusedContainerColor = fieldFill,
                disabledContainerColor = fieldFill.copy(alpha = 0.6f),
                focusedBorderColor = PrimaryBlue,
                unfocusedBorderColor = fieldBorder,
                disabledBorderColor = fieldBorder.copy(alpha = 0.6f),
                cursorColor = PrimaryBlue,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            ),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

/**
 * Clean 4-color Google "G" mark drawn procedurally so it renders sharply at every screen density.
 */
@Composable
private fun GoogleGLogo(
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        // Red (top-left to top-right)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -150f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 150f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Blue (right & lower-right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Blue horizontal crossbar of the "G"
        val midY = this.size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.50f, midY),
            end = Offset(this.size.width - inset * 0.25f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
