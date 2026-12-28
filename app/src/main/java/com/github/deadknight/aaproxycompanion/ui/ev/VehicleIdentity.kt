package com.github.deadknight.aaproxycompanion.ui.ev

import com.github.deadknight.aaproxycompanion.service.apis.models.MakerModelVariant

// The Shared Values DB still keys on the display name. This snapshot is a
// conservative additional guard, not a replacement for a future ID-based DB.
internal val knownDuplicateVehicleNames = setOf(
    "Audi E5 Sportback quattro",
    "Audi Q6 Sportback e-tron",
    "Audi Q6 e-tron quattro",
    "Audi SQ6 e-tron",
    "BMW i5 xDrive40 Touring",
    "CUPRA Tavascan Endurance",
    "CUPRA Tavascan VZ",
    "Cadillac ESCALADE IQ",
    "Cadillac ESCALADE IQL",
    "Cadillac LYRIQ AWD",
    "Cadillac LYRIQ RWD",
    "Cadillac LYRIQ-V",
    "Cadillac OPTIQ AWD",
    "Cadillac OPTIQ RWD",
    "Cadillac VISTIQ AWD",
    "Chevrolet Bolt EV 66 kWh",
    "Ford Capri Extended Range AWD",
    "Ford Capri Extended Range RWD",
    "Ford Capri Standard Range RWD",
    "Ford Explorer Extended Range AWD",
    "Ford Explorer Extended Range RWD",
    "Ford Explorer Standard Range RWD",
    "Mazda MX-30 e-Skyactiv EV",
    "Mercedes-EQ EQB 250+",
    "Mercedes-EQ EQB 300 4MATIC",
    "Mercedes-EQ EQB 350 4MATIC",
    "Mercedes-EQ EQS 450 4MATIC",
    "Mercedes-EQ EQS 450+",
    "Mercedes-EQ EQS 580 4MATIC",
    "Mercedes-EQ EQS 580 4MATIC SUV",
    "Mercedes-Maybach EQS 680 SUV",
    "OMODA E5",
    "Polestar 2 Standard Range Single Motor",
    "Porsche Macan",
    "Porsche Macan 4",
    "Rivian R1S Dual-Motor AWD LP",
    "Rivian R1S Dual-Motor AWD MP",
    "Rivian R1S Performance Dual-Motor AWD LP",
    "Rivian R1S Performance Dual-Motor AWD MP",
    "Rivian R1S Quad-Motor AWD MP",
    "SKODA ENYAQ 60",
    "SKODA ENYAQ 85",
    "SKODA ENYAQ 85x",
    "SKODA ENYAQ COUPÉ 85",
    "SKODA ENYAQ COUPÉ 85x",
    "SKODA ENYAQ COUPÉ RS",
    "SKODA Elroq 60",
    "SKODA Elroq 85",
    "SKODA Elroq 85x",
    "SKODA Elroq RS",
    "SKODA Enyaq RS",
    "Tesla Model 3",
    "Tesla Model 3 Long Range",
    "Tesla Model 3 Long Range RWD",
    "Tesla Model 3 Performance",
    "Volkswagen ID.4 GTX 4MOTION",
    "Volkswagen ID.4 Pro",
    "Volkswagen ID.4 Pro 4MOTION",
    "Volkswagen ID.4 Pure",
    "Volkswagen ID.5 GTX 4MOTION",
    "Volkswagen ID.5 Pro",
    "Volkswagen ID.5 Pure",
    "Volkswagen ID.7 GTX",
    "Volkswagen ID.7 GTX Tourer",
    "Volkswagen ID.7 Pro",
    "Volkswagen ID.7 Pro S",
    "Volkswagen ID.7 Tourer Pro",
    "Volkswagen ID.7 Tourer Pro S",
    "Volvo EX90 Twin Motor",
    "Volvo EX90 Twin Motor Performance",
    "XPENG G6 AWD Performance",
    "XPENG G6 RWD Long Range",
    "XPENG G9 AWD Performance (GEN1)",
    "Xiaomi SU7",
    "Xiaomi SU7 Max",
    "Xiaomi SU7 Pro"
)
internal fun variantLabel(row: MakerModelVariant, duplicate: Boolean): String {
    if (!duplicate) return row.name
    val suffix = row.variantId?.trimEnd('/')?.substringAfterLast('/') ?: "ID unavailable"
    return "${row.name} · $suffix"
}

internal fun restoredVariantIndex(rows: List<MakerModelVariant>, name: String, id: String?): Int {
    if (id == null && name in knownDuplicateVehicleNames) return -1
    return rows.withIndex().filter { (_, row) -> row.name == name && (id == null || row.variantId == id) }
        .singleOrNull()?.index ?: -1
}

internal fun shareSafeName(rows: List<MakerModelVariant>, name: String): Boolean =
    name.isNotBlank() && name !in knownDuplicateVehicleNames && rows.count { it.name == name } == 1
