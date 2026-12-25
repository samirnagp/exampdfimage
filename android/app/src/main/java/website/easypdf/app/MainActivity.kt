package website.easypdf.app

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import website.easypdf.app.data.AppTab
import website.easypdf.app.data.ExamId
import website.easypdf.app.data.SavedDownload
import website.easypdf.app.engine.StorageHelper
import website.easypdf.app.ui.components.EasyPdfBottomNav
import website.easypdf.app.ui.components.EasyPdfHeader
import website.easypdf.app.ui.screens.DownloadsScreen
import website.easypdf.app.ui.screens.ExamHomeScreen
import website.easypdf.app.ui.screens.ExamUploadScreen
import website.easypdf.app.ui.theme.EasyPdfColors
import website.easypdf.app.ui.theme.EasyPdfTheme

private const val UI_PREFS = "easypdf_ui_prefs"
private const val KEY_DARK_MODE = "dark_mode_enabled"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialDark = getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DARK_MODE, false)

        applySystemBars(initialDark)
        setContent {
            var isDarkTheme by remember { mutableStateOf(initialDark) }

            SideEffect {
                applySystemBars(isDarkTheme)
            }

            EasyPdfTheme(darkTheme = isDarkTheme) {
                EasyPdfApp(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        val next = !isDarkTheme
                        isDarkTheme = next
                        getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean(KEY_DARK_MODE, next)
                            .apply()
                    },
                )
            }
        }
    }

    private fun applySystemBars(isDark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            },
            navigationBarStyle = if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            },
        )
    }
}

@Composable
private fun EasyPdfApp(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val c = EasyPdfColors.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var selectedExam by remember { mutableStateOf(ExamId.IBPS) }
    var downloads by remember { mutableStateOf<List<SavedDownload>>(emptyList()) }

    fun refreshHistory() {
        downloads = StorageHelper.loadHistory(context)
    }

    LaunchedEffect(Unit) {
        refreshHistory()
    }

    Scaffold(
        containerColor = c.surface,
        topBar = {
            EasyPdfHeader(
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onLogoClick = { activeTab = AppTab.HOME },
            )
        },
        bottomBar = {
            EasyPdfBottomNav(
                activeTab = activeTab,
                downloadCount = downloads.size,
                onSelectTab = { activeTab = it },
            )
        },
    ) { contentPadding ->
        when (activeTab) {
            AppTab.HOME -> ExamHomeScreen(
                contentPadding = contentPadding,
                onSelectExam = { examId ->
                    selectedExam = examId
                    activeTab = AppTab.UPLOAD
                },
            )
            AppTab.UPLOAD -> ExamUploadScreen(
                contentPadding = contentPadding,
                selectedExam = selectedExam,
                onChangeExam = { selectedExam = it },
                onBackHome = { activeTab = AppTab.HOME },
                onHistoryUpdated = { refreshHistory() },
            )
            AppTab.DOWNLOADS -> DownloadsScreen(
                contentPadding = contentPadding,
                downloads = downloads,
                onDelete = { id ->
                    StorageHelper.deleteHistoryItem(context, id)
                    refreshHistory()
                },
                onClearAll = {
                    StorageHelper.clearHistory(context)
                    refreshHistory()
                },
                onGoToUpload = { activeTab = AppTab.UPLOAD },
            )
        }
    }
}
