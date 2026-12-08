package org.tirasweel.kaimonologger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.data.ConnectionTestResult
import org.tirasweel.kaimonologger.data.FontSizePreset

@Composable
fun SettingsScreen(
    serverUrl: String,
    apiToken: String,
    fontSizePreset: FontSizePreset,
    isConfigured: Boolean,
    storeCount: Int,
    tagCount: Int,
    isTestingConnection: Boolean,
    connectionTestResult: ConnectionTestResult?,
    onSelectFontSizePreset: (FontSizePreset) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onSave: (String, String) -> Unit,
    onOpenStoreManagement: () -> Unit,
) {
    var urlInput by remember { mutableStateOf(serverUrl) }
    var tokenInput by remember { mutableStateOf(apiToken) }
    var showToken by remember { mutableStateOf(false) }

    LaunchedEffect(serverUrl, apiToken) {
        urlInput = serverUrl
        tokenInput = apiToken
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "ローカルサーバ接続設定",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "自宅LAN / VPN接続時のサーバURLとBearerトークンを設定します。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = { Text("サーバURL") },
            placeholder = { Text("http://100.64.0.10:8000") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            label = { Text("APIトークン (Bearer)") },
            placeholder = { Text("未設定の場合は空欄") },
            singleLine = true,
            visualTransformation = if (showToken) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = { showToken = !showToken }) {
                    Icon(
                        imageVector = if (showToken) {
                            Icons.Default.VisibilityOff
                        } else {
                            Icons.Default.Visibility
                        },
                        contentDescription = if (showToken) "トークンを隠す" else "トークンを表示",
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { onTestConnection(urlInput, tokenInput) },
                enabled = !isTestingConnection && urlInput.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                if (isTestingConnection) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("接続テスト")
                }
            }

            Button(
                onClick = { onSave(urlInput, tokenInput) },
                modifier = Modifier.weight(1f),
            ) {
                Text("保存して同期")
            }
        }

        if (connectionTestResult != null) {
            val containerColor = if (connectionTestResult.ok) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
            val contentColor = if (connectionTestResult.ok) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = containerColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = connectionTestResult.message,
                    color = contentColor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "補足: 接続に失敗する場合は、端末のVPN接続およびサーバ側で待ち受けているポート番号を確認してください。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = "表示設定（文字サイズ）",
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FontSizePreset.entries.forEach { preset ->
                FilterChip(
                    selected = fontSizePreset == preset,
                    onClick = { onSelectFontSizePreset(preset) },
                    label = { Text(preset.label) },
                )
            }
        }
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "表示プレビュー: 洗濯洗剤（日用品）",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "残り1/4 ・ 予想切れ日 2026-12-14 ・ 前回 ¥398 @ ドラッグストア",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (isConfigured) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "マスタ管理",
                style = MaterialTheme.typography.titleMedium,
            )
            Card(
                onClick = onOpenStoreManagement,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "店舗・店の種類を管理",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "登録済み店舗: ${storeCount}件 / 店の種類: ${tagCount}件",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                    )
                }
            }
        }
    }
}
