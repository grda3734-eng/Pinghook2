package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PingHookDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("PingHook", appName)
    assertEquals("com.rezacompany.pinghook", context.packageName)
  }

  @Test
  @Config(sdk = [29])
  fun `android 10 context and permission helpers are safe`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("PingHook", context.getString(R.string.app_name))
    assertEquals(false, com.example.permissions.PermissionHelper.needsNotificationPermission(context))
  }

  @Test
  fun `room migration 1 to 2 adds splitDnsEnabled, relayProfileId and relay_profiles table`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_test_1_2.db"
    context.deleteDatabase(dbName)
    val helper = FrameworkSQLiteOpenHelperFactory().create(
      SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : SupportSQLiteOpenHelper.Callback(1) {
          override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE games (
                packageName TEXT NOT NULL PRIMARY KEY,
                appName TEXT NOT NULL,
                lastPingMs INTEGER,
                lastJitterMs INTEGER,
                lastPacketLossPercent INTEGER,
                dnsPresetId TEXT NOT NULL,
                protocol TEXT NOT NULL,
                isolatedTunnel INTEGER NOT NULL,
                addedAt INTEGER NOT NULL
              )
              """.trimIndent()
            )
            db.execSQL(
              "INSERT INTO games VALUES ('com.tencent.ig', 'PUBG Mobile', 45, 2, 0, 'auto_fastest', 'DOH', 1, 1000)"
            )
          }

          override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        })
        .build()
    )

    val sqliteDb = helper.writableDatabase
    PingHookDatabase.MIGRATION_1_2.migrate(sqliteDb)

    sqliteDb.query("SELECT splitDnsEnabled, relayProfileId FROM games WHERE packageName = 'com.tencent.ig'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals(1, c.getInt(0))
      assertTrue(c.isNull(1))
    }
    sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='relay_profiles'").use { c ->
      assertTrue(c.moveToFirst())
    }
    helper.close()
    context.deleteDatabase(dbName)
  }
}
