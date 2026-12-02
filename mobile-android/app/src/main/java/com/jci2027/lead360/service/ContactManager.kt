package com.jci2027.lead360.service

import android.Manifest
import android.content.ContentProviderOperation
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.MemberDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Direct Phonebook Integration & vCard 3.0 Generator
 * Mirrors iOS ContactManager.swift:
 * - Saves members and scanned contacts directly into Android Contacts with photo, birthday, address, and structured JCI notes
 * - Falls back gracefully to ACTION_INSERT if WRITE_CONTACTS permission is unavailable
 * - Generates vCard 3.0 strings for per-member Contact Exchange QR & system sharing
 */
object ContactManager {

    data class ContactSaveResult(
        val success: Boolean,
        val message: String,
        val usedIntentFallback: Boolean = false
    )

    fun hasWriteContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun saveMemberToPhonebook(
        context: Context,
        member: MemberDto,
        chapterName: String
    ): ContactSaveResult = withContext(Dispatchers.IO) {
        val resolvedChapter = member.chapterName?.takeIf { it.isNotBlank() } ?: chapterName
        val org = member.businessName?.takeIf { it.isNotBlank() } ?: resolvedChapter
        val title = member.designation?.takeIf { it.isNotBlank() } ?: (member.role ?: "Active Member")

        val noteLines = mutableListOf(
            "JCI LEAD360 Verified Chapter Member",
            "Chapter: $resolvedChapter",
            "Role: ${member.role?.takeIf { it.isNotBlank() } ?: "Active Member"}"
        )
        member.bloodGroup?.takeIf { it.isNotBlank() }?.let { noteLines.add("Blood Group: $it") }
        member.businessCategory?.takeIf { it.isNotBlank() }?.let { noteLines.add("Industry Category: $it") }

        val photoBytes = downloadPhotoBytes(member.photoUrl)

        saveContactDirect(
            context = context,
            fullName = member.name,
            phone = member.phone,
            email = member.email,
            organization = org,
            jobTitle = title,
            city = member.city,
            country = "India",
            birthdayIso = member.dob,
            website = member.website,
            notes = noteLines.joinToString("\n"),
            photoBytes = photoBytes,
            successMessage = "✅ ${member.name} has been saved directly into your Contacts with chapter affiliation & photo."
        )
    }

    suspend fun saveScannedContactToPhonebook(
        context: Context,
        name: String,
        phone: String,
        email: String = "",
        company: String = "",
        designation: String = "",
        city: String = "",
        website: String = "",
        notes: String = "",
        eventTag: String = "",
        photoUrl: String? = null,
        localBitmap: Bitmap? = null
    ): ContactSaveResult = withContext(Dispatchers.IO) {
        val photoBytes = localBitmap?.let { compressBitmap(it) } ?: downloadPhotoBytes(photoUrl)
        val combinedNotes = buildString {
            if (eventTag.isNotBlank()) appendLine("Event: $eventTag")
            if (notes.isNotBlank()) append(notes)
            if (isBlank()) append("Saved via JCI LEAD360 CardSnap")
        }.trim()

        saveContactDirect(
            context = context,
            fullName = name,
            phone = phone,
            email = email,
            organization = company,
            jobTitle = designation,
            city = city,
            country = "India",
            birthdayIso = null,
            website = website,
            notes = combinedNotes,
            photoBytes = photoBytes,
            successMessage = "✅ $name saved directly to Contacts!"
        )
    }

