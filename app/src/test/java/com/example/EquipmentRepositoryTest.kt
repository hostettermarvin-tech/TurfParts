package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.PartsAiService
import com.example.data.local.AdminPreferences
import com.example.data.local.TurfPartsDatabase
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.ServiceScheduleStatus
import com.example.data.pdf.PdfStorageManager
import com.example.data.repository.DataSnapshotExporter
import com.example.data.repository.EquipmentRepository
import com.example.data.repository.LocalPdfAssetProvider
import com.example.data.repository.LocalRoomDataSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EquipmentRepositoryTest {

  private lateinit var database: TurfPartsDatabase
  private lateinit var source: LocalRoomDataSource
  private lateinit var exporter: DataSnapshotExporter
  private lateinit var repository: EquipmentRepository

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    database = Room.inMemoryDatabaseBuilder(context, TurfPartsDatabase::class.java).build()
    source = LocalRoomDataSource(database)
    exporter = DataSnapshotExporter(context, source)
    val storage = PdfStorageManager(context)
    repository = EquipmentRepository(
      source, LocalPdfAssetProvider(storage), storage, exporter, AdminPreferences(context), PartsAiService()
    )
  }

  @After
  fun tearDown() = database.close()

  private suspend fun saveRule(id: Long = 0L, oil: String = "10W-30", interval: Double = 50.0): Long {
    val category = source.getAllCategories().firstOrNull()?.id ?: run {
      repository.saveCategory(name = "Mowers", iconKey = "mower", rangeStart = 200, rangeEnd = 299)
      source.getAllCategories().first().id
    }
    val part = source.getAllCatalogParts().firstOrNull()?.id
      ?: repository.saveCatalogPart(0L, "482879", "", "Blade", "Blade", "Dealer", 24.5, "")
    return repository.saveRuleTemplate(
      id, category, "Scag", "Turf Tiger", "Kohler", oil, "Gas", MeterUnit.HOURS, "",
      listOf(part to 3), listOf(Triple("Oil Service", interval, IntervalUnit.HOURS to 5.0))
    )
  }

  private suspend fun createUnit(ruleId: Long, meter: Double = 1200.0): Long =
    repository.generateProfilesWithIdsFromRule(ruleId, 201, 1, meter, 2020).single().first

  @Test
  fun `high meter unit is not overdue when generated`() = runBlocking<Unit> {
    val unit = createUnit(saveRule())
    val schedule = repository.observeProfileDetail(unit).first()!!.schedules.single()
    assertEquals(ServiceScheduleStatus.ON_TRACK, schedule.status)
    assertEquals(1250.0, schedule.nextDueValue!!, 0.0)
  }

  @Test
  fun `editing a rule keeps its sync id`() = runBlocking<Unit> {
    val rule = saveRule()
    val before = source.getRuleTemplateById(rule)!!.syncId
    saveRule(id = rule, oil = "15W-40")
    assertEquals(before, source.getRuleTemplateById(rule)!!.syncId)
  }

  @Test
  fun `rule edits and sync keep specs customised on a unit`() = runBlocking<Unit> {
    val rule = saveRule()
    val standard = createUnit(rule)
    val custom = createUnit(rule)
    source.saveProfile(source.getProfileById(custom)!!.copy(oilSpec = "Synthetic 20W-50"))

    saveRule(id = rule, oil = "15W-40", interval = 75.0)
    repository.syncRuleToMatchingProfiles(rule)

    assertEquals("15W-40", source.getProfileById(standard)!!.oilSpec)
    assertEquals("Synthetic 20W-50", source.getProfileById(custom)!!.oilSpec)
    assertEquals(75.0, source.getSchedulesForProfile(standard).single().intervalValue, 0.0)
  }

  @Test
  fun `deleting the latest service log restores the previous completion`() = runBlocking<Unit> {
    val unit = createUnit(saveRule())
    val schedule = source.getSchedulesForProfile(unit).single().id
    repository.logServiceEvent(unit, schedule, "Oil Service", 1_000L, 1210.0, "", "", 0.0, "", true)
    repository.logServiceEvent(unit, schedule, "Oil Service", 2_000L, 1260.0, "", "", 0.0, "", true)

    repository.deleteServiceLog(unit, source.getServiceLogsForProfile(unit).first().id)

    val restored = source.getScheduleById(schedule)!!
    assertEquals(1_000L, restored.lastCompletedAt)
    assertEquals(1210.0, restored.lastCompletedMeter!!, 0.0)
  }

  @Test
  fun `clearing data leaves categories to work with`() = runBlocking<Unit> {
    createUnit(saveRule())
    repository.clearAllData()
    assertTrue(source.getAllProfiles().isEmpty())
    assertEquals(7, source.getAllCategories().size)
  }

  @Test
  fun `snapshot links unit parts to their unit`() = runBlocking<Unit> {
    val unit = createUnit(saveRule())
    val json = JSONObject(exporter.buildSnapshotJson())
    val part = json.getJSONArray("profileParts").getJSONObject(0)
    assertEquals(source.getProfileById(unit)!!.syncId, part.getString("profileSyncId"))
    assertEquals(1, json.getJSONArray("ruleParts").length())
    assertEquals(1, json.getJSONArray("ruleServiceSchedules").length())
  }
}
