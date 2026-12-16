package com.himangdg.walletme.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Profil & dukungan developer. Dibuka di browser HP — aplikasi sendiri tetap tanpa izin internet. */
object DevLinks {
    const val NAME = "Himang_dg"
    const val PROFILE_URL = "https://s.id/himang"
    const val PROFILE_LABEL = "s.id/himang"

    fun open(context: Context, url: String = PROFILE_URL) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(context, "Tidak ada browser. Buka manual: $url", Toast.LENGTH_LONG).show()
        }
    }
}
