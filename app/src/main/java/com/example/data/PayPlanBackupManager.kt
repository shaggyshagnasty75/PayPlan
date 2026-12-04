package com.example.data

import com.example.data.local.CalendarItemEntity
import com.example.data.local.PaydayBillEntity
import com.example.data.local.PaydayRuleEntity
import com.example.model.CalendarItemType
import com.example.model.PaydayScheduleType
import com.example.model.RecurringRuleKind
import com.example.util.CalendarDateUtils
import org.json.JSONArray
import org.json.JSONObject

data class DecodedPayPlanBackup(
    val savedPhoneNumber: String,
    val includeShoppingInCushion: Boolean,
    val paydayRules: List<PaydayRuleEntity>,
    val paydayBills: List<PaydayBillEntity>,
    val calendarItems: List<CalendarItemEntity>,
)

data class BackupRestoreStats(
    val rulesCount: Int,
    val paydayBillsCount: Int,
    val calendarItemsCount: Int,
    val replacedExisting: Boolean,
)

object PayPlanBackupManager {

    private const val BACKUP_FORMAT_VERSION = 2

    fun encodeBackupJson(
        rules: List<PaydayRuleEntity>,
        bills: List<PaydayBillEntity>,
        items: List<CalendarItemEntity>,
        savedPhoneNumber: String,
        includeShoppingInCushion: Boolean = true,
        exportedAtMillis: Long = System.currentTimeMillis(),
    ): String {
        val root = JSONObject()
        root.put("app", "PayPlan")
        root.put("version", BACKUP_FORMAT_VERSION)
        root.put("exportedAtMillis", exportedAtMillis)
        root.put("savedPhoneNumber", savedPhoneNumber)
        root.put("includeShoppingInCushion", includeShoppingInCushion)

        val rulesArr = JSONArray()
        rules.forEach { rule ->
            rulesArr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("label", rule.label)
                    put("amountCents", rule.amountCents)
                    put("ruleKind", rule.ruleKind)
                    put("scheduleType", rule.scheduleType)
                    put("dayOfMonth", rule.dayOfMonth)
                    put("nthOrdinal", rule.nthOrdinal)
                    put("dayOfWeek", rule.dayOfWeek)
                    put("anchorDate", rule.anchorDate)
                    put("notes", rule.notes)
                    put("active", rule.active)
                    put("createdAtMillis", rule.createdAtMillis)
                    put("updatedAtMillis", rule.updatedAtMillis)
                }
            )
        }
        root.put("paydayRules", rulesArr)

        val billsArr = JSONArray()
        bills.forEach { bill ->
            billsArr.put(
                JSONObject().apply {
                    put("id", bill.id)
                    put("paydayRuleId", bill.paydayRuleId)
                    put("title", bill.title)
                    put("amountCents", bill.amountCents)
                    put("notes", bill.notes)
                    put("active", bill.active)
                    put("createdAtMillis", bill.createdAtMillis)
                    put("updatedAtMillis", bill.updatedAtMillis)
                }
            )
        }
        root.put("paydayBills", billsArr)

        val itemsArr = JSONArray()
        items.forEach { item ->
            itemsArr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("dateKey", item.dateKey)
                    put("itemType", item.itemType)
                    put("title", item.title)
                    put("amountCents", item.amountCents)
                    put("quantity", item.quantity)
                    put("unitCostCents", item.unitCostCents)
                    put("completed", item.completed)
                    put("skipped", item.skipped)
                    put("notes", item.notes)
                    put("reminderEnabled", item.reminderEnabled)
                    put("reminderTime", item.reminderTime)
                    put("createdAtMillis", item.createdAtMillis)
                    put("updatedAtMillis", item.updatedAtMillis)
                }
            )
        }
        root.put("calendarItems", itemsArr)

        return root.toString(2)
    }

    fun decodeBackupJson(jsonText: String): DecodedPayPlanBackup {
        val root = JSONObject(jsonText)
        val version = root.optInt("version", -1)
        require(version >= 1) { "Invalid PayPlan backup file." }
        require(root.has("paydayRules") && root.has("paydayBills") && root.has("calendarItems")) {
            "Backup file is missing required PayPlan data sections."
        }

        val now = System.currentTimeMillis()
        val phone = root.optString("savedPhoneNumber", "").trim().take(32)
        val includeShopping = root.optBoolean("includeShoppingInCushion", true)

        val rulesArr = root.getJSONArray("paydayRules")
        val rules = buildList(rulesArr.length()) {
            for (i in 0 until rulesArr.length()) {
                val obj = rulesArr.getJSONObject(i)
                val id = obj.optString("id").trim()
                val label = obj.optString("label").trim().take(60)
                if (id.isEmpty() || label.isEmpty()) continue
                val kind = RecurringRuleKind.fromRaw(obj.optString("ruleKind", RecurringRuleKind.PAYDAY.name)).name
                val schedule = PaydayScheduleType.fromRaw(obj.optString("scheduleType")).name
                val anchorRaw = obj.optString("anchorDate", "2026-12-01")
                val safeAnchor = if (CalendarDateUtils.parseDateKey(anchorRaw) != null) {
                    anchorRaw
                } else {
                    CalendarDateUtils.today().toDateKey()
                }
                add(
                    PaydayRuleEntity(
                        id = id,
                        label = label,
                        amountCents = obj.optLong("amountCents", 0L).coerceIn(0L, 10_000_000_000L),
                        ruleKind = kind,
                        scheduleType = schedule,
                        dayOfMonth = obj.optLong("dayOfMonth", 30L).coerceIn(1L, 31L),
                        nthOrdinal = obj.optLong("nthOrdinal", 3L).coerceIn(1L, 5L),
                        dayOfWeek = obj.optLong("dayOfWeek", 3L).coerceIn(1L, 7L),
                        anchorDate = safeAnchor,
                        notes = obj.optString("notes", "").trim().take(300),
                        active = obj.optBoolean("active", true),
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                    )
                )
            }
        }

        val billsArr = root.getJSONArray("paydayBills")
        val bills = buildList(billsArr.length()) {
            for (i in 0 until billsArr.length()) {
                val obj = billsArr.getJSONObject(i)
                val id = obj.optString("id").trim()
                val ruleId = obj.optString("paydayRuleId").trim()
                val title = obj.optString("title").trim().take(120)
                if (id.isEmpty() || ruleId.isEmpty() || title.isEmpty()) continue
                add(
                    PaydayBillEntity(
                        id = id,
                        paydayRuleId = ruleId,
                        title = title,
                        amountCents = obj.optLong("amountCents", 0L).coerceIn(0L, 10_000_000_000L),
                        notes = obj.optString("notes", "").trim().take(500),
                        active = obj.optBoolean("active", true),
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                    )
                )
            }
        }

        val itemsArr = root.getJSONArray("calendarItems")
        val items = buildList(itemsArr.length()) {
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.getJSONObject(i)
                val id = obj.optString("id").trim()
                val dateKey = obj.optString("dateKey").trim()
                val title = obj.optString("title").trim().take(120)
                if (id.isEmpty() || title.isEmpty() || CalendarDateUtils.parseDateKey(dateKey) == null) continue
                val typeName = CalendarItemType.fromRaw(obj.optString("itemType")).name
                val remTime = obj.optString("reminderTime", "").trim()
                val validTime = if (Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(remTime)) remTime else ""
                val qty = obj.optDouble("quantity", 1.0).let { if (it.isNaN() || it <= 0.0) 1.0 else it.coerceIn(0.01, 99999.0) }
                val unitCost = obj.optLong("unitCostCents", 0L).coerceIn(0L, 10_000_000_000L)
                add(
                    CalendarItemEntity(
                        id = id,
                        dateKey = dateKey,
                        itemType = typeName,
                        title = title,
                        amountCents = obj.optLong("amountCents", 0L).coerceIn(0L, 10_000_000_000L),
                        quantity = qty,
                        unitCostCents = unitCost,
                        completed = obj.optBoolean("completed", false),
                        skipped = obj.optBoolean("skipped", false),
                        notes = obj.optString("notes", "").trim().take(500),
                        reminderEnabled = obj.optBoolean("reminderEnabled", false) && validTime.isNotEmpty(),
                        reminderTime = validTime,
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                    )
                )
            }
        }

        return DecodedPayPlanBackup(
            savedPhoneNumber = phone,
            includeShoppingInCushion = includeShopping,
            paydayRules = rules,
            paydayBills = bills,
            calendarItems = items,
        )
    }
}
