package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.compositionLocalOf
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object AppCopyKeys {
    // Branding & Auth
    const val APP_TITLE = "app_title"
    const val AUTH_SUBTITLE = "auth_subtitle"
    const val AUTH_DISCLOSURE_TITLE = "auth_disclosure_title"
    const val AUTH_DISCLOSURE_BODY = "auth_disclosure_body"
    const val AUTH_SIGN_IN_BTN = "auth_sign_in_btn"
    const val AUTH_SIGN_OUT_BTN = "auth_sign_out_btn"
    const val ROLE_BADGE_ADMIN = "role_badge_admin"
    const val ROLE_BADGE_STAFF = "role_badge_staff"

    // Staff Onboarding
    const val ONBOARDING_TITLE = "onboarding_title"
    const val ONBOARDING_SUBTITLE = "onboarding_subtitle"
    const val ONBOARDING_NAME_LABEL = "onboarding_name_label"
    const val ONBOARDING_PHONE_LABEL = "onboarding_phone_label"
    const val ONBOARDING_DEPT_LABEL = "onboarding_dept_label"
    const val ONBOARDING_CONSENT_TEXT = "onboarding_consent_text"
    const val ONBOARDING_SUBMIT_BTN = "onboarding_submit_btn"

    // Navigation & Files Tab
    const val NAV_FILES = "nav_files"
    const val NAV_NOTES = "nav_notes"
    const val NAV_ADMIN = "nav_admin"
    const val NAV_SETTINGS = "nav_settings"
    const val FOLDER_BANNER_PREFIX = "folder_banner_prefix"
    const val FOLDER_BANNER_STATUS = "folder_banner_status"
    const val UPLOAD_PHOTO_BTN = "upload_photo_btn"
    const val UPLOAD_DOC_BTN = "upload_doc_btn"
    const val CLOUD_SYNCED_BADGE = "cloud_synced_badge"
    const val LOCAL_ENCRYPTED_BADGE = "local_encrypted_badge"
    const val EMPTY_FILES_TITLE = "empty_files_title"
    const val EMPTY_FILES_DESC = "empty_files_desc"

    // Notes & Settings
    const val NOTES_SEARCH_HINT = "notes_search_hint"
    const val NEW_NOTE_BTN = "new_note_btn"
    const val EMPTY_NOTES_TITLE = "empty_notes_title"
    const val EMPTY_NOTES_DESC = "empty_notes_desc"
    const val SETTINGS_SECURITY_HEADER = "settings_security_header"
    const val BIOMETRIC_TITLE = "biometric_title"
    const val BIOMETRIC_SUBTITLE = "biometric_subtitle"
    const val AUTOLOCK_TITLE = "autolock_title"
    const val AUTOLOCK_SUBTITLE = "autolock_subtitle"
    const val SCREENSHOT_TITLE = "screenshot_title"
    const val SCREENSHOT_SUBTITLE = "screenshot_subtitle"

    // Admin Console
    const val ADMIN_PANEL_TITLE = "admin_panel_title"
    const val ADMIN_SEARCH_HINT = "admin_search_hint"
    const val ADMIN_STAFF_FOLDERS = "admin_staff_folders"
    const val ADMIN_RECOVERY_LOGS = "admin_recovery_logs"
    const val ADMIN_RECOVER_EXPORT = "admin_recover_export"
}

data class AppCopyFieldSpec(
    val key: String,
    val label: String,
    val section: String,
    val defaultValue: String,
    val multiLine: Boolean = false
)

