package com.example.data.model

enum class EquipmentStatus(val label: String) {
    ACTIVE("Active"),
    IN_SHOP("In Shop"),
    RETIRED("Retired");

    companion object {
        fun fromStored(value: String): EquipmentStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ACTIVE
    }
}

enum class MeterUnit(val label: String, val shortLabel: String) {
    HOURS("Hours", "hrs"),
    MILES("Miles", "mi");

    companion object {
        fun fromStored(value: String): MeterUnit =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: HOURS
    }
}

enum class IntervalUnit(val label: String, val shortLabel: String) {
    HOURS("Hours", "hrs"),
    MILES("Miles", "mi"),
    DAYS("Days", "days");

    companion object {
        fun fromStored(value: String): IntervalUnit =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: HOURS
    }
}

enum class ServiceScheduleStatus(val label: String) {
    ON_TRACK("On Track"),
    DUE_SOON("Due Soon"),
    OVERDUE("Overdue")
}

enum class SyncState(val label: String) {
    LOCAL_ONLY("Local Only"),
    PENDING_UPLOAD("Pending Sync"),
    SYNCED("Synced")
}

enum class PdfSource(val label: String) {
    IMPORTED("Imported Manual"),
    GENERATED("Breakdown Sheet");

    companion object {
        fun fromStored(value: String): PdfSource =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GENERATED
    }
}

object PartTypes {
    val ALL = listOf(
        "Filter",
        "Blade",
        "Engine",
        "Drivetrain",
        "Fuel",
        "Brakes",
        "Wear Item",
        "Electrical",
        "Other"
    )
}

enum class TempPurpose(val label: String) {
    RENTAL("Rental"),
    WINTER_SERVICE("Winter Service"),
    CUSTOM_JOB("Custom Job"),
    CUSTOMER_REPAIR("Customer Repair");

    companion object {
        fun fromStored(value: String): TempPurpose =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.label.equals(value, ignoreCase = true)
            } ?: CUSTOM_JOB
    }
}