    private fun saveContactDirect(
        context: Context,
        fullName: String,
        phone: String?,
        email: String?,
        organization: String?,
        jobTitle: String?,
        city: String?,
        country: String?,
        birthdayIso: String?,
        website: String?,
        notes: String?,
        photoBytes: ByteArray?,
        successMessage: String
    ): ContactSaveResult {
        if (!hasWriteContactsPermission(context)) {
            return try {
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    type = ContactsContract.Contacts.CONTENT_TYPE
                    putExtra(ContactsContract.Intents.Insert.NAME, fullName)
                    if (!phone.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                    if (!email.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.EMAIL, email)
                    if (!organization.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.COMPANY, organization)
                    if (!jobTitle.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.JOB_TITLE, jobTitle)
                    if (!notes.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.NOTES, notes)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                ContactSaveResult(
                    success = true,
                    message = "Opened Contacts to save $fullName (grant Contacts permission for 1-tap direct save with photo).",
                    usedIntentFallback = true
                )
            } catch (e: Exception) {
                ContactSaveResult(false, "Contacts permission denied. Please allow Contacts access in Settings.")
            }
        }

        return try {
            val ops = ArrayList<ContentProviderOperation>()
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build()
            )

            // Structured Name split matching iOS ContactManager
            val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val givenName = if (parts.size > 1) parts.dropLast(1).joinToString(" ") else fullName.trim()
            val familyName = if (parts.size > 1) parts.last() else ""

            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, fullName.trim())
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, givenName)
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, familyName)
                    .build()
            )

            if (!phone.isNullOrBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.trim())
                        .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                        .build()
                )
            }

            if (!email.isNullOrBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email.trim())
                        .withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_WORK)
                        .build()
                )
            }

            if (!organization.isNullOrBlank() || !jobTitle.isNullOrBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, organization?.trim() ?: "")
                        .withValue(ContactsContract.CommonDataKinds.Organization.TITLE, jobTitle?.trim() ?: "")
                        .withValue(ContactsContract.CommonDataKinds.Organization.TYPE, ContactsContract.CommonDataKinds.Organization.TYPE_WORK)
                        .build()
                )
            }

            if (!city.isNullOrBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.StructuredPostal.CITY, city.trim())
                        .withValue(ContactsContract.CommonDataKinds.StructuredPostal.COUNTRY, country ?: "India")
                        .withValue(ContactsContract.CommonDataKinds.StructuredPostal.TYPE, ContactsContract.CommonDataKinds.StructuredPostal.TYPE_WORK)
                        .build()
                )
            }

            if (!birthdayIso.isNullOrBlank() && birthdayIso.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Event.START_DATE, birthdayIso)
                        .withValue(ContactsContract.CommonDataKinds.Event.TYPE, ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY)
                        .build()
                )
            }

            if (!website.isNullOrBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Website.URL, website.trim())
                        .withValue(ContactsContract.CommonDataKinds.Website.TYPE, ContactsContract.CommonDataKinds.Website.TYPE_WORK)
                        .build()
                )
            }

            if (!notes.isNullOrBlank()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Note.NOTE, notes)
                        .build()
                )
            }

            if (photoBytes != null && photoBytes.isNotEmpty()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Photo.PHOTO, photoBytes)
                        .build()
                )
            }

            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            ContactSaveResult(true, successMessage)
        } catch (e: Exception) {
            ContactSaveResult(false, "Failed to save contact: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun downloadPhotoBytes(photoUrl: String?): ByteArray? {
        val fullUrl = ApiClient.resolveUrl(photoUrl) ?: return null
        return try {
            val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                doInput = true
                connect()
            }
            if (conn.responseCode in 200..299) {
                val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                conn.disconnect()
                bmp?.let { compressBitmap(it) }
            } else {
                conn.disconnect()
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun compressBitmap(bitmap: Bitmap): ByteArray {
        val maxDim = 512
        val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }

    /**
     * Exact vCard 3.0 format matching iOS ContactManager.generateVCardString(member, chapterName)
     */
    fun generateVCardString(member: MemberDto, chapterName: String): String {
        val resolvedChapter = member.chapterName?.takeIf { it.isNotBlank() } ?: chapterName
        val org = member.businessName?.takeIf { it.isNotBlank() } ?: resolvedChapter
        val title = member.designation?.takeIf { it.isNotBlank() } ?: (member.role ?: "Member")
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:${member.name}")
            appendLine("N:${member.name};;;;")
            if (member.phone.isNotBlank()) appendLine("TEL;TYPE=CELL:${member.phone}")
            if (!member.email.isNullOrBlank()) appendLine("EMAIL;TYPE=WORK:${member.email}")
            appendLine("ORG:$org")
            appendLine("TITLE:$title")
            if (!member.city.isNullOrBlank()) appendLine("ADR;TYPE=WORK:;;;${member.city};;;India")
            appendLine("NOTE:JCI LEAD360 Member • $resolvedChapter")
            append("END:VCARD")
        }
    }
}
