package com.saiful.vipremote.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.saiful.vipremote.data.firebase.UsernameValidator
import com.saiful.vipremote.ui.components.VipCard
import com.saiful.vipremote.ui.components.vipFieldColors
import com.saiful.vipremote.ui.theme.CardHighlight
import com.saiful.vipremote.ui.theme.DeepViolet
import com.saiful.vipremote.ui.theme.ElectricPurple
import com.saiful.vipremote.ui.theme.ObsidianBg
import com.saiful.vipremote.ui.theme.PurpleBorder
import com.saiful.vipremote.ui.theme.RoseAlert
import com.saiful.vipremote.ui.theme.RoseSurface
import com.saiful.vipremote.ui.theme.SoftLilac
import com.saiful.vipremote.ui.theme.TextMuted
import com.saiful.vipremote.ui.theme.TextPrimary

@Composable
fun AuthScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onRegister: (String, String) -> Unit
) {
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val activeError = localValidationError ?: errorMessage

    fun submit() {
        localValidationError = null
        onClearError()
        val uErr = UsernameValidator.validateUsername(username)
        if (uErr != null) {
            localValidationError = uErr
            return
        }
        val pErr = UsernameValidator.validatePassword(password)
        if (pErr != null) {
            localValidationError = pErr
            return
        }
        if (isRegisterMode && password != confirmPassword) {
            localValidationError = "Passwords do not match."
            return
        }
        if (isRegisterMode) {
            onRegister(username, password)
        } else {
            onSignIn(username, password)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1E0E38), ObsidianBg, Color(0xFF040307))
                )
            )
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ElectricPurple, DeepViolet))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "SAIFUL VIP REMOTE",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "SAIFUL VIP REMOTE",
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "CONSENT-BASED REMOTE SUPPORT",
                style = MaterialTheme.typography.labelMedium,
                color = SoftLilac
            )

            Spacer(Modifier.height(26.dp))

            VipCard(modifier = Modifier.fillMaxWidth()) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isRegisterMode,
                        onClick = {
                            isRegisterMode = false
                            localValidationError = null
                            onClearError()
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = DeepViolet,
                            activeContentColor = TextPrimary,
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = TextMuted
                        ),
                        modifier = Modifier.testTag("auth_mode_login")
                    ) {
                        Text("Sign In")
                    }
                    SegmentedButton(
                        selected = isRegisterMode,
                        onClick = {
                            isRegisterMode = true
                            localValidationError = null
                            onClearError()
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = DeepViolet,
                            activeContentColor = TextPrimary,
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = TextMuted
                        ),
                        modifier = Modifier.testTag("auth_mode_register")
                    ) {
                        Text("Create Account")
                    }
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    text = if (isRegisterMode) "Claim Your Unique Username" else "Welcome Back",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isRegisterMode) {
                        "3–20 chars (lowercase letters, numbers, underscore)"
                    } else {
                        "Sign in with your SAIFUL VIP REMOTE credentials"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )

                Spacer(Modifier.height(18.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }
                        localValidationError = null
                        onClearError()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_input"),
                    singleLine = true,
                    enabled = !isLoading,
                    label = { Text("Username") },
                    prefix = { Text("@", color = SoftLilac) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(14.dp),
                    colors = vipFieldColors()
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localValidationError = null
                        onClearError()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_input"),
                    singleLine = true,
                    enabled = !isLoading,
                    label = { Text("Password (min 8 chars)") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (isRegisterMode) ImeAction.Next else ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (!isRegisterMode) submit() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = vipFieldColors()
                )

                AnimatedVisibility(visible = isRegisterMode) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                localValidationError = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("confirm_password_input"),
                            singleLine = true,
                            enabled = !isLoading,
                            label = { Text("Confirm Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = vipFieldColors()
                        )
                    }
                }

                AnimatedVisibility(visible = !activeError.isNullOrBlank()) {
                    if (!activeError.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = RoseSurface,
                            border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoseAlert,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = ::submit,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(if (isRegisterMode) "register_button" else "login_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricPurple,
                        contentColor = ObsidianBg
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = ObsidianBg
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isRegisterMode) "CREATING ACCOUNT..." else "SIGNING IN...",
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = if (isRegisterMode) "CREATE ACCOUNT" else "SIGN IN",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CardHighlight.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, PurpleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = SoftLilac,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Passwords are secured by Firebase Auth (never stored in Realtime Database). Usernames map to an internal alias; email reset is unavailable.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
