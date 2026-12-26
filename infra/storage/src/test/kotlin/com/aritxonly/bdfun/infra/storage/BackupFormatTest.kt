package com.aritxonly.bdfun.infra.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupFormatTest {
    @Test fun prefsSnapshotRoundTripPreservesTypes() {
        val snapshot = PrefsSnapshot(
            bools = mapOf("dark" to true, "vibration" to false),
            ints = mapOf("quality" to 80),
            longs = mapOf("expires_at" to 1798221660670L),
            floats = mapOf("min_duration" to 2.5f, "speed" to 1.25f),
            strings = mapOf("cdn" to "auto", "user_id" to "024f52d59c1e1afaaeba4e486154a924"),
            stringSets = mapOf("home_channels" to setOf("recommend", "popular")),
        )
        val restored = PrefsSnapshot.fromJson(snapshot.toJson())
        assertEquals(snapshot, restored)
        // float 必须保持 float 桶，不能退化成 int/long。
        assertEquals(2.5f, restored.floats.getValue("min_duration"))
        assertEquals(80, restored.ints.getValue("quality"))
        assertEquals(1798221660670L, restored.longs.getValue("expires_at"))
    }

    @Test fun accountJsonRoundTripAndRejectsInvalid() {
        val raw = "SESSDATA\tabc%2C123\t.bilibili.com\t/\t0\nbili_jct\tcsrf\t.bilibili.com\t/\t1893456000000"
        val json = BackupFormat.accountJson(raw)
        assertEquals(raw, BackupFormat.parseAccount(json))
        assertNull(BackupFormat.parseAccount("not json"))
        assertNull(BackupFormat.parseAccount("""{"type":"other","formatVersion":1,"cookies":"x"}"""))
        assertNull(BackupFormat.parseAccount("""{"type":"bdfun_te_account","formatVersion":2,"cookies":"x"}"""))
        assertNull(BackupFormat.parseAccount("""{"type":"bdfun_te_account","formatVersion":1,"cookies":"  "}"""))
    }

    @Test fun settingsAndPrefsJsonRoundTrip() {
        val snapshot = PrefsSnapshot(bools = mapOf("a" to true), floats = mapOf("b" to 3f), strings = mapOf("c" to "d"))
        val json = BackupFormat.settingsJson(mapOf("settings" to snapshot, "mine_layout" to PrefsSnapshot(ints = mapOf("x" to 1))))
        val parsed = BackupFormat.parseSettings(json)
        assertNotNull(parsed)
        assertEquals(snapshot, parsed!!.getValue("settings"))
        assertEquals(1, parsed.getValue("mine_layout").ints.getValue("x"))
        assertNull(BackupFormat.parseSettings("""{"type":"bdfun_te_settings","formatVersion":1,"prefs":{}}"""))
        assertNull(BackupFormat.parseSettings("""{"type":"x","formatVersion":1,"prefs":{"a":{}}}"""))
        val prefsJson = BackupFormat.prefsJson(snapshot)
        assertEquals(snapshot, BackupFormat.parsePrefs(prefsJson))
        assertNull(BackupFormat.parsePrefs("{}"))
    }

    @Test fun archiveRoundTripAndValidation() {
        val meta = BackupMeta("bdFun TE", "1.0.0beta-debug", 10000, "2026-12-26T02:00:00+08:00")
        val entries = mapOf(
            BackupFormat.FILE_SETTINGS to BackupFormat.settingsJson(mapOf("settings" to PrefsSnapshot(bools = mapOf("x" to true)))),
            BackupFormat.FILE_ACCOUNT to BackupFormat.accountJson("SESSDATA\tv\t.bilibili.com\t/\t0"),
            BackupFormat.FILE_PLAYBACK_PROGRESS to BackupFormat.prefsJson(PrefsSnapshot(longs = mapOf("p_BV1" to 1234L))),
        )
        val bytes = BackupArchive.build(meta, entries)
        val parsed = BackupArchive.parse(bytes)
        assertNotNull(parsed)
        assertEquals("bdFun TE", parsed!!.meta.appName)
        assertEquals(10000, parsed.meta.versionCode)
        assertEquals(entries.keys.toList(), parsed.meta.files)
        entries.forEach { (name, text) -> assertEquals(text, parsed.entries.getValue(name)) }
        assertNull(parsed.warning("bdFun TE", 10000))
        assertTrue(parsed.warning("OtherApp", 9999)!!.contains("此数据包来自「bdFun TE」"))
        assertTrue(parsed.warning("OtherApp", 9999)!!.contains("构建号 9999"))
    }

    @Test fun archiveRejectsCorruptOrForeignInput() {
        assertNull(BackupArchive.parse(ByteArray(0)))
        assertNull(BackupArchive.parse(byteArrayOf(1, 2, 3, 4)))
        // 合法 zip 但缺少 meta.json。
        val noMeta = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("settings.json")); zip.write("{}".toByteArray()); zip.closeEntry()
            }
        }.toByteArray()
        assertNull(BackupArchive.parse(noMeta))
        // meta 类型不对 / 版本过新。
        val badMeta = zipOf(BackupFormat.FILE_META to """{"type":"other","formatVersion":1}""")
        assertNull(BackupArchive.parse(badMeta))
        val future = zipOf(BackupFormat.FILE_META to """{"type":"bdfun_te_data_archive","formatVersion":9}""")
        assertNull(BackupArchive.parse(future))
        val zero = zipOf(BackupFormat.FILE_META to """{"type":"bdfun_te_data_archive","formatVersion":0}""")
        assertNull(BackupArchive.parse(zero))
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