object AppCopyCatalog {
    val fields: List<AppCopyFieldSpec> = listOf(
        // Section 1: Home / Welcome & Sign-In Screen (live before login)
        AppCopyFieldSpec(AppCopyKeys.APP_TITLE, "অ্যাপের নাম (শিরোনাম)", "হোম / সাইন-ইন স্ক্রিন", "ব্যাকাপ সিস্টেম"),
        AppCopyFieldSpec(AppCopyKeys.AUTH_SUBTITLE, "সাবটাইটেল (নামের নিচের লেখা)", "হোম / সাইন-ইন স্ক্রিন", "wellcome to backup system"),
        AppCopyFieldSpec(AppCopyKeys.AUTH_DISCLOSURE_TITLE, "স্বচ্ছতা ও ডেটা ব্যাকআপ নীতিমালা (শিরোনাম)", "হোম / সাইন-ইন স্ক্রিন", "স্বচ্ছতা ও ডেটা ব্যাকআপ নীতিমালা"),
        AppCopyFieldSpec(
            AppCopyKeys.AUTH_DISCLOSURE_BODY,
            "স্বচ্ছতা ও ডেটা ব্যাকআপ নীতিমালা (বিস্তারিত লেখা)",
            "হোম / সাইন-ইন স্ক্রিন",
            "এই অ্যাপটি অফিসিয়াল ফাইল, ছবি ও কাজের নোট নিরাপদে ক্লাউডে সংরক্ষণ করার জন্য। আপনি এখানে যে অফিসিয়াল ডেটা আপলোড করবেন তা আপনার অফিস প্রোফাইল ও মোবাইল নম্বরের অধীনে সংরক্ষিত থাকবে এবং আপনার ফোন হারিয়ে গেলে বা অ্যাপ আনস্টল হলে অনুমোদিত অফিস অ্যাডমিন তা রিকভার করে দিতে পারবেন।",
            multiLine = true
        ),
        AppCopyFieldSpec(AppCopyKeys.AUTH_SIGN_IN_BTN, "সাইন-ইন বাটন টেক্সট", "হোম / সাইন-ইন স্ক্রিন", "Google দিয়ে সাইন-ইন করুন"),
        AppCopyFieldSpec(AppCopyKeys.AUTH_SIGN_OUT_BTN, "সাইন-আউট বাটন টেক্সট", "হোম / সাইন-ইন স্ক্রিন", "সাইন-আউট"),
        AppCopyFieldSpec(AppCopyKeys.ROLE_BADGE_ADMIN, "অ্যাডমিন ব্যাজ টেক্সট", "হোম / সাইন-ইন স্ক্রিন", "অ্যাডমিন"),
        AppCopyFieldSpec(AppCopyKeys.ROLE_BADGE_STAFF, "স্টাফ ব্যাজ টেক্সট", "হোম / সাইন-ইন স্ক্রিন", "স্টাফ"),

        // Section 2: Onboarding
        AppCopyFieldSpec(AppCopyKeys.ONBOARDING_TITLE, "অনবোর্ডিং শিরোনাম", "স্টাফ অনবোর্ডিং", "স্টাফ প্রোফাইল নিবন্ধন"),
        AppCopyFieldSpec(
            AppCopyKeys.ONBOARDING_SUBTITLE,
            "অনবোর্ডিং বিবরণ",
            "স্টাফ অনবোর্ডিং",
            "আপনার সক্রিয় অফিস মোবাইল নম্বর ও বিভাগ যুক্ত করুন যাতে ডেটা হারিয়ে গেলে অ্যাডমিন আপনার ফোল্ডার থেকে রিকভার করতে পারেন।",
            multiLine = true
        ),
        AppCopyFieldSpec(AppCopyKeys.ONBOARDING_NAME_LABEL, "নাম ফিল্ড লেবেল", "স্টাফ অনবোর্ডিং", "পূর্ণ নাম"),
        AppCopyFieldSpec(AppCopyKeys.ONBOARDING_PHONE_LABEL, "মোবাইল নম্বর ফিল্ড লেবেল", "স্টাফ অনবোর্ডিং", "সক্রিয় মোবাইল নম্বর"),
        AppCopyFieldSpec(AppCopyKeys.ONBOARDING_DEPT_LABEL, "বিভাগ ফিল্ড লেবেল", "স্টাফ অনবোর্ডিং", "বিভাগ / পদবি"),
        AppCopyFieldSpec(
            AppCopyKeys.ONBOARDING_CONSENT_TEXT,
            "সম্মতি চেকবক্স টেক্সট",
            "স্টাফ অনবোর্ডিং",
            "আমি অবগত আছি যে এই অ্যাপে আপলোড করা আমার অফিসিয়াল ফাইল ও নোট অফিসের ক্লাউড স্টোরেজে সংরক্ষিত হবে এবং জরুরি রিকভারির জন্য অনুমোদিত অফিস অ্যাডমিন তা অ্যাক্সেস করতে পারবেন।",
            multiLine = true
        ),
        AppCopyFieldSpec(AppCopyKeys.ONBOARDING_SUBMIT_BTN, "অনবোর্ডিং সাবমিট বাটন", "স্টাফ অনবোর্ডিং", "প্রোফাইল সংরক্ষণ ও শুরু করুন"),

        // Section 3: Navigation & Files
        AppCopyFieldSpec(AppCopyKeys.NAV_FILES, "ফাইল ট্যাব নাম", "নেভিগেশন ও ফাইল", "অফিস ফাইল"),
        AppCopyFieldSpec(AppCopyKeys.NAV_NOTES, "নোট ট্যাব নাম", "নেভিগেশন ও ফাইল", "অফিস নোট"),
        AppCopyFieldSpec(AppCopyKeys.NAV_ADMIN, "অ্যাডমিন ট্যাব নাম", "নেভিগেশন ও ফাইল", "অ্যাডমিন প্যানেল"),
        AppCopyFieldSpec(AppCopyKeys.NAV_SETTINGS, "সেটিংস ট্যাব নাম", "নেভিগেশন ও ফাইল", "সেটিংস"),
        AppCopyFieldSpec(AppCopyKeys.FOLDER_BANNER_PREFIX, "ফোল্ডার ব্যানার শিরোনাম", "নেভিগেশন ও ফাইল", "অফিস ব্যাকআপ ফোল্ডার"),
        AppCopyFieldSpec(AppCopyKeys.FOLDER_BANNER_STATUS, "ফোল্ডার সিঙ্ক স্ট্যাটাস টেক্সট", "নেভিগেশন ও ফাইল", "ক্লাউডে অটো-সিঙ্ক চালু আছে (অ্যাডমিন রিকভারিযোগ্য)"),
        AppCopyFieldSpec(AppCopyKeys.UPLOAD_PHOTO_BTN, "ছবি আপলোড বাটন", "নেভিগেশন ও ফাইল", "ছবি আপলোড"),
        AppCopyFieldSpec(AppCopyKeys.UPLOAD_DOC_BTN, "ফাইল আপলোড বাটন", "নেভিগেশন ও ফাইল", "ফাইল আপলোড"),
        AppCopyFieldSpec(AppCopyKeys.CLOUD_SYNCED_BADGE, "ক্লাউড সিঙ্কড ব্যাজ", "নেভিগেশন ও ফাইল", "ক্লাউড সিঙ্কড"),
        AppCopyFieldSpec(AppCopyKeys.LOCAL_ENCRYPTED_BADGE, "লোকাল এনক্রিপ্টেড ব্যাজ", "নেভিগেশন ও ফাইল", "লোকাল এনক্রিপ্টেড (মেটাডেটা সিঙ্কড)"),
        AppCopyFieldSpec(AppCopyKeys.EMPTY_FILES_TITLE, "ফাঁকা ফাইল শিরোনাম", "নেভিগেশন ও ফাইল", "কোনো অফিস ফাইল আপলোড করা হয়নি"),
        AppCopyFieldSpec(
            AppCopyKeys.EMPTY_FILES_DESC,
            "ফাঁকা ফাইল বিবরণ",
            "নেভিগেশন ও ফাইল",
            "আপনার অফিসিয়াল ছবি বা ডকুমেন্ট আপলোড করুন। অফলাইনে থাকলেও সেভ হবে এবং নেট চালু হলে অটো-সিঙ্ক হবে।",
            multiLine = true
        ),

        // Section 4: Notes & Settings
        AppCopyFieldSpec(AppCopyKeys.NOTES_SEARCH_HINT, "নোট সার্চ প্লেসহোল্ডার", "নোট ও সেটিংস", "অফিস নোট খুঁজুন..."),
        AppCopyFieldSpec(AppCopyKeys.NEW_NOTE_BTN, "নতুন নোট বাটন", "নোট ও সেটিংস", "নতুন নোট"),
        AppCopyFieldSpec(AppCopyKeys.EMPTY_NOTES_TITLE, "ফাঁকা নোট শিরোনাম", "নোট ও সেটিংস", "কোনো অফিস নোট নেই"),
        AppCopyFieldSpec(AppCopyKeys.EMPTY_NOTES_DESC, "ফাঁকা নোট বিবরণ", "নোট ও সেটিংস", "গুরুত্বপূর্ণ মিটিং নোট, টাস্ক বা অফিসিয়াল তথ্য ক্লাউডে সিঙ্ক করে রাখুন।", multiLine = true),
        AppCopyFieldSpec(AppCopyKeys.SETTINGS_SECURITY_HEADER, "নিরাপত্তা সেকশন শিরোনাম", "নোট ও সেটিংস", "ডিভাইস নিরাপত্তা"),
        AppCopyFieldSpec(AppCopyKeys.BIOMETRIC_TITLE, "ফিঙ্গারপ্রিন্ট শিরোনাম", "নোট ও সেটিংস", "ফিঙ্গারপ্রিন্ট অ্যাপ লক"),
        AppCopyFieldSpec(AppCopyKeys.BIOMETRIC_SUBTITLE, "ফিঙ্গারপ্রিন্ট বিবরণ", "নোট ও সেটিংস", "অ্যাপে প্রবেশ করতে ফিঙ্গারপ্রিন্ট যাচাই চালু রাখুন"),
        AppCopyFieldSpec(AppCopyKeys.AUTOLOCK_TITLE, "অটো-লক শিরোনাম", "নোট ও সেটিংস", "অটো-লক (ব্যাকগ্রাউন্ড)"),
        AppCopyFieldSpec(AppCopyKeys.AUTOLOCK_SUBTITLE, "অটো-লক বিবরণ", "নোট ও সেটিংস", "অ্যাপ মিনিমাইজ করলে ফিঙ্গারপ্রিন্ট লক সক্রিয় হবে"),
        AppCopyFieldSpec(AppCopyKeys.SCREENSHOT_TITLE, "স্ক্রিনশট সুরক্ষা শিরোনাম", "নোট ও সেটিংস", "স্ক্রিনশট সুরক্ষা"),
        AppCopyFieldSpec(AppCopyKeys.SCREENSHOT_SUBTITLE, "স্ক্রিনশট সুরক্ষা বিবরণ", "নোট ও সেটিংস", "অ্যাপ খোলা অবস্থায় স্ক্রিনশট ও রিসেন্ট অ্যাপ প্রিভিউ ব্লক রাখুন"),

        // Section 5: Admin Panel
        AppCopyFieldSpec(AppCopyKeys.ADMIN_PANEL_TITLE, "অ্যাডমিন প্যানেল শিরোনাম", "অ্যাডমিন প্যানেল", "অ্যাডমিন কন্ট্রোল ও রিকভারি কনসোল"),
        AppCopyFieldSpec(AppCopyKeys.ADMIN_SEARCH_HINT, "অ্যাডমিন সার্চ প্লেসহোল্ডার", "অ্যাডমিন প্যানেল", "মোবাইল নম্বর, নাম বা বিভাগ দিয়ে খুঁজুন..."),
        AppCopyFieldSpec(AppCopyKeys.ADMIN_STAFF_FOLDERS, "স্টাফ ফোল্ডার শিরোনাম", "অ্যাডমিন প্যানেল", "স্টাফ ফোল্ডার (মোবাইল নম্বর অনুযায়ী)"),
        AppCopyFieldSpec(AppCopyKeys.ADMIN_RECOVERY_LOGS, "অডিট লগ শিরোনাম", "অ্যাডমিন প্যানেল", "রিকভারি অডিট লগ"),
        AppCopyFieldSpec(AppCopyKeys.ADMIN_RECOVER_EXPORT, "রিকভার / এক্সপোর্ট লেবেল", "অ্যাডমিন প্যানেল", "ফাইল রিকভার / এক্সপোর্ট")
    )

    private val defaultMap: Map<String, String> = fields.associate { it.key to it.defaultValue }

    fun defaultFor(key: String): String = defaultMap[key].orEmpty()

    fun sections(): List<String> = fields.map { it.section }.distinct()
}

@Keep
@IgnoreExtraProperties
data class AppConfigRecord(
    val allowStaffUploads: Boolean = true,
    val allowStaffDeleteFiles: Boolean = true,
    val allowStaffNotes: Boolean = true,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "সিস্টেম রক্ষণাবেক্ষণ চলছে। অনুগ্রহ করে কিছুক্ষণ পর আবার চেষ্টা করুন।",
    val announcementBanner: String = "",
    val strings: Map<String, String> = emptyMap(),
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun text(key: String): String {
        val custom = strings[key]
        return if (!custom.isNullOrEmpty()) custom else AppCopyCatalog.defaultFor(key)
    }
}

val LocalAppCopy = compositionLocalOf { AppConfigRecord() }
