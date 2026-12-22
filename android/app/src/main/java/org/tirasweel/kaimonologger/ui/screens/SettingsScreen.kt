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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.tirasweel.kaimonologger.BuildConfig
import org.tirasweel.kaimonologger.data.ConnectionTestResult
import org.tirasweel.kaimonologger.data.FontSizePreset

data class AppVersionInfo(
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
    val gitSha: String,
    val applicationId: String,
) {
    companion object {
        val Current: AppVersionInfo = AppVersionInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE,
            gitSha = BuildConfig.GIT_SHA,
            applicationId = BuildConfig.APPLICATION_ID,
        )
    }
}

data class AppInfoRow(
    val label: String,
    val value: String,
)

fun formatAppVersion(versionName: String, versionCode: Int): String =
    "$versionName ($versionCode)"

fun buildAppInfoRows(info: AppVersionInfo): List<AppInfoRow> = buildList {
    add(AppInfoRow("バージョン", formatAppVersion(info.versionName, info.versionCode)))
    add(AppInfoRow("ビルド種別", info.buildType))
    val trimmedSha = info.gitSha.trim()
    if (trimmedSha.isNotEmpty()) {
        add(AppInfoRow("コミットハッシュ", trimmedSha))
    }
    add(AppInfoRow("アプリID", info.applicationId))
}

@Composable
fun SettingsScreen(
    serverUrl: String,
    apiToken: String,
    fontSizePreset: FontSizePreset,
    isTestingConnection: Boolean,
    connectionTestResult: ConnectionTestResult?,
    onSelectFontSizePreset: (FontSizePreset) -> Unit,
    onTestConnection: (String, String) -> Unit,
    onSave: (String, String) -> Unit,
    appVersionInfo: AppVersionInfo = AppVersionInfo.Current,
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

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = "アプリ情報",
            style = MaterialTheme.typography.titleMedium,
        )
        val appInfoRows = remember(appVersionInfo) { buildAppInfoRows(appVersionInfo) }
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            SelectionContainer {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    appInfoRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = row.value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
