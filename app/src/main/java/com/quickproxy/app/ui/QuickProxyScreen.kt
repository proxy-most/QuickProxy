package com.quickproxy.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickproxy.app.model.ParseResult
import com.quickproxy.app.model.ProxyConfig
import com.quickproxy.app.model.ProxyParser
import com.quickproxy.app.model.ProxyProtocol
import com.quickproxy.app.net.ProxyTestResult
import com.quickproxy.app.net.ProxyTester
import com.quickproxy.app.ui.theme.AccentAmber
import com.quickproxy.app.ui.theme.AccentCyan
import com.quickproxy.app.ui.theme.AccentEmerald
import com.quickproxy.app.ui.theme.AccentRed
import com.quickproxy.app.ui.theme.SlateBg
import com.quickproxy.app.ui.theme.SlateCard
import com.quickproxy.app.ui.theme.SlateCardElevated
import com.quickproxy.app.ui.theme.TextPrimary
import com.quickproxy.app.ui.theme.TextSecondary
import com.quickproxy.app.vpn.VpnConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun QuickProxyScreen(
    vpnState: VpnConnectionState,
    initialInput: String,
    savedProxies: List<ProxyConfig>,
    onInputChanged: (String) -> Unit,
    onConnect: (ProxyConfig) -> Unit,
    onDisconnect: () -> Unit,
    onDeleteSaved: (String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var rawInput by remember { mutableStateOf(initialInput) }
    var selectedProtocol by remember { mutableStateOf(ProxyProtocol.HTTP) }
    var showManualFields by remember { mutableStateOf(false) }

    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("") }
    var manualUser by remember { mutableStateOf("") }
    var manualPass by remember { mutableStateOf("") }

    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ProxyTestResult?>(null) }

    val parseResult = remember(rawInput, selectedProtocol) {
        ProxyParser.parse(rawInput, selectedProtocol)
    }

    val parsedConfig = (parseResult as? ParseResult.Success)?.config

    // Keep protocol chip synced if user pasted a string with explicit scheme (e.g. http://)
    LaunchedEffect(rawInput) {
        val trimmed = rawInput.trim().lowercase()
        when {
            trimmed.startsWith("socks5://") || trimmed.startsWith("socks5h://") ->
                selectedProtocol = ProxyProtocol.SOCKS5
            trimmed.startsWith("https://") || trimmed.startsWith("http://") ->
                selectedProtocol = ProxyProtocol.HTTP
        }
        onInputChanged(rawInput)
        testResult = null
    }

    // Sync manual fields when user expands them from a parsed config
    fun syncManualFromParsed(cfg: ProxyConfig?) {
        if (cfg != null) {
            selectedProtocol = cfg.protocol
            manualHost = cfg.host
            manualPort = cfg.port.toString()
            manualUser = cfg.username
            manualPass = cfg.password
        }
    }

    fun updateRawFromManual(
        proto: ProxyProtocol = selectedProtocol,
        host: String = manualHost,
        port: String = manualPort,
        user: String = manualUser,
        pass: String = manualPass
    ) {
        val cleanHost = host.trim()
        val cleanPort = port.trim()
        if (cleanHost.isNotEmpty() || cleanPort.isNotEmpty()) {
            val auth = if (user.isNotBlank() || pass.isNotBlank()) "$user:$pass@" else ""
            rawInput = "${proto.scheme}://$auth$cleanHost:$cleanPort"
        }
    }

    Scaffold(
        containerColor = SlateBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AccentCyan.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "QuickProxy",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Весь трафик через ваш прокси",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Status & Big Power Button Card
            ConnectionStatusCard(
                vpnState = vpnState,
                canConnect = parsedConfig != null,
                onToggle = {
                    when (vpnState) {
                        is VpnConnectionState.Connected,
                        is VpnConnectionState.Connecting -> onDisconnect()
                        else -> parsedConfig?.let { onConnect(it) }
                    }
                }
            )

            // Quick Paste Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Быстрая вставка прокси",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        TextButton(
                            onClick = {
                                val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                                if (clip.isNotEmpty()) {
                                    rawInput = clip
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Вставить")
                        }
                    }

                    // Protocol selector chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ProxyProtocol.entries.forEach { proto ->
                            val selected = selectedProtocol == proto
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedProtocol = proto
                                    val trimmed = rawInput.trim()
                                    if (trimmed.contains("://")) {
                                        val rest = trimmed.substringAfter("://")
                                        rawInput = "${proto.scheme}://$rest"
                                    }
                                },
                                label = { Text(proto.label, fontWeight = FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = AccentCyan,
                                    containerColor = SlateCardElevated,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = Color.Transparent,
                                    selectedBorderColor = AccentCyan.copy(alpha = 0.5f)
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = rawInput,
                        onValueChange = { rawInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "ip:port:login:pass или socks5://user:pass@ip:port",
                                color = TextSecondary.copy(alpha = 0.7f),
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        trailingIcon = {
                            if (rawInput.isNotEmpty()) {
                                IconButton(onClick = { rawInput = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Очистить",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                            focusedContainerColor = SlateBg.copy(alpha = 0.6f),
                            unfocusedContainerColor = SlateBg.copy(alpha = 0.6f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    // Parsed preview or error hint
                    if (rawInput.isNotBlank()) {
                        when (parseResult) {
                            is ParseResult.Success -> {
                                val cfg = parseResult.config
                                Surface(
                                    color = AccentEmerald.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = AccentEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${cfg.protocol.label} • ${cfg.displayAddress()}" +
                                                if (cfg.hasAuth) " • с авторизацией" else " • без пароля",
                                            color = AccentEmerald,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            is ParseResult.Error -> {
                                Surface(
                                    color = AccentRed.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = AccentRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = parseResult.message,
                                            color = AccentRed,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Test result banner
                    testResult?.let { res ->
                        val isOk = res is ProxyTestResult.Success
                        val color = if (isOk) AccentEmerald else AccentRed
                        val text = when (res) {
                            is ProxyTestResult.Success -> res.details
                            is ProxyTestResult.Failure -> res.reason
                        }
                        Surface(
                            color = color.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = text,
                                color = color,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    // Action row: Test + Connect/Disconnect
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cfg = parsedConfig ?: return@OutlinedButton
                                isTesting = true
                                testResult = null
                                scope.launch {
                                    val result = ProxyTester.testWithAutoDetect(cfg)
                                    if (result is ProxyTestResult.Success && result.detectedProtocol != selectedProtocol) {
                                        selectedProtocol = result.detectedProtocol
                                        val trimmed = rawInput.trim()
                                        if (trimmed.contains("://")) {
                                            rawInput = "${result.detectedProtocol.scheme}://${trimmed.substringAfter("://")}"
                                        }
                                    }
                                    testResult = result
                                    isTesting = false
                                }
                            },
                            enabled = parsedConfig != null && !isTesting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.45f))
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentCyan
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.NetworkCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Проверить")
                            }
                        }

                        val isConnectedOrConnecting = vpnState is VpnConnectionState.Connected ||
                            vpnState is VpnConnectionState.Connecting

                        Button(
                            onClick = {
                                if (isConnectedOrConnecting) {
                                    onDisconnect()
                                } else {
                                    parsedConfig?.let { onConnect(it) }
                                }
                            },
                            enabled = isConnectedOrConnecting || parsedConfig != null,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isConnectedOrConnecting) AccentRed else AccentCyan,
                                contentColor = if (isConnectedOrConnecting) Color.White else Color(0xFF031524)
                            )
                        ) {
                            Text(
                                text = if (isConnectedOrConnecting) "Отключить" else "Подключить",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Expandable manual entry fields
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (!showManualFields) {
                                    syncManualFromParsed(parsedConfig)
                                }
                                showManualFields = !showManualFields
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ввести поля вручную (IP, порт, логин)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Icon(
                            imageVector = if (showManualFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showManualFields) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = manualHost,
                                    onValueChange = {
                                        manualHost = it
                                        updateRawFromManual(host = it)
                                    },
                                    label = { Text("IP или домен") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.8f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = manualPort,
                                    onValueChange = { value ->
                                        val digits = value.filter { it.isDigit() }.take(5)
                                        manualPort = digits
                                        updateRawFromManual(port = digits)
                                    },
                                    label = { Text("Порт") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = manualUser,
                                    onValueChange = {
                                        manualUser = it
                                        updateRawFromManual(user = it)
                                    },
                                    label = { Text("Логин (опц.)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = manualPass,
                                    onValueChange = {
                                        manualPass = it
                                        updateRawFromManual(pass = it)
                                    },
                                    label = { Text("Пароль (опц.)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Saved proxies history
            if (savedProxies.isNotEmpty()) {
                Text(
                    text = "Недавние прокси",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedProxies.forEach { item ->
                        val isActive = (vpnState as? VpnConnectionState.Connected)?.config?.let {
                            it.host == item.host && it.port == item.port && it.protocol == item.protocol
                        } == true

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) AccentEmerald.copy(alpha = 0.14f) else SlateCard
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) AccentEmerald.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.05f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedProtocol = item.protocol
                                    rawInput = item.toShareableString()
                                    syncManualFromParsed(item)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = AccentCyan.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = item.protocol.label,
                                                color = AccentCyan,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = item.displayAddress(),
                                            color = TextPrimary,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (item.hasAuth) {
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = TextSecondary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Логин: ${item.username}",
                                                color = TextSecondary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteSaved(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    vpnState: VpnConnectionState,
    canConnect: Boolean,
    onToggle: () -> Unit
) {
    val statusColor by animateColorAsState(
        targetValue = when (vpnState) {
            is VpnConnectionState.Connected -> AccentEmerald
            is VpnConnectionState.Connecting -> AccentAmber
            is VpnConnectionState.Error -> AccentRed
            VpnConnectionState.Disconnected -> TextSecondary
        },
        label = "statusColor"
    )

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(vpnState) {
        if (vpnState is VpnConnectionState.Connected) {
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - vpnState.connectedSinceMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            elapsedSeconds = 0L
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (vpnState) {
                        is VpnConnectionState.Connected -> "Подключено"
                        is VpnConnectionState.Connecting -> "Подключение..."
                        is VpnConnectionState.Error -> "Ошибка подключения"
                        VpnConnectionState.Disconnected -> "Отключено"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (vpnState) {
                        is VpnConnectionState.Connected ->
                            "${vpnState.config.protocol.label} • ${vpnState.config.displayAddress()} • ${formatDuration(elapsedSeconds)}"
                        is VpnConnectionState.Connecting ->
                            "Запуск туннеля для ${vpnState.config.displayAddress()}"
                        is VpnConnectionState.Error -> vpnState.message
                        VpnConnectionState.Disconnected ->
                            "Вставьте прокси ниже и нажмите «Подключить»"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.width(12.dp))

            val buttonEnabled = vpnState is VpnConnectionState.Connected ||
                vpnState is VpnConnectionState.Connecting ||
                canConnect

            Surface(
                onClick = onToggle,
                enabled = buttonEnabled,
                shape = CircleShape,
                color = statusColor.copy(alpha = if (buttonEnabled) 0.2f else 0.08f),
                border = BorderStroke(2.dp, statusColor.copy(alpha = if (buttonEnabled) 0.85f else 0.25f)),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (vpnState is VpnConnectionState.Connecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = statusColor,
                            strokeWidth = 3.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Включить или выключить прокси",
                            tint = if (buttonEnabled) statusColor else TextSecondary.copy(alpha = 0.4f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
