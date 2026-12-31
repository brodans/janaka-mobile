package com.janaka.presensi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Session
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.theme.Brand
import org.jetbrains.compose.resources.painterResource

@Composable
fun LoginScreen(app: AppViewModel) {
    SystemBars(darkIcons = false)
    val busy by app.busy.collectAsStateWithLifecycle()
    val session by app.session.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) { app.messages.collect { error = it } }
    val submit = {
        focus.clearFocus()
        error = null
        app.login(username, password)
    }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep))
                )
                .statusBarsPadding()
                .padding(top = 40.dp, bottom = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(Res.drawable.logo_janaka), "Logo JANAKA", Modifier.size(116.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                "JANAKA",
                color = Brand.Cream,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
            )
            Text(
                "Presensi pegawai",
                color = Brand.Gold,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Surface(
            Modifier.fillMaxWidth().offset(y = (-32).dp),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp).navigationBarsPadding()) {
                Text("Masuk ke akun Anda", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Gunakan username dan kata sandi dari admin.",
                    Modifier.padding(top = 4.dp, bottom = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                (error ?: (session as? Session.SignedOut)?.reason)?.let {
                    Banner("Belum bisa masuk", it, Tone.ERROR, Icons.Rounded.ErrorOutline)
                    Spacer(Modifier.height(16.dp))
                }
                OutlinedTextField(
                    username,
                    { username = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("NIP atau username") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Badge, null) },
                    shape = MaterialTheme.shapes.medium,
                    enabled = !busy,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            autoCorrectEnabled = false,
                        ),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    password,
                    { password = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Kata sandi") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                    shape = MaterialTheme.shapes.medium,
                    enabled = !busy,
                    trailingIcon = {
                        IconButton({ visible = !visible }) {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff
                                else Icons.Rounded.Visibility,
                                if (visible) "Sembunyikan kata sandi" else "Tampilkan kata sandi",
                            )
                        }
                    },
                    visualTransformation =
                        if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                Spacer(Modifier.height(20.dp))
                PrimaryButton(
                    "Masuk",
                    submit,
                    enabled = username.isNotBlank() && password.isNotBlank(),
                    busy = busy,
                )
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.PhonelinkLock,
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Akun akan terikat ke HP ini. Untuk pindah HP, minta admin mereset perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    Modifier.fillMaxWidth().padding(top = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Versi ${app.config.versionName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}
