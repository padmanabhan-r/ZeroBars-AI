package site.hammerlimbo.zerobars.core.sos

import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Android's own contact picker, for one phone number. The person picks; the app is handed only that one number, so
 * it never asks for permission to read contacts.
 */
@Composable
fun rememberPhonePicker(onPicked: (name: String, number: String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME),
                null, null, null,
            )?.use { c -> if (c.moveToFirst()) onPicked(c.getString(1).orEmpty(), c.getString(0).orEmpty()) }
        }
    }
    return {
        runCatching { launcher.launch(Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)) }
    }
}

/** Keeps the digits and a leading plus of a picked number. */
fun cleanNumber(n: String): String = n.trim().let { (if (it.startsWith("+")) "+" else "") + it.filter { ch -> ch.isDigit() } }
