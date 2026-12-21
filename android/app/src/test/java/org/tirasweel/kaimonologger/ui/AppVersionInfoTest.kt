package org.tirasweel.kaimonologger.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.tirasweel.kaimonologger.ui.screens.AppInfoRow
import org.tirasweel.kaimonologger.ui.screens.AppVersionInfo
import org.tirasweel.kaimonologger.ui.screens.buildAppInfoRows
import org.tirasweel.kaimonologger.ui.screens.formatAppVersion

class AppVersionInfoTest {
    @Test
    fun formatAppVersionFormatsVersionNameAndCode() {
        assertEquals("0.1.0 (1)", formatAppVersion("0.1.0", 1))
        assertEquals("0.1.42 (42)", formatAppVersion("0.1.42", 42))
    }

    @Test
    fun buildAppInfoRowsIncludesGitShaWhenPresent() {
        val info = AppVersionInfo(
            versionName = "0.1.0",
            versionCode = 1,
            buildType = "debug",
            gitSha = "abc1234",
            applicationId = "org.tirasweel.kaimonologger",
        )

        assertEquals(
            listOf(
                AppInfoRow("バージョン", "0.1.0 (1)"),
                AppInfoRow("ビルド種別", "debug"),
                AppInfoRow("コミットハッシュ", "abc1234"),
                AppInfoRow("アプリID", "org.tirasweel.kaimonologger"),
            ),
            buildAppInfoRows(info),
        )
    }

    @Test
    fun buildAppInfoRowsOmitsGitShaWhenEmptyOrBlank() {
        val emptyInfo = AppVersionInfo(
            versionName = "0.1.5",
            versionCode = 5,
            buildType = "release",
            gitSha = "",
            applicationId = "org.tirasweel.kaimonologger",
        )
        val blankInfo = emptyInfo.copy(gitSha = "   ")
        val expected = listOf(
            AppInfoRow("バージョン", "0.1.5 (5)"),
            AppInfoRow("ビルド種別", "release"),
            AppInfoRow("アプリID", "org.tirasweel.kaimonologger"),
        )

        assertEquals(expected, buildAppInfoRows(emptyInfo))
        assertEquals(expected, buildAppInfoRows(blankInfo))
    }

    @Test
    fun buildAppInfoRowsTrimsGitSha() {
        val info = AppVersionInfo(
            versionName = "0.1.0",
            versionCode = 1,
            buildType = "debug",
            gitSha = "  def5678\n",
            applicationId = "org.tirasweel.kaimonologger",
        )

        assertEquals(
            listOf(
                AppInfoRow("バージョン", "0.1.0 (1)"),
                AppInfoRow("ビルド種別", "debug"),
                AppInfoRow("コミットハッシュ", "def5678"),
                AppInfoRow("アプリID", "org.tirasweel.kaimonologger"),
            ),
            buildAppInfoRows(info),
        )
    }
}
