package com.fahadali.oneos.session

import android.content.Context
import android.net.Uri
import com.fahadali.oneos.core.model.Hashes
import com.fahadali.oneos.core.model.OneiosApprovalToken
import com.fahadali.oneos.core.root.OneiosImport
import java.nio.charset.StandardCharsets

/** A signed approval file stays in private app storage and is checked against this phone on every use. */
internal object OneiosApproval {
    private const val PREFS = "oneios-tester-approval"
    private const val KEY = "signed-token"

    fun approvedCode(app: Context, requestCode: String?): String? {
        if (requestCode == null) return null
        val text = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return null
        return OneiosApprovalToken.approvedCode(text, requestCode)
    }

    fun import(app: Context, uri: Uri, requestCode: String?) {
        val code = requestCode ?: error("Check this phone first to get its request code.")
        val bytes = app.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (out.size() + count > 4096) error("The approval file is too large.")
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        } ?: error("The approval file could not be opened.")
        val text = String(bytes, StandardCharsets.US_ASCII)
        require(OneiosApprovalToken.approvedCode(text, code) == code) {
            "This approval is invalid or belongs to another phone. Ask the project owner for a file made for this request code."
        }
        check(app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, text).commit()) {
            "The approval could not be saved on this phone."
        }
    }

    fun stagedFile(app: Context, requestCode: String?): OneiosImport.Script? {
        val code = approvedCode(app, requestCode) ?: return null
        val bytes = "# Owner-signed tester approval verified by OneiOS manager.\n$code\n".toByteArray(StandardCharsets.US_ASCII)
        return OneiosImport.Script("oneios_approved.txt", bytes, Hashes.sha256(bytes))
    }
}
