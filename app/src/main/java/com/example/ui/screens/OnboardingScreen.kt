package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.UserRole
import com.example.ui.components.GlassCard
import com.example.ui.components.VeloraGradientButton
import com.example.ui.theme.*
import java.util.Calendar

@Composable
fun OnboardingScreen(
    initialName: String,
    isBusy: Boolean,
    onComplete: (
        displayName: String,
        phone: String,
        role: UserRole,
        gender: String,
        dobIso: String,
        bio: String,
        languages: List<String>,
        interests: List<String>,
        city: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var phone by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.MEMBER) }
    var birthYear by remember { mutableStateOf("1999") }
    var birthMonth by remember { mutableStateOf("06") }
    var birthDay by remember { mutableStateOf("15") }
    var city by remember { mutableStateOf("Mumbai") }
    var bio by remember { mutableStateOf("") }
    var confirm18Plus by remember { mutableStateOf(false) }
    var acceptGuidelines by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val selectedLanguages = remember { mutableStateListOf("English", "Hindi") }
    val allLanguages = listOf("English", "Hindi", "Marathi", "Tamil", "Telugu", "Malayalam", "Bengali", "Punjabi")
    val selectedInterests = remember { mutableStateListOf("Music", "Travel") }
    val allInterests = listOf("Music", "Travel", "Movies", "Books", "Fitness", "Art", "Podcasts", "Fashion")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VeloraSurfaceGlowGradient)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "18+ Verification",
                    style = MaterialTheme.typography.headlineLarge,
                    color = PearlWhite
                )
                Text(
                    text = "Adults-only lawful social communication",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistLavender
                )
            }
            TextButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Sign out", color = AuroraPinkSoft)
            }
        }

        // Role Picker
        Text("Choose Your Account Type", style = MaterialTheme.typography.titleMedium, color = PearlWhite)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoleOptionCard(
                title = "Member",
                subtitle = "Call, chat & gift verified hosts",
                icon = Icons.Filled.Person,
                selected = selectedRole == UserRole.MEMBER,
                onClick = { selectedRole = UserRole.MEMBER },
                modifier = Modifier.weight(1f),
                testTag = "role_member_card"
            )
            RoleOptionCard(
                title = "Host Creator",
                subtitle = "Host live calls & earn 50% net",
                icon = Icons.Filled.AutoAwesome,
                selected = selectedRole == UserRole.HOST,
                onClick = { selectedRole = UserRole.HOST },
                modifier = Modifier.weight(1f),
                testTag = "role_host_card"
            )
        }

        GlassCard(verticalContentPadding = 16.dp) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
                colors = veloraTextFieldColors()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                label = { Text("Mobile Number (OTP Verification Ready)") },
                placeholder = { Text("+91 9876543210") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_phone_input"),
                colors = veloraTextFieldColors()
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Date of Birth (Must be 18+ years old)",
                style = MaterialTheme.typography.labelMedium,
                color = MistLavender
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = birthDay,
                    onValueChange = { birthDay = it.filter(Char::isDigit).take(2) },
                    label = { Text("DD") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("dob_day_input"),
                    colors = veloraTextFieldColors()
                )
                OutlinedTextField(
                    value = birthMonth,
                    onValueChange = { birthMonth = it.filter(Char::isDigit).take(2) },
                    label = { Text("MM") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("dob_month_input"),
                    colors = veloraTextFieldColors()
                )
                OutlinedTextField(
                    value = birthYear,
                    onValueChange = { birthYear = it.filter(Char::isDigit).take(4) },
                    label = { Text("YYYY") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1.4f).testTag("dob_year_input"),
                    colors = veloraTextFieldColors()
                )
            }

            if (selectedRole == UserRole.HOST) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = veloraTextFieldColors()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(300) },
                    label = { Text("Short Intro Bio") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = veloraTextFieldColors()
                )
                Spacer(Modifier.height(12.dp))
                Text("Languages Spoken", style = MaterialTheme.typography.labelMedium, color = MistLavender)
                Spacer(Modifier.height(6.dp))
                FlowChipSelector(allLanguages, selectedLanguages)
                Spacer(Modifier.height(12.dp))
                Text("Interests", style = MaterialTheme.typography.labelMedium, color = MistLavender)
                Spacer(Modifier.height(6.dp))
                FlowChipSelector(allInterests, selectedInterests)
            }
        }

        GlassCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { confirm18Plus = !confirm18Plus }
                    .padding(vertical = 4.dp)
            ) {
                Checkbox(
                    checked = confirm18Plus,
                    onCheckedChange = { confirm18Plus = it },
                    modifier = Modifier.testTag("confirm_18_checkbox")
                )
                Text(
                    text = "I confirm I am 18 years or older and understand minors are strictly prohibited on Velora.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PearlWhite
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { acceptGuidelines = !acceptGuidelines }
                    .padding(vertical = 4.dp)
            ) {
                Checkbox(
                    checked = acceptGuidelines,
                    onCheckedChange = { acceptGuidelines = it },
                    modifier = Modifier.testTag("accept_guidelines_checkbox")
                )
                Text(
                    text = "I agree to Velora's zero-tolerance safety rules, anti-harassment policy & Terms of Service.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistLavender
                )
            }
        }

        if (errorText != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CrimsonAlertDark,
                border = BorderStroke(1.dp, CrimsonAlert),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PearlWhite,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        VeloraGradientButton(
            text = if (isBusy) "Creating Verified Account..." else "Verify Age & Enter Velora",
            enabled = !isBusy,
            icon = Icons.Filled.VerifiedUser,
            testTag = "complete_onboarding_button",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val y = birthYear.toIntOrNull()
                val m = birthMonth.toIntOrNull()
                val d = birthDay.toIntOrNull()
                val age = if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                    computeAge(y, m, d)
                } else -1

                when {
                    displayName.trim().length < 2 -> errorText = "Please enter your display name (min 2 characters)."
                    age < 0 -> errorText = "Please enter a valid date of birth (DD / MM / YYYY)."
                    age < 18 -> errorText = "Access denied: Velora is strictly limited to verified adults aged 18 and above."
                    !confirm18Plus -> errorText = "Please confirm that you are at least 18 years old."
                    !acceptGuidelines -> errorText = "Please accept the community safety guidelines to continue."
                    else -> {
                        errorText = null
                        val dobIso = "%04d-%02d-%02d".format(y, m, d)
                        onComplete(
                            displayName.trim(),
                            phone.trim(),
                            selectedRole,
                            if (selectedRole == UserRole.HOST) "FEMALE" else "MALE",
                            dobIso,
                            bio.trim(),
                            selectedLanguages.toList(),
                            selectedInterests.toList(),
                            city.trim()
                        )
                    }
                }
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun GlassCard(verticalContentPadding: androidx.compose.ui.unit.Dp, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = verticalContentPadding),
        content = content
    )
}

