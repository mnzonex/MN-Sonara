package com.mnzonex.sonara.feature.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.mnzonex.sonara.R
import com.mnzonex.sonara.core.designsystem.theme.AuroraBackdrop
import com.mnzonex.sonara.core.designsystem.theme.SonaraGlyph

@Composable
fun WelcomeFlow(onComplete: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("sonara_onboarding", android.content.Context.MODE_PRIVATE)
    }
    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var step by remember { mutableIntStateOf(0) }

    fun finish() {
        preferences.edit {
            putBoolean("permissions_prompted", true)
            putBoolean("welcome_complete", true)
        }
        onComplete()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        preferences.edit { putBoolean("audio_prompted", true) }
        step = 2
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        preferences.edit { putBoolean("notifications_prompted", true) }
        finish()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(98.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.sonara_brandmark),
                    contentDescription = "MN Sonara",
                    modifier = Modifier.size(62.dp)
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "MN SONARA",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.4.sp
            )
            Spacer(Modifier.height(22.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 25.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(3) { index ->
                            Box(
                                modifier = Modifier
                                    .size(if (index == step) 22.dp else 7.dp, 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (index == step) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    when (step) {
                        0 -> {
                            Text(
                                "Your music.\nYour moment.",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 29.sp,
                                lineHeight = 35.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "A calmer place for the songs you love. Find music, build playlists and keep your favourites close.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(26.dp))
                            Button(
                                onClick = { step = 1 },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(17.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("Get started", fontWeight = FontWeight.Bold)
                            }
                        }
                        1 -> {
                            SonaraGlyph("music", MaterialTheme.colorScheme.primary, 34.dp)
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Bring your music together",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 24.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(9.dp))
                            Text(
                                "Allow audio access to find songs already stored on your phone. Your music files stay on your device.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(25.dp))
                            Button(
                                onClick = {
                                    if (context.checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED) {
                                        preferences.edit { putBoolean("audio_prompted", true) }
                                        step = 2
                                    } else {
                                        audioPermissionLauncher.launch(audioPermission)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(17.dp)
                            ) {
                                Text("Allow music access", fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = {
                                    preferences.edit { putBoolean("audio_prompted", true) }
                                    step = 2
                                }
                            ) {
                                Text("Not now")
                            }
                        }
                        else -> {
                            SonaraGlyph("bell", MaterialTheme.colorScheme.primary, 34.dp)
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Stay in the moment",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 24.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(9.dp))
                            Text(
                                "Allow notifications for playback controls and download progress in your notification panel.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(25.dp))
                            Button(
                                onClick = {
                                    if (
                                        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        preferences.edit { putBoolean("notifications_prompted", true) }
                                        finish()
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(17.dp)
                            ) {
                                Text("Enable notifications", fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { finish() }) {
                                Text("Finish for now")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "MN ZONEX Dev",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
