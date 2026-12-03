// Hallow Calculator for Android - Hallow Hub's status provider: content://com.hallow.calculator.hubstatus/status answers one row (state,
// line, updated_at, contract = 1 - the Hallow Hub contract, version 1, section 1). Read only: every insert, update and delete throws.
// Only apps signed with this app's key or Hallow Hub's (com.hallow.calculator.permission.HUB_STATUS, signature|knownSigner, Android 12+)
// may read it. It answers at once from the settings ("Ready") - it never fetches rates and never starts work.
package com.hallow.calculator

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.hallow.calculator.core.HubStatus

class HubStatusProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        if (uri.pathSegments != listOf(PATH)) return null
        val c = context ?: return null
        val now = System.currentTimeMillis()
        val row = try { HubStatus.of(Stores.settings(c), now) } catch (e: Exception) { HubStatus.Row(HubStatus.OK, "Ready", now) }
        return MatrixCursor(HubStatus.COLUMNS, 1).apply { addRow(row.values()) }
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.com.hallow.calculator.hubstatus"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException(READ_ONLY)
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException(READ_ONLY)
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException(READ_ONLY)

    companion object {
        const val PATH = "status"
        const val READ_ONLY = "Hallow Calculator's Hub status is read only"
    }
}
