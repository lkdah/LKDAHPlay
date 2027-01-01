package com.shilapi.xcertplay

import com.shilapi.xcertplay.cs11.Cs11AppUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class Cs11AppUpdateTest {
    @Test
    fun githubReleaseWithNumericTagYieldsTheApk() {
        val release = Cs11AppUpdate.parseGithubRelease(
            """
            {
              "tag_name": "2",
              "name": "0.1.1-cs11",
              "body": "在线更新",
              "assets": [
                {
                  "name": "LKDAHPlay.apk",
                  "browser_download_url": "https://github.com/lkdah/LKDAHPlay/releases/download/2/LKDAHPlay.apk"
                }
              ]
            }
            """.trimIndent(),
        )
        assertNotNull(release)
        assertEquals(2, release!!.versionCode)
        assertEquals("0.1.1-cs11", release.versionName)
        assertEquals("在线更新", release.notes)
        assertTrue(release.apkUrl.endsWith("LKDAHPlay.apk"))
    }

    @Test
    fun latestJsonOnMainIsAcceptedWhenTheUrlIsGitHub() {
        val release = Cs11AppUpdate.parseLatestJson(
            """
            {
              "versionCode": 3,
              "versionName": "0.1.2-cs11",
              "apkUrl": "https://github.com/lkdah/LKDAHPlay/releases/download/3/LKDAHPlay.apk",
              "notes": "修车况"
            }
            """.trimIndent(),
        )
        assertNotNull(release)
        assertEquals(3, release!!.versionCode)
        assertEquals("修车况", release.notes)
    }

    @Test
    fun nonGithubDownloadUrlsAreRejected() {
        assertFalse(Cs11AppUpdate.allowedUrl("https://example.com/LKDAHPlay.apk"))
        assertFalse(Cs11AppUpdate.allowedUrl("http://github.com/lkdah/LKDAHPlay/releases/download/2/LKDAHPlay.apk"))
        assertTrue(Cs11AppUpdate.allowedUrl("https://objects.githubusercontent.com/github-production-release-asset/1"))
        assertNull(
            Cs11AppUpdate.parseLatestJson(
                """{"versionCode":3,"apkUrl":"https://example.com/LKDAHPlay.apk"}""",
            ),
        )
    }

    @Test
    fun versionTagsAcceptALeadingV() {
        assertEquals(4, Cs11AppUpdate.versionCodeFromTag("v4"))
        assertEquals(4, Cs11AppUpdate.versionCodeFromTag("4"))
        assertEquals(0, Cs11AppUpdate.versionCodeFromTag("cs11"))
    }
}
