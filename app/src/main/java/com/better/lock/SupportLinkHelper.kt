package com.better.lock

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object SupportLinkHelper {

  private const val INSTAGRAM_PACKAGE = "com.instagram.android"

  fun openInstagramSupport(context: Context, username: String) {
    val urls = listOf(
      "https://ig.me/m/$username",
      "https://www.instagram.com/$username/",
      "https://instagram.com/$username"
    )

    for (url in urls) {
      if (tryInstagramApp(context, url)) return
    }

    for (url in urls) {
      if (tryBrowser(context, url)) return
    }

    Toast.makeText(context, R.string.support_link_failed, Toast.LENGTH_SHORT).show()
  }

  private fun tryInstagramApp(context: Context, url: String): Boolean {
    return try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        setPackage(INSTAGRAM_PACKAGE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    } catch (_: Exception) {
      false
    }
  }

  private fun tryBrowser(context: Context, url: String): Boolean {
    return try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    } catch (_: Exception) {
      false
    }
  }
}
