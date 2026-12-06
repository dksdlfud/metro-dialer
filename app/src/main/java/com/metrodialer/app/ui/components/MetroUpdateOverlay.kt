package com.metrodialer.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.MetroProgressDots
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.util.AppUpdater
import com.metrodialer.app.util.UpdateCheckResult
import com.metrodialer.app.util.UpdateReleaseInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private sealed interface UpdateUiState {
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Available(val release: UpdateReleaseInfo) : UpdateUiState
    data class Downloading(
        val release: UpdateReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState
    data class NeedInstallPermission(
        val release: UpdateReleaseInfo,
        val apkFile: File
    ) : UpdateUiState
    data class ReadyToInstall(
        val release: UpdateReleaseInfo,
        val apkFile: File
    ) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * Windows Phone 8.1 Style In-App Auto-Update Overlay:
 * Checks GitHub Releases API, downloads the latest APK with a sharp WP8 progress bar,
 * handles Android 8+ Unknown-App-Sources permission smoothly, and launches the system installer.
 */
@Composable
fun MetroUpdateOverlay(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMetroColors.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember { AppUpdater.getCurrentVersionName(context) }

    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Checking) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val triggerInstall: (UpdateReleaseInfo, File) -> Unit = { release, apkFile ->
        if (AppUpdater.canRequestPackageInstalls(context)) {
            state = UpdateUiState.ReadyToInstall(release, apkFile)
            val launched = AppUpdater.launchApkInstaller(context, apkFile)
            if (!launched) {
                state = UpdateUiState.Error("설치 화면을 열 수 없습니다.")
            }
        } else {
            state = UpdateUiState.NeedInstallPermission(release, apkFile)
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val current = state
        if (current is UpdateUiState.NeedInstallPermission) {
            if (AppUpdater.canRequestPackageInstalls(context)) {
                triggerInstall(current.release, current.apkFile)
            } else {
                Toast.makeText(context, "알 수 없는 앱 설치 권한을 허용해 주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val runCheck: () -> Unit = {
        activeJob?.cancel()
        state = UpdateUiState.Checking
        activeJob = scope.launch {
            state = when (val res = AppUpdater.checkForUpdate(context)) {
                is UpdateCheckResult.UpdateAvailable -> UpdateUiState.Available(res.release)
                is UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate(res.currentVersion)
                is UpdateCheckResult.Error -> UpdateUiState.Error(res.message)
            }
        }
    }

    val startDownload: (UpdateReleaseInfo) -> Unit = { release ->
        activeJob?.cancel()
        state = UpdateUiState.Downloading(release, 0L, release.apkSizeBytes)
        activeJob = scope.launch {
            val result = AppUpdater.downloadApk(
                context = context,
                release = release,
                onProgress = { downloaded, total ->
                    state = UpdateUiState.Downloading(release, downloaded, total)
                }
            )
            result.fold(
                onSuccess = { apkFile ->
                    triggerInstall(release, apkFile)
                },
                onFailure = { err ->
                    state = UpdateUiState.Error(err.message ?: "APK 다운로드에 실패했습니다.")
                }
            )
        }
    }

    val openBrowserFallback: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Throwable) {
            Toast.makeText(context, "브라우저를 열 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        runCheck()
    }

    BackHandler {
        activeJob?.cancel()
        onDismiss()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .metroSwivelIn(triggerKey = "update_overlay")
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
    ) {
        // Top WP8 Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "설정",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable {
                        activeJob?.cancel()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                MetroIcon(
                    type = MetroIconType.CLOSE,
                    tint = colors.foreground,
                    size = 20.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = "앱 업데이트",
            color = colors.textPrimary,
            fontSize = 42.sp,
            fontWeight = FontWeight.ExtraLight
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "현재 설치된 버전 v$currentVersion",
            color = colors.textSecondary,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(color = colors.divider, thickness = 1.dp)
        Spacer(modifier = Modifier.height(20.dp))

        when (val s = state) {
            is UpdateUiState.Checking -> {
                MetroProgressDots(dotColor = colors.accent)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "최신 버전을 확인하고 있습니다...",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "GitHub 공식 릴리스 서버와 통신 중입니다.",
                    color = colors.textSecondary,
                    fontSize = 13.5.sp
                )
            }

            is UpdateUiState.UpToDate -> {
                Text(
                    text = "최신 버전입니다",
                    color = colors.accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "메트로 전화 v${s.currentVersion} 버전이 최신 상태입니다.",
                    color = colors.textSecondary,
                    fontSize = 14.5.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetroButton(
                        label = "다시 확인",
                        onClick = runCheck
                    )
                    MetroButton(
                        label = "닫기",
                        filled = true,
                        onClick = onDismiss
                    )
                }
            }

            is UpdateUiState.Available -> {
                val rel = s.release
                Text(
                    text = "새 버전 v${rel.versionName}",
                    color = colors.accent,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${rel.apkName} (${AppUpdater.formatBytes(rel.apkSizeBytes)})",
                    color = colors.textSecondary,
                    fontSize = 13.5.sp
                )

                if (rel.releaseNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(colors.surface)
                            .padding(14.dp)
                    ) {
                        val cleanedNotes = remember(rel.releaseNotes) {
                            rel.releaseNotes
                                .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
                                .replace("**", "")
                                .replace("`", "")
                                .replace("\u00B7", "/")
                        }
                        Text(
                            text = cleanedNotes,
                            color = colors.textPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                } else {
                    Spacer(modifier = Modifier.height(24.dp))
                }

                MetroButton(
                    label = "자동 다운로드 및 설치",
                    filled = true,
                    onClick = { startDownload(rel) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                MetroButton(
                    label = "브라우저에서 직접 받기",
                    onClick = { openBrowserFallback(rel.apkDownloadUrl) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is UpdateUiState.Downloading -> {
                val fraction = if (s.totalBytes > 0L) {
                    (s.downloadedBytes.toFloat() / s.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val percent = (fraction * 100f).toInt()

                Text(
                    text = "v${s.release.versionName} 다운로드 중...",
                    color = colors.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Sharp 0dp WP8 flat progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(colors.surfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(colors.accent)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${AppUpdater.formatBytes(s.downloadedBytes)} / ${AppUpdater.formatBytes(s.totalBytes)}",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "$percent%",
                        color = colors.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
                MetroButton(
                    label = "취소",
                    onClick = {
                        activeJob?.cancel()
                        state = UpdateUiState.Available(s.release)
                    }
                )
            }

            is UpdateUiState.NeedInstallPermission -> {
                Text(
                    text = "앱 설치 권한 필요",
                    color = colors.accent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "APK 다운로드가 완료되었습니다. 이 출처 허용을 켜고 돌아오면 자동으로 설치 화면이 열립니다.",
                    color = colors.textSecondary,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp
                )
                Spacer(modifier = Modifier.height(22.dp))
                MetroButton(
                    label = "설치 권한 허용하기",
                    filled = true,
                    onClick = {
                        val intent = AppUpdater.createUnknownSourcesIntent(context)
                        if (intent != null) {
                            unknownSourcesLauncher.launch(intent)
                        } else {
                            triggerInstall(s.release, s.apkFile)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is UpdateUiState.ReadyToInstall -> {
                Text(
                    text = "다운로드 완료",
                    color = colors.accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "안드로이드 설치 창에서 업데이트 버튼을 누르면 v${s.release.versionName} 설치가 완료됩니다.",
                    color = colors.textSecondary,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp
                )
                Spacer(modifier = Modifier.height(22.dp))
                MetroButton(
                    label = "설치 창 다시 열기",
                    filled = true,
                    onClick = { triggerInstall(s.release, s.apkFile) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is UpdateUiState.Error -> {
                Text(
                    text = "업데이트 확인 실패",
                    color = colors.endCallRed,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Light
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = s.message,
                    color = colors.textSecondary,
                    fontSize = 14.5.sp
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetroButton(
                        label = "다시 시도",
                        filled = true,
                        onClick = runCheck
                    )
                    MetroButton(
                        label = "릴리스 열기",
                        onClick = { openBrowserFallback(AppUpdater.RELEASES_PAGE_URL) }
                    )
                }
            }
        }
    }
}
