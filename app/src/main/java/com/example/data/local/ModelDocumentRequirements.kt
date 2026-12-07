package com.example.data.local

data class ModelDocumentItem(
    val key: String,
    val titleEn: String,
    val titleUr: String,
    val isCompulsory: Boolean = false
)

data class ModelDocumentProfile(
    val badgeEn: String,
    val badgeUr: String,
    val helperEn: String,
    val helperUr: String,
    val primaryIdLabelEn: String,
    val primaryIdLabelUr: String,
    val secondaryIdLabelEn: String? = null,
    val secondaryIdLabelUr: String? = null,
    val tertiaryIdLabelEn: String? = null,
    val tertiaryIdLabelUr: String? = null,
    val isPrimaryIdRequired: Boolean = false,
    val photoLabelEn: String,
    val photoLabelUr: String,
    val photoAttachedEn: String,
    val photoAttachedUr: String,
    val checklist: List<ModelDocumentItem>
)

object ModelDocumentRequirements {

    fun profileFor(product: ProductEntity): ModelDocumentProfile {
        val modelTokens = "${product.brand} ${product.name} ${product.modelNumber}".lowercase()
        val isHighValue = product.installmentPrice >= 100_000.0 ||
            modelTokens.contains("iphone") ||
            modelTokens.contains("pro") ||
            modelTokens.contains("ultra") ||
            modelTokens.contains("fold") ||
            modelTokens.contains("flip") ||
            modelTokens.contains("s24") ||
            modelTokens.contains("s25")

        return when (product.category) {
            ProductCategory.MOBILE_PHONES -> ModelDocumentProfile(
                badgeEn = if (isHighValue) "Flagship Mobile KYC & Docs" else "Mobile IMEI & Box Docs",
                badgeUr = if (isHighValue) "فلیگ شپ موبائل دستاویزات" else "موبائل IMEI اور ڈبہ تصدیق",
                helperEn = if (isHighValue) {
                    "High-value phone model detected (${product.modelNumber.ifBlank { product.name }}): verify IMEI, box seal, guarantor CNIC & security cheque."
                } else {
                    "Verify PTA/non-PTA IMEI number, original box sticker, and customer CNIC."
                },
                helperUr = if (isHighValue) {
                    "مہنگا موبائل ماڈل (${product.modelNumber.ifBlank { product.name }}): IMEI، ڈبہ، ضامن شناختی کارڈ اور سیکیورٹی چیک لازمی چیک کریں۔"
                } else {
                    "موبائل IMEI نمبر، اصل ڈبہ اسٹیکر اور کسٹمر شناختی کارڈ کی تصدیق کریں۔"
                },
                primaryIdLabelEn = "Mobile IMEI 1*",
                primaryIdLabelUr = "موبائل IMEI 1*",
                secondaryIdLabelEn = "Mobile IMEI 2 (Dual SIM)",
                secondaryIdLabelUr = "موبائل IMEI 2 (اختیاری)",
                tertiaryIdLabelEn = "PTA / Box Status (e.g. PTA Approved)",
                tertiaryIdLabelUr = "PTA / ڈبہ اسٹیٹس (مثلاً PTA منظور شدہ)",
                isPrimaryIdRequired = true,
                photoLabelEn = "Attach Box / IMEI / Warranty Photo",
                photoLabelUr = "ڈبہ / IMEI / وارنٹی تصویر لگائیں",
                photoAttachedEn = "Box / IMEI Photo Attached ✓",
                photoAttachedUr = "ڈبہ / IMEI تصویر منسلک ہے ✓",
                checklist = buildList {
                    add(ModelDocumentItem("BOX_IMEI", "Original Box & IMEI Sticker Matched", "اصل ڈبہ اور IMEI اسٹیکر میچ", isCompulsory = true))
                    add(ModelDocumentItem("CUST_CNIC_COPY", "Customer CNIC Front/Back Verified", "کسٹمر شناختی کارڈ تصدیق", isCompulsory = true))
                    add(ModelDocumentItem("WARRANTY_CARD", "Brand Warranty Card / Seal Checked", "برانڈ وارنٹی کارڈ / سیل چیک"))
                    if (isHighValue) {
                        add(ModelDocumentItem("GUARANTOR_CNIC", "Guarantor CNIC Copy Attached", "ضامن شناختی کارڈ کاپی"))
                        add(ModelDocumentItem("SECURITY_CHEQUE", "Security Cheque / Stamp Paper Signed", "سیکیورٹی چیک / اسٹامپ پیپر"))
                    }
                }
            )

            ProductCategory.MOTORCYCLES -> ModelDocumentProfile(
                badgeEn = "Motorcycle File & Excise Docs",
                badgeUr = "موٹرسائیکل فائل اور ایکسائز کاغذات",
                helperEn = "Record Engine & Chassis numbers and mark all custody documents for ${product.brand} ${product.modelNumber.ifBlank { product.name }}.",
                helperUr = "${product.brand} ${product.modelNumber.ifBlank { product.name }} کے لیے انجن/چیسز نمبر اور فائل کاغذات چیک کریں۔",
                primaryIdLabelEn = "Engine Number*",
                primaryIdLabelUr = "انجن نمبر*",
                secondaryIdLabelEn = "Chassis Number*",
                secondaryIdLabelUr = "چیسز نمبر*",
                tertiaryIdLabelEn = "Registration / Applied-For #",
                tertiaryIdLabelUr = "رجسٹریشن / اپلائیڈ نمبر",
                isPrimaryIdRequired = true,
                photoLabelEn = "Attach Bike File / Excise / Smart Card Photo",
                photoLabelUr = "بائیک فائل / ایکسائز / اسمارٹ کارڈ تصویر",
                photoAttachedEn = "Bike Document Photo Attached ✓",
                photoAttachedUr = "بائیک دستاویز تصویر منسلک ہے ✓",
                checklist = listOf(
                    ModelDocumentItem("BIKE_INVOICE_FILE", "Original Invoice / Company File", "اصل انوائس / کمپنی فائل", isCompulsory = true),
                    ModelDocumentItem("BIKE_SMART_CARD", "Smart Card / Registration Book", "اسمارٹ کارڈ / کاپی"),
                    ModelDocumentItem("BIKE_EXCISE_SLIP", "Excise & Biometric Slip", "ایکسائز اور بائیو میٹرک پرچی"),
                    ModelDocumentItem("BIKE_TRANSFER_LETTER", "Signed Sale / Transfer Letter", "فروخت / ٹرانسفر لیٹر"),
                    ModelDocumentItem("BIKE_SECURITY_CHEQUE", "Guarantor CNIC & Security Cheque", "ضامن شناختی کارڈ اور سیکیورٹی چیک")
                )
            )

            ProductCategory.SOLAR_SYSTEMS -> ModelDocumentProfile(
                badgeEn = "Solar System & Site Docs",
                badgeUr = "سولر سسٹم اور سائٹ کاغذات",
                helperEn = "Verify inverter/battery serials, capacity spec, and property electricity bill for ${product.modelNumber.ifBlank { product.name }}.",
                helperUr = "${product.modelNumber.ifBlank { product.name }} کے لیے انورٹر/بیٹری سیریل نمبر اور بجلی بل کی تصدیق کریں۔",
                primaryIdLabelEn = "Inverter Serial #*",
                primaryIdLabelUr = "انورٹر سیریل نمبر*",
                secondaryIdLabelEn = "Panel / Battery Serial #",
                secondaryIdLabelUr = "پینل / بیٹری سیریل نمبر",
                tertiaryIdLabelEn = "KW Capacity / System Spec",
                tertiaryIdLabelUr = "سولر کپیسٹی (KW) / تفصیل",
                isPrimaryIdRequired = true,
                photoLabelEn = "Attach Inverter Seal / Electricity Bill Photo",
                photoLabelUr = "انورٹر سیل / بجلی بل کی تصویر لگائیں",
                photoAttachedEn = "Solar Docs Photo Attached ✓",
                photoAttachedUr = "سولر دستاویز تصویر منسلک ہے ✓",
                checklist = listOf(
                    ModelDocumentItem("SOLAR_UTILITY_BILL", "Latest Electricity Bill (Address Proof)", "حالیہ بجلی کا بل (پتہ تصدیق)", isCompulsory = true),
                    ModelDocumentItem("SOLAR_WARRANTY", "Inverter & Battery Warranty Card", "انورٹر اور بیٹری وارنٹی کارڈ", isCompulsory = true),
                    ModelDocumentItem("SOLAR_SITE_AGREEMENT", "Roof / Site Installation Undertaking", "تنصیب اور سائٹ معاہدہ"),
                    ModelDocumentItem("SOLAR_PROPERTY_PROOF", "Home Ownership / Rent Agreement Copy", "مکان ملکیت / کرایہ نامہ کاپی")
                )
            )

            ProductCategory.AIR_CONDITIONERS,
            ProductCategory.REFRIGERATORS,
            ProductCategory.DEEP_FREEZERS -> ModelDocumentProfile(
                badgeEn = "Home Appliance Warranty & KYC Docs",
                badgeUr = "گھریلو اپلائنس وارنٹی اور تصدیق",
                helperEn = "Verify unit serials, warranty booklet, and electricity bill for ${product.brand} ${product.modelNumber.ifBlank { product.name }}.",
                helperUr = "${product.brand} ${product.modelNumber.ifBlank { product.name }} کا سیریل نمبر، وارنٹی کارڈ اور بجلی بل چیک کریں۔",
                primaryIdLabelEn = if (product.category == ProductCategory.AIR_CONDITIONERS) "Indoor Unit Serial #" else "Compressor / Unit Serial #",
                primaryIdLabelUr = if (product.category == ProductCategory.AIR_CONDITIONERS) "ان ڈور یونٹ سیریل نمبر" else "کمپریسر / یونٹ سیریل نمبر",
                secondaryIdLabelEn = if (product.category == ProductCategory.AIR_CONDITIONERS) "Outdoor Unit Serial #" else "Warranty Card #",
                secondaryIdLabelUr = if (product.category == ProductCategory.AIR_CONDITIONERS) "آؤٹ ڈور یونٹ سیریل نمبر" else "وارنٹی کارڈ نمبر",
                isPrimaryIdRequired = false,
                photoLabelEn = "Attach Warranty Card / Utility Bill Photo",
                photoLabelUr = "وارنٹی کارڈ / بجلی بل تصویر لگائیں",
                photoAttachedEn = "Appliance Docs Photo Attached ✓",
                photoAttachedUr = "اپلائنس دستاویز تصویر منسلک ہے ✓",
                checklist = listOf(
                    ModelDocumentItem("APP_UTILITY_BILL", "Electricity / Gas Bill Copy", "بجلی یا گیس بل کی کاپی", isCompulsory = true),
                    ModelDocumentItem("APP_WARRANTY_CARD", "Brand Warranty Card Stamped", "مہر شدہ برانڈ وارنٹی کارڈ", isCompulsory = true),
                    ModelDocumentItem("APP_DELIVERY_CHALLAN", "Delivery & Installation Slip Signed", "ڈلیوری اور فٹنگ سلپ دستخط"),
                    ModelDocumentItem("APP_GUARANTOR_DOC", "Guarantor CNIC / Phone Verified", "ضامن شناختی کارڈ اور فون تصدیق")
                )
            )

            ProductCategory.COMPUTERS_LAPTOPS -> ModelDocumentProfile(
                badgeEn = "Laptop / PC Service Tag & ID Docs",
                badgeUr = "لیپ ٹاپ / کمپیوٹر سروس ٹیگ اور کاغذات",
                helperEn = "Record Service Tag / Serial and verify student/employment or utility proof for ${product.modelNumber.ifBlank { product.name }}.",
                helperUr = "${product.modelNumber.ifBlank { product.name }} کا سروس ٹیگ اور ملازمت/اسٹوڈنٹ کارڈ یا بل چیک کریں۔",
                primaryIdLabelEn = "Service Tag / Serial #*",
                primaryIdLabelUr = "سروس ٹیگ / سیریل نمبر*",
                secondaryIdLabelEn = "Charger / Box Serial #",
                secondaryIdLabelUr = "چارجر / ڈبہ سیریل نمبر",
                isPrimaryIdRequired = true,
                photoLabelEn = "Attach Laptop Serial / ID Proof Photo",
                photoLabelUr = "لیپ ٹاپ سیریل / شناختی ثبوت تصویر",
                photoAttachedEn = "Laptop Docs Photo Attached ✓",
                photoAttachedUr = "لیپ ٹاپ دستاویز تصویر منسلک ہے ✓",
                checklist = listOf(
                    ModelDocumentItem("PC_SERIAL_MATCH", "Chassis Service Tag Matched with BIOS", "سروس ٹیگ اور BIOS سیریل میچ", isCompulsory = true),
                    ModelDocumentItem("PC_WORK_STUDENT_ID", "Employment / Student ID or Utility Bill", "ملازمت / اسٹوڈنٹ کارڈ یا بجلی بل"),
                    ModelDocumentItem("PC_GUARANTOR_CNIC", "Guarantor CNIC Copy Attached", "ضامن شناختی کارڈ کاپی")
                )
            )

            ProductCategory.LED_TVS,
            ProductCategory.WASHING_MACHINES,
            ProductCategory.COOLERS,
            ProductCategory.FANS,
            ProductCategory.OTHER -> ModelDocumentProfile(
                badgeEn = "Unit Serial & Warranty Docs",
                badgeUr = "یونٹ سیریل اور وارنٹی کاغذات",
                helperEn = "Verify unit serial number, warranty card, and customer address proof for ${product.modelNumber.ifBlank { product.name }}.",
                helperUr = "${product.modelNumber.ifBlank { product.name }} کا سیریل نمبر، وارنٹی کارڈ اور پتے کی تصدیق کریں۔",
                primaryIdLabelEn = "Unit Serial / Batch #",
                primaryIdLabelUr = "یونٹ سیریل / بیچ نمبر",
                secondaryIdLabelEn = "Warranty Card / Seal #",
                secondaryIdLabelUr = "وارنٹی کارڈ / سیل نمبر",
                isPrimaryIdRequired = false,
                photoLabelEn = "Attach Warranty Card / Receipt Photo",
                photoLabelUr = "وارنٹی کارڈ / رسید تصویر لگائیں",
                photoAttachedEn = "Document Photo Attached ✓",
                photoAttachedUr = "دستاویز تصویر منسلک ہے ✓",
                checklist = listOf(
                    ModelDocumentItem("GEN_WARRANTY", "Brand Warranty Card Stamped", "برانڈ وارنٹی کارڈ مہر شدہ", isCompulsory = true),
                    ModelDocumentItem("GEN_ADDRESS_PROOF", "CNIC / Utility Bill Address Verified", "شناختی کارڈ / بل سے پتہ تصدیق"),
                    ModelDocumentItem("GEN_DELIVERY_SLIP", "Customer Delivery Receipt Signed", "کسٹمر وصولی رسید دستخط")
                )
            )
        }
    }

    fun defaultSelectedKeys(profile: ModelDocumentProfile): Set<String> =
        profile.checklist.filter { it.isCompulsory }.map { it.key }.toSet()
}
