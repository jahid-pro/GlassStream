package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.ProfileEntity
import com.example.data.local.SettingsStore
import com.example.data.remote.TmdbClient
import com.example.data.repository.WatchTrackerRepository
import com.example.server.LocalProviderServerManager
import com.example.ui.glass.GlassBottomSheet
import com.example.ui.glass.GlassButton
import com.example.ui.glass.GlassButtonStyle
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun ProfileAndSettingsScreen(
    settings: AppSettings,
    settingsStore: SettingsStore,
    watchTracker: WatchTrackerRepository,
    tmdbClient: TmdbClient,
    onShowToast: (String) -> Unit,
    bottomInsetPadding: Int,
    onClearProviderCache: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val config = LocalGlassConfig.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiles by watchTracker.observeProfiles().collectAsStateWithLifecycle(initialValue = emptyList())
    val serverStatus by LocalProviderServerManager.status.collectAsStateWithLifecycle()

    var showCreateProfile by remember { mutableStateOf(false) }
    var pinPromptProfile by remember { mutableStateOf<ProfileEntity?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = (bottomInsetPadding + 36).dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(strings.navProfile, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }

        // Profile Switcher
        item {
            Text("Switch Profile", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(profiles, key = { it.id }) { profile ->
                    val active = profile.id == settings.activeProfileId
                    GlassCard(
                        variant = if (active) GlassVariant.Tinted else GlassVariant.Interactive,
                        radius = GlassRadius.Medium,
                        tintColor = if (active) config.accentPrimary else null,
                        contentPadding = PaddingValues(12.dp),
                        onClick = {
                            if (!profile.pinCode.isNullOrBlank() && !active) {
                                pinPromptProfile = profile
                            } else {
                                scope.launch {
                                    settingsStore.setActiveProfile(profile.id)
                                    onShowToast("Switched to ${profile.name}")
                                }
                            }
                        },
                        modifier = Modifier
                            .width(108.dp)
                            .testTag("profile_card_${profile.id}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box {
                                val resId = when (profile.avatarKey) {
                                    "kids" -> R.drawable.img_avatar_kids
                                    else -> R.drawable.img_avatar_nebula
                                }
                                if (profile.isGuest) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Person, contentDescription = profile.name, tint = TextPrimary)
                                    }
                                } else {
                                    Image(
                                        painter = painterResource(resId),
                                        contentDescription = profile.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                if (!profile.pinCode.isNullOrBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "PIN protected",
                                        tint = TextPrimary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .align(Alignment.BottomEnd)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(profile.name, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                            Text(
                                text = when {
                                    profile.isKids -> "Kids"
                                    profile.isGuest -> "Guest"
                                    else -> "Standard"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) config.accentPrimary else TextSecondary
                            )
                        }
                    }
                }
                item {
                    GlassCard(
                        variant = GlassVariant.Thin,
                        radius = GlassRadius.Medium,
                        onClick = { showCreateProfile = true },
                        modifier = Modifier
                            .width(96.dp)
                            .height(114.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add profile", tint = config.accentPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Add", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Local Provider Server Status Card
        item {
            GlassCard(
                variant = GlassVariant.Regular,
                radius = GlassRadius.Medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("local_server_status_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = config.accentPrimary
                            )
                            Text(
                                text = strings.localServerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (serverStatus.isSyncing) {
                                CircularProgressIndicator(
                                    color = config.accentPrimary,
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = strings.localServerSyncing,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = config.accentPrimary
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (serverStatus.running) StatusSuccess else StatusError)
                                )
                                Text(
                                    text = if (serverStatus.running) strings.localServerRunning else strings.localServerStopped,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (serverStatus.running) StatusSuccess else StatusError
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${serverStatus.providerCount} ${strings.providersReadySuffix}" +
                                if (serverStatus.repoVersion.isNotBlank()) " · v${serverStatus.repoVersion}" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = serverStatus.baseUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    serverStatus.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusError
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassButton(
                            text = strings.restartServer,
                            icon = Icons.Rounded.Refresh,
                            style = GlassButtonStyle.Secondary,
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        LocalProviderServerManager.restart(context.applicationContext)
                                    }
                                    onClearProviderCache?.invoke()
                                    onShowToast(strings.serverRestartedToast)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_server_restart_button")
                        )
                        GlassButton(
                            text = strings.syncProviders,
                            icon = Icons.Rounded.Sync,
                            style = GlassButtonStyle.Primary,
                            onClick = {
                                if (!serverStatus.isSyncing) {
                                    scope.launch {
                                        val count = withContext(Dispatchers.IO) {
                                            LocalProviderServerManager.syncProviders(
                                                context.applicationContext,
                                                forceRefresh = true
                                            )
                                        }
                                        onClearProviderCache?.invoke()
                                        onShowToast("${strings.providersSyncedToast} ($count)")
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_server_sync_button")
                        )
                    }
                }
            }
        }

        // Language & Appearance
        item {
            GlassCard(variant = GlassVariant.Regular, radius = GlassRadius.Medium) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = config.accentPrimary)
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    GlassSegmented(
                        options = listOf("English", "বাংলা (Bangla)"),
                        selectedIndex = if (settings.languageCode == "bn") 1 else 0,
                        onSelect = { idx ->
                            scope.launch { settingsStore.setLanguage(if (idx == 1) "bn" else "en") }
                        }
                    )

                    Text("Accent Color", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentPresets.forEachIndexed { idx, preset ->
                            val selected = idx == settings.accentIndex
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(preset.primary)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        scope.launch {
                                            settingsStore.updateAppearance(
                                                accentIndex = idx,
                                                glassIntensity = settings.glassIntensity,
                                                reduceTransparency = settings.reduceTransparency,
                                                reduceMotion = settings.reduceMotion
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = preset.name, tint = Color.Black, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Text(
                        "${strings.glassIntensity}: ${(settings.glassIntensity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Slider(
                        value = settings.glassIntensity,
                        onValueChange = { intensity ->
                            scope.launch {
                                settingsStore.updateAppearance(
                                    settings.accentIndex,
                                    intensity,
                                    settings.reduceTransparency,
                                    settings.reduceMotion
                                )
                            }
                        },
                        valueRange = 0.35f..1.15f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.reduceTransparency, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Switch(
                            checked = settings.reduceTransparency,
                            onCheckedChange = { rt ->
                                scope.launch {
                                    settingsStore.updateAppearance(
                                        settings.accentIndex,
                                        settings.glassIntensity,
                                        rt,
                                        settings.reduceMotion
                                    )
                                }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.reduceMotion, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Switch(
                            checked = settings.reduceMotion,
                            onCheckedChange = { rm ->
                                scope.launch {
                                    settingsStore.updateAppearance(
                                        settings.accentIndex,
                                        settings.glassIntensity,
                                        settings.reduceTransparency,
                                        rm
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // Cache & About
        item {
            GlassButton(
                text = strings.clearCache,
                icon = Icons.Rounded.CleaningServices,
                style = GlassButtonStyle.Secondary,
                onClick = {
                    tmdbClient.clearCache()
                    context.imageLoader.memoryCache?.clear()
                    onShowToast("Cleared TMDb and image cache")
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "GlassStream v1.0 · Liquid Glass Engine",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }

    if (showCreateProfile) {
        CreateProfileSheet(
            onCreate = { name, isKids, pin ->
                scope.launch {
                    val p = ProfileEntity(
                        id = "prof_${UUID.randomUUID().toString().take(8)}",
                        name = name,
                        avatarKey = if (isKids) "kids" else "nebula",
                        isKids = isKids,
                        pinCode = pin.takeIf { it.isNotBlank() }
                    )
                    watchTracker.saveProfile(p)
                    settingsStore.setActiveProfile(p.id)
                    showCreateProfile = false
                    onShowToast("Created profile $name")
                }
            },
            onDismiss = { showCreateProfile = false }
        )
    }

    pinPromptProfile?.let { target ->
        var pinInput by remember { mutableStateOf("") }
        GlassBottomSheet(onDismiss = { pinPromptProfile = null }) {
            Text("Enter PIN for ${target.name}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 6) pinInput = it },
                label = { Text("PIN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton(
                text = "Unlock Profile",
                onClick = {
                    if (pinInput == target.pinCode) {
                        scope.launch {
                            settingsStore.setActiveProfile(target.id)
                            pinPromptProfile = null
                            onShowToast("Switched to ${target.name}")
                        }
                    } else {
                        onShowToast("Incorrect PIN")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CreateProfileSheet(
    onCreate: (name: String, isKids: Boolean, pin: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isKids by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }

    GlassBottomSheet(onDismiss = onDismiss) {
        Text("New Profile", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Profile Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Kids Age-Rating Filter (PG & under)", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Switch(checked = isKids, onCheckedChange = { isKids = it })
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 6) pin = it.filter { ch -> ch.isDigit() } },
            label = { Text("Optional 4-6 Digit PIN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        GlassButton(
            text = "Create Profile",
            onClick = { if (name.isNotBlank()) onCreate(name.trim(), isKids, pin) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