@Composable
private fun RoleOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) DeepPlum.copy(alpha = 0.72f) else VelvetSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AuroraPink else VelvetBorder),
        modifier = modifier.heightIn(min = 112.dp).testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) AuroraPink else MistLavender,
                modifier = Modifier.size(26.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium, color = PearlWhite)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MistLavender)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowChipSelector(options: List<String>, selected: MutableList<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { item ->
            val isOn = item in selected
            FilterChip(
                selected = isOn,
                onClick = {
                    if (isOn && selected.size > 1) selected.remove(item)
                    else if (!isOn) selected.add(item)
                },
                label = { Text(item, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }
    }
}

@Composable
fun veloraTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AuroraPink,
    unfocusedBorderColor = VelvetBorder,
    focusedLabelColor = AuroraPinkSoft,
    unfocusedLabelColor = MistLavender,
    cursorColor = AuroraPink,
    focusedTextColor = PearlWhite,
    unfocusedTextColor = PearlWhite,
    focusedContainerColor = DeepVelvet,
    unfocusedContainerColor = DeepVelvet
)

private fun computeAge(year: Int, month: Int, day: Int): Int {
    val today = Calendar.getInstance()
    val cy = today.get(Calendar.YEAR)
    val cm = today.get(Calendar.MONTH) + 1
    val cd = today.get(Calendar.DAY_OF_MONTH)
    if (year < 1900 || year > cy || month !in 1..12 || day !in 1..31) return -1

    val dob = Calendar.getInstance().apply {
        isLenient = false
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
    }
    try {
        // Forces strict validation of month length and leap years (e.g., rejects 31/02/2000).
        dob.timeInMillis
    } catch (_: IllegalArgumentException) {
        return -1
    }
    if (year == cy && (month > cm || (month == cm && day > cd))) return -1

    var age = cy - year
    if (cm < month || (cm == month && cd < day)) age--
    return age
}
