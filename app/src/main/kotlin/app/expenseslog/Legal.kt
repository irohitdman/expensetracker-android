package app.expenseslog

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Hosted legal pages (source: docs/play-store/legal/site). Update LEGAL_BASE_URL once the
 * pages are live; the same URLs go into Play Console.
 */
object Legal {
    const val LEGAL_BASE_URL = "https://irohitdman.github.io/beans-legal"
    const val PRIVACY_URL = "$LEGAL_BASE_URL/privacy.html"
    const val TERMS_URL = "$LEGAL_BASE_URL/terms.html"
    const val DELETE_ACCOUNT_URL = "$LEGAL_BASE_URL/delete-data.html"

    fun open(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) { }
    }
}
